package com.algotrade.market.service;

import com.algotrade.market.dto.PriceAction;
import com.algotrade.market.dto.TradeSignal;
import com.algotrade.market.dto.Veto;
import com.algotrade.market.entity.FilterConfig;
import com.algotrade.market.repository.FilterConfigRepository;
import com.zerodhatech.models.HistoricalData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScreeningPipeline {

    private final FilterConfigRepository filterConfigRepository;
    private final PriceActionService priceActionService;
    private final VetoService vetoService;
    private final MarketSignalEngine signalEngine;

    public Map<String, Boolean> loadEnabledFilterSnapshot() {
        return filterConfigRepository.findAll().stream()
                .collect(Collectors.toMap(
                        FilterConfig::getFilterName,
                        config -> config.getEnabled() == null || config.getEnabled()));
    }

    public VolumeGateResult evaluateVolumeGate(double volumeAvg, double volumePrevAvg,
                                               double volumePrevPrevAvg,
                                               Map<String, Boolean> filterSettings) {
        boolean enabled = isEnabled("VOLUME_GATE", filterSettings);
        boolean thresholdsMet = volumeAvg >= 1.6
                && volumePrevAvg >= 1.2
                && volumePrevPrevAvg >= 1.0;
        return new VolumeGateResult(enabled, thresholdsMet, !enabled || thresholdsMet);
    }

    public PipelineResult evaluate(
            String instrumentToken,
            String symbol,
            List<HistoricalData> candles5m,
            List<HistoricalData> sessionCandles5m,
            List<HistoricalData> candles2m,
            double ltp,
            double volumeAvg,
            double volumePrevAvg,
            double volumePrevPrevAvg,
            double volumeSlope,
            double atr,
            double ema20,
            double threeMinSlope,
            double fiveMinSlope
    ) {
        return evaluate(instrumentToken, symbol, candles5m, sessionCandles5m, candles2m, ltp,
                volumeAvg, volumePrevAvg, volumePrevPrevAvg, volumeSlope, atr, ema20,
                threeMinSlope, fiveMinSlope, null);
    }

    public PipelineResult evaluate(
            String instrumentToken,
            String symbol,
            List<HistoricalData> candles5m,
            List<HistoricalData> sessionCandles5m,
            List<HistoricalData> candles2m,
            double ltp,
            double volumeAvg,
            double volumePrevAvg,
            double volumePrevPrevAvg,
            double volumeSlope,
            double atr,
            double ema20,
            double threeMinSlope,
            double fiveMinSlope,
            Map<String, Boolean> filterSettings
    ) {
        Map<String, Object> diagnostics = new LinkedHashMap<>();
        diagnostics.put("stage", "input");
        diagnostics.put("symbol", symbol);
        diagnostics.put("instrumentToken", instrumentToken);
        diagnostics.put("candles5m.count", candles5m == null ? 0 : candles5m.size());
        diagnostics.put("sessionCandles5m.count", sessionCandles5m == null ? 0 : sessionCandles5m.size());
        diagnostics.put("candles2m.count", candles2m == null ? 0 : candles2m.size());
        diagnostics.put("ltp", ltp);
        diagnostics.put("volume.currentRatio", volumeAvg);
        diagnostics.put("volume.prevRatio", volumePrevAvg);
        diagnostics.put("volume.prevPrevRatio", volumePrevPrevAvg);
        diagnostics.put("volume.slope", volumeSlope);
        diagnostics.put("volume.threshold.current", 1.6);
        diagnostics.put("volume.threshold.previous", 1.2);
        diagnostics.put("volume.threshold.previousPrevious", 1.0);
        diagnostics.put("volume.threshold.slopeGreaterThan", 0.0);
        diagnostics.put("atr", atr);
        diagnostics.put("ema20", ema20);
        diagnostics.put("slope.threeMinute", threeMinSlope);
        diagnostics.put("slope.fiveMinute", fiveMinSlope);
        diagnostics.put("slope.requirements.volume", "greater than 0");
        diagnostics.put("slope.requirements.long", "threeMinute > 0 and fiveMinute > 0");
        diagnostics.put("slope.requirements.short", "threeMinute < 0 and fiveMinute < 0");

        if (candles5m == null || candles5m.size() < 3) {
            diagnostics.put("failedAt", "input");
            return PipelineResult.reject("INSUFFICIENT_DATA", diagnostics);
        }

        // Gate 1: Volume
        VolumeGateResult volumeGate = evaluateVolumeGate(
                volumeAvg, volumePrevAvg, volumePrevPrevAvg, filterSettings);
        diagnostics.put("filters.VOLUME_GATE.enabled", volumeGate.isEnabled());
        diagnostics.put("filters.VOLUME_GATE.thresholdsMet", volumeGate.isThresholdsMet());
        diagnostics.put("filters.VOLUME_GATE.passed", volumeGate.isPassed());
        if (!volumeGate.isPassed()) {
            diagnostics.put("failedAt", "VOLUME_GATE");
            return PipelineResult.reject("VOLUME_FILTER_FAIL", diagnostics);
        }

        // Gate 2: Price Action
        PriceAction priceAction = null;
        boolean priceActionEnabled = isEnabled("PRICE_ACTION", filterSettings);
        diagnostics.put("filters.PRICE_ACTION.enabled", priceActionEnabled);
        if (priceActionEnabled) {
            priceAction = priceActionService.buildPriceAction(
                    instrumentToken,
                    extractTime(candles5m.get(candles5m.size() - 1).timeStamp),
                    candles5m);

            diagnostics.put("filters.PRICE_ACTION.result", priceAction == null ? "NO_PATTERN" : "MATCHED");
            diagnostics.put("filters.PRICE_ACTION.details",
                priceAction == null ? null : priceAction.toString());
            if (priceAction == null) {
                diagnostics.put("failedAt", "PRICE_ACTION");
                return PipelineResult.reject("PRICE_ACTION_FAIL", diagnostics);
            }
        }

        // Gate 3: Veto
        Veto veto = new Veto();
        boolean vetoEnabled = isEnabled("VETO", filterSettings);
        diagnostics.put("filters.VETO.enabled", vetoEnabled);
        if (vetoEnabled) {
            List<HistoricalData> last3 = candles5m.subList(
                    Math.max(0, candles5m.size() - 3), candles5m.size());
            veto = vetoService.calculateVeto(last3, atr);

            diagnostics.put("filters.VETO.noDecision", veto.isNoDecision());
            diagnostics.put("filters.VETO.doNotBuy", veto.isDoNotBuy());
            diagnostics.put("filters.VETO.doNotSell", veto.isDoNotSell());
            if (veto.isNoDecision()) {
                diagnostics.put("failedAt", "VETO");
                return PipelineResult.reject("VETO_NO_DECISION", diagnostics);
            }
        }

        // Gate 4: Signal engine (FVG / VWAP / EMA / trend)
        diagnostics.put("stage", "signal_engine");
        TradeSignal signal = signalEngine.decide(
                symbol,
                candles2m,
                sessionCandles5m,
                ltp,
                0.0,
                ema20,
                threeMinSlope,
                fiveMinSlope,
                volumeAvg,
                volumePrevAvg,
                volumePrevPrevAvg,
                volumeSlope,
                atr,
                veto
        );
        diagnostics.put("signalEngine.reason", signal.getReason());
        diagnostics.put("signalEngine.accepted", signal.isShouldTrade());
        diagnostics.put("signalEngine.side", signal.getSide());
        diagnostics.put("signalEngine.orderFlowScore", signal.getOrderFlowScore());
        diagnostics.put("signalEngine.sessionAvwap", signal.getSessionAvwap());
        diagnostics.put("signalEngine.impulseAvwap", signal.getImpulseAvwap());
        diagnostics.put("signalEngine.fvgLow", signal.getFvgLow());
        diagnostics.put("signalEngine.fvgHigh", signal.getFvgHigh());

        if (!signal.isShouldTrade()) {
            diagnostics.put("failedAt", "signal_engine");
            return PipelineResult.reject(signal.getReason(), diagnostics);
        }

        diagnostics.put("failedAt", null);
        return PipelineResult.accept(signal, priceAction, veto, diagnostics);
    }

    private boolean isEnabled(String filterName) {
        return filterConfigRepository.findByFilterName(filterName)
                .map(FilterConfig::getEnabled)
                .orElse(true);
    }

    private boolean isEnabled(String filterName, Map<String, Boolean> filterSettings) {
        if (filterSettings == null) {
            return isEnabled(filterName);
        }
        Boolean enabled = filterSettings.get(filterName);
        return enabled == null || enabled;
    }

    private String extractTime(String timestamp) {
        try {
            return timestamp.substring(11, 16);
        } catch (Exception e) {
            return "00:00";
        }
    }

    public static class PipelineResult {
        private final boolean accepted;
        private final String reason;
        private final TradeSignal signal;
        private final PriceAction priceAction;
        private final Veto veto;
        private final Map<String, Object> diagnostics;

        private PipelineResult(boolean accepted, String reason,
                               TradeSignal signal, PriceAction priceAction, Veto veto,
                               Map<String, Object> diagnostics) {
            this.accepted = accepted;
            this.reason = reason;
            this.signal = signal;
            this.priceAction = priceAction;
            this.veto = veto;
            this.diagnostics = diagnostics;
        }

        public static PipelineResult reject(String reason) {
            return reject(reason, new LinkedHashMap<>());
        }

        public static PipelineResult reject(String reason, Map<String, Object> diagnostics) {
            return new PipelineResult(false, reason, null, null, null, diagnostics);
        }

        public static PipelineResult accept(TradeSignal signal, PriceAction pa, Veto veto,
                                            Map<String, Object> diagnostics) {
            return new PipelineResult(true, signal.getReason(), signal, pa, veto, diagnostics);
        }

        public boolean isAccepted() { return accepted; }
        public String getReason() { return reason; }
        public TradeSignal getSignal() { return signal; }
        public PriceAction getPriceAction() { return priceAction; }
        public Veto getVeto() { return veto; }
        public Map<String, Object> getDiagnostics() { return diagnostics; }
    }

    public static class VolumeGateResult {
        private final boolean enabled;
        private final boolean thresholdsMet;
        private final boolean passed;

        private VolumeGateResult(boolean enabled, boolean thresholdsMet, boolean passed) {
            this.enabled = enabled;
            this.thresholdsMet = thresholdsMet;
            this.passed = passed;
        }

        public boolean isEnabled() { return enabled; }
        public boolean isThresholdsMet() { return thresholdsMet; }
        public boolean isPassed() { return passed; }
    }
}