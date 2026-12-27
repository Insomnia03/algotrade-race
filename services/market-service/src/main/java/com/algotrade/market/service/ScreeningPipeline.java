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

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScreeningPipeline {

    private final FilterConfigRepository filterConfigRepository;
    private final PriceActionService priceActionService;
    private final VetoService vetoService;
    private final MarketSignalEngine signalEngine;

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
        if (candles5m == null || candles5m.size() < 3) {
            return PipelineResult.reject("INSUFFICIENT_DATA");
        }

        // Gate 1: Volume
        if (isEnabled("VOLUME_GATE")) {
            boolean volumePass = volumeAvg >= 1.6
                    && volumePrevAvg >= 1.2
                    && volumePrevPrevAvg >= 1.0
                    && volumeSlope > 0;

            if (!volumePass) {
                return PipelineResult.reject("VOLUME_FILTER_FAIL");
            }
        }

        // Gate 2: Price Action
        PriceAction priceAction = null;
        if (isEnabled("PRICE_ACTION")) {
            priceAction = priceActionService.buildPriceAction(
                    instrumentToken,
                    extractTime(candles5m.get(candles5m.size() - 1).timeStamp),
                    candles5m);

            if (priceAction == null) {
                return PipelineResult.reject("PRICE_ACTION_FAIL");
            }
        }

        // Gate 3: Veto
        Veto veto = new Veto();
        if (isEnabled("VETO")) {
            List<HistoricalData> last3 = candles5m.subList(
                    Math.max(0, candles5m.size() - 3), candles5m.size());
            veto = vetoService.calculateVeto(last3, atr);

            if (veto.isNoDecision()) {
                return PipelineResult.reject("VETO_NO_DECISION");
            }
        }

        // Gate 4: Signal engine (FVG / VWAP / EMA / trend)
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

        if (!signal.isShouldTrade()) {
            return PipelineResult.reject(signal.getReason());
        }

        return PipelineResult.accept(signal, priceAction, veto);
    }

    private boolean isEnabled(String filterName) {
        return filterConfigRepository.findByFilterName(filterName)
                .map(FilterConfig::getEnabled)
                .orElse(true);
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

        private PipelineResult(boolean accepted, String reason,
                               TradeSignal signal, PriceAction priceAction, Veto veto) {
            this.accepted = accepted;
            this.reason = reason;
            this.signal = signal;
            this.priceAction = priceAction;
            this.veto = veto;
        }

        public static PipelineResult reject(String reason) {
            return new PipelineResult(false, reason, null, null, null);
        }

        public static PipelineResult accept(TradeSignal signal, PriceAction pa, Veto veto) {
            return new PipelineResult(true, signal.getReason(), signal, pa, veto);
        }

        public boolean isAccepted() { return accepted; }
        public String getReason() { return reason; }
        public TradeSignal getSignal() { return signal; }
        public PriceAction getPriceAction() { return priceAction; }
        public Veto getVeto() { return veto; }
    }
}