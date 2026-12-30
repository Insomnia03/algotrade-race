package com.algotrade.market.service;

import com.algotrade.market.config.RiskProperties;
import com.algotrade.market.config.SchedulerProperties;
import com.algotrade.market.dto.RiskPlan;
import com.algotrade.market.dto.TradeSignal;
import com.algotrade.market.entity.*;
import com.algotrade.market.repository.*;
import com.zerodhatech.kiteconnect.kitehttp.exceptions.KiteException;
import com.zerodhatech.models.HistoricalData;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class MarketSchedulerService {

    private final SchedulerProperties schedulerProperties;
    private final RiskProperties riskProperties;
    private final NseInstrumentRepository instrumentRepository;
    private final VolumeAnalysisRepository volumeAnalysisRepository;
    private final AverageTrueRangeRepository atrRepository;
    private final RiskProfileRepository riskProfileRepository;
    private final TradingSettingsRepository tradingSettingsRepository;
    private final TradeMonitorRepository tradeMonitorRepository;
    private final KiteDataService kiteDataService;
    private final ScreeningPipeline screeningPipeline;
    private final RiskEngine riskEngine;
    private final KotakApiService kotakApiService;
    private final AsyncPersistenceService asyncPersistenceService;

    private ScheduledExecutorService scheduler;

    private final Set<String> pendingOrderSymbols = ConcurrentHashMap.newKeySet();
    private final Set<String> positionSymbols = ConcurrentHashMap.newKeySet();
    private final Map<String, Integer> pendingCycles = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        if (!schedulerProperties.isEnabled()) {
            log.info("Scheduler disabled via config");
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "MarketScheduler");
            t.setDaemon(true);
            return t;
        });

        long initialDelay = computeInitialDelayMillis();
        long period = schedulerProperties.getBoundaryMinutes() * 60_000L;

        scheduler.scheduleAtFixedRate(() -> {
            try {
                safeCycle();
            } catch (Exception e) {
                log.error("Scheduler loop error", e);
            } catch (KiteException e) {
                // TODO Auto-generated catch block
                e.printStackTrace();
            }
        }, initialDelay, period, TimeUnit.MILLISECONDS);

        log.info("Scheduler started. Initial delay {} ms, period {} ms", initialDelay, period);
    }

    @PreDestroy
    public void shutdown() {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }

    private long computeInitialDelayMillis() {
        LocalDateTime now = LocalDateTime.now();
        int minutes = schedulerProperties.getBoundaryMinutes();
        int minute = now.getMinute();
        int next = ((minute / minutes) + 1) * minutes;
        LocalDateTime nextRun = now.withSecond(0).withNano(0).plusMinutes(next - minute);
        return Math.max(1000, java.time.Duration.between(now, nextRun).toMillis());
    }

    private void safeCycle() throws KiteException {
        try {
            LocalTime now = LocalTime.now();
            if (!isTradingWindow(now)) return;
            runCycle(now);
        } catch (Exception e) {
            log.error("Scheduler cycle failed", e);
        }
    }

    private boolean isTradingWindow(LocalTime now) {
        LocalTime start = LocalTime.parse(schedulerProperties.getStartTime());
        LocalTime end = LocalTime.parse(schedulerProperties.getEndTime());
        return !now.isBefore(start) && !now.isAfter(end);
    }

    private void runCycle(LocalTime now) throws KiteException {
        long cycleStartedAt = System.nanoTime();
        int boundaryMinutes = schedulerProperties.getBoundaryMinutes();
        LocalTime cycleEndTime = now.withMinute((now.getMinute() / boundaryMinutes) * boundaryMinutes)
                .withSecond(0).withNano(0);
        Date cycleEnd = toDate(cycleEndTime);
        List<NseInstrument> instruments = instrumentRepository.findAll();
        if (instruments.isEmpty()) {
            log.warn("No instruments; skipping cycle");
            return;
        }

        refreshPositionAndPending();

        RiskProfile profile = riskProfileRepository.findTopByIsDefaultTrueAndIsActiveTrue()
                .orElseThrow(() -> new IllegalStateException("No default active risk profile"));

        String slot = cycleEndTime.minusMinutes(5).toString();
        Map<String, VolumeAnalysis> volumeMap = volumeAnalysisRepository.findByTimeInterval(slot)
                .stream()
                .collect(Collectors.toMap(VolumeAnalysis::getStockSymbol, v -> v));

        Map<String, Double> atrMap = atrRepository.findAll()
                .stream()
                .collect(Collectors.toMap(AverageTrueRange::getInstrumentToken, AverageTrueRange::getTrueRange));

        Map<String, Boolean> filterSettings = screeningPipeline.loadEnabledFilterSnapshot();
        List<SignalDecision> signalDecisions = new ArrayList<>();
        int eligibleInstruments = 0;
        int volumeChecked = 0;
        int volumeGatePassed = 0;

        for (NseInstrument inst : instruments) {
            String sym = inst.getTradingSymbol();

            if (pendingOrderSymbols.contains(sym)) {
                continue;
            }
            if (positionSymbols.contains(sym)) {
                continue;
            }

            eligibleInstruments++;
            ScanOutcome outcome = processInstrument(
                    inst, profile, volumeMap, atrMap, slot, cycleEnd, filterSettings);
            if (outcome.volumeChecked()) {
                volumeChecked++;
            }
            if (outcome.volumePassed()) {
                volumeGatePassed++;
            }
            if (outcome.signalDecision() != null) {
                signalDecisions.add(outcome.signalDecision());
            }
        }

        if (!signalDecisions.isEmpty()) {
            asyncPersistenceService.saveSignalDecisions(signalDecisions);
        }
        log.info("Market screening cycle completed: eligible={}, volumeChecked={}, "
                        + "volumeRejected={}, volumeGatePassed={}, signalDecisionsQueued={}, elapsedMs={}",
                eligibleInstruments, volumeChecked, volumeChecked - volumeGatePassed,
                volumeGatePassed, signalDecisions.size(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - cycleStartedAt));
    }

    private void refreshPositionAndPending() {
        Map<String, Integer> positions = kotakApiService.getActivePositionQuantities();

        Iterator<String> it = pendingOrderSymbols.iterator();
        while (it.hasNext()) {
            String sym = it.next();
            String kotakSym = normalizeKotakSymbol(sym);

            Integer qty = positions.get(sym);
            if (qty == null) qty = positions.get(kotakSym);

            if (qty != null && qty != 0) {
                it.remove();
                pendingCycles.remove(sym);
                positionSymbols.add(sym);
            } else {
                int count = pendingCycles.getOrDefault(sym, 0) + 1;
                if (count >= 2) {
                    it.remove();
                    pendingCycles.remove(sym);
                    log.warn("Pending order {} not filled after 2 cycles; removing from pending", sym);
                } else {
                    pendingCycles.put(sym, count);
                }
            }
        }

        Iterator<String> pit = positionSymbols.iterator();
        while (pit.hasNext()) {
            String sym = pit.next();
            String kotakSym = normalizeKotakSymbol(sym);
            Integer qty = positions.get(sym);
            if (qty == null) qty = positions.get(kotakSym);

            if (qty == null || qty == 0) {
                pit.remove();
            }
        }
    }

    private ScanOutcome processInstrument(NseInstrument inst,
                                          RiskProfile profile,
                                          Map<String, VolumeAnalysis> volumeMap,
                                          Map<String, Double> atrMap,
                                          String volumeSlot,
                                          Date cycleEnd,
                                          Map<String, Boolean> filterSettings) throws KiteException {
        boolean volumeChecked = false;
        boolean volumePassed = false;
        try {
            String token = String.valueOf(inst.getInstrumentToken());
            Date from = new Date(cycleEnd.getTime() - TimeUnit.MINUTES.toMillis(20));
            Date to = cycleEnd;
            LocalDateTime candleCutoff = LocalDateTime.ofInstant(from.toInstant(), ZoneId.systemDefault());

            List<HistoricalData> rawOneMinuteCandles = kiteDataService.getOneMinuteCandles(token, from, to);
            List<HistoricalData> oneMinuteCandles =
                    CandleAggregator.aggregate(rawOneMinuteCandles, 1, candleCutoff);
            List<HistoricalData> candles5m = CandleAggregator.aggregate(oneMinuteCandles, 5, candleCutoff);
            if (candles5m == null || candles5m.size() < 3) {
                return new ScanOutcome(false, false, null);
            }

            VolumeAnalysis va = volumeMap.get(token);
            if (va == null) {
                return new ScanOutcome(false, false, null);
            }

            double avg = candles5m.get(candles5m.size() - 1).volume / Math.max(va.getCurrentVolumeAvg(), 1e-6);
            double prevAvg = candles5m.get(candles5m.size() - 2).volume / Math.max(va.getPrevVolumeAvg(), 1e-6);
            double prevPrevAvg = candles5m.get(candles5m.size() - 3).volume / Math.max(va.getPrevPrevVolumeAvg(), 1e-6);

            volumeChecked = true;
            ScreeningPipeline.VolumeGateResult volumeGate = screeningPipeline.evaluateVolumeGate(
                    avg, prevAvg, prevPrevAvg, filterSettings);
            if (!volumeGate.isPassed()) {
                int last = candles5m.size() - 1;
                log.debug("Volume gate rejected {} at {}: ratios=[{},{},{}], volumes=[{},{},{}], "
                                + "baselines=[{},{},{}]",
                        inst.getTradingSymbol(), volumeSlot, avg, prevAvg, prevPrevAvg,
                        candles5m.get(last).volume, candles5m.get(last - 1).volume,
                        candles5m.get(last - 2).volume, va.getCurrentVolumeAvg(),
                        va.getPrevVolumeAvg(), va.getPrevPrevVolumeAvg());
                return new ScanOutcome(true, false, null);
            }
            volumePassed = true;

            double volumeSlope = calculateVolumeSlope(avg, prevAvg);
            boolean volumeSignalPassed = passesVolumeSignalGate(volumeGate, volumeSlope);
            if (!volumeSignalPassed) {
                log.debug("Volume trend rejected {} at {}: currentRatio={}, previousRatio={}, "
                                + "volumeSlope={}",
                        inst.getTradingSymbol(), volumeSlot, avg, prevAvg, volumeSlope);
                return new ScanOutcome(true, volumePassed, null);
            }

            if (oneMinuteCandles.size() < 4) {
                Map<String, Object> diagnostics = volumeDiagnostics(
                        inst, volumeSlot, va, candles5m, avg, prevAvg, prevPrevAvg, volumeGate);
                diagnostics.put("stage", "input");
                diagnostics.put("failedAt", "slope_data");
                diagnostics.put("candles1m.count", oneMinuteCandles.size());
                diagnostics.put("candles1m.requiredForThreeMinuteSlope", 4);
                diagnostics.put("volume.slope", volumeSlope);
                SignalDecision decision =
                        diagnosticDecision(inst, "INSUFFICIENT_SLOPE_DATA", diagnostics);
                return new ScanOutcome(true, volumePassed, decision);
            }

            double threeMinSlope = calculateThreeMinuteSlope(oneMinuteCandles);
            double fiveMinSlope = calculateFiveMinuteSlope(candles5m);
            Map<String, Object> inputDiagnostics = volumeDiagnostics(
                    inst, volumeSlot, va, candles5m, avg, prevAvg, prevPrevAvg, volumeGate);
            inputDiagnostics.put("candles1m.count", oneMinuteCandles.size());
            inputDiagnostics.put("slope.threeMinute", threeMinSlope);
            inputDiagnostics.put("slope.fiveMinute", fiveMinSlope);
            inputDiagnostics.put("volume.slope", volumeSlope);
            inputDiagnostics.put("slope.formula.threeMinute",
                    "latest 1m close - close 3 one-minute bars earlier");
            inputDiagnostics.put("slope.formula.fiveMinute", "latest 5m close - previous 5m close");
            inputDiagnostics.put("slope.formula.volume", "current volume ratio - previous volume ratio");

            double atr = atrMap.getOrDefault(token, 0.0);
            if (atr <= 0) {
                Map<String, Object> diagnostics = new LinkedHashMap<>(inputDiagnostics);
                diagnostics.put("stage", "input");
                diagnostics.put("failedAt", "atr");
                diagnostics.put("atr", atr);
                SignalDecision decision = volumeSignalPassed
                        ? diagnosticDecision(inst, "ATR_UNAVAILABLE", diagnostics) : null;
                return new ScanOutcome(true, volumePassed, decision);
            }

            List<HistoricalData> candles2m = CandleAggregator.aggregate(oneMinuteCandles, 2, candleCutoff);
            List<HistoricalData> session5m = kiteDataService.getFiveMinuteCandles(
                    token, toDate(LocalTime.of(9, 15)), to);

            double ltp = kiteDataService.getLtp(token);
            if (ltp <= 0) {
                Map<String, Object> diagnostics = new LinkedHashMap<>(inputDiagnostics);
                diagnostics.put("stage", "input");
                diagnostics.put("failedAt", "ltp");
                diagnostics.put("ltp", ltp);
                diagnostics.put("atr", atr);
                diagnostics.put("candles2m.count", candles2m.size());
                diagnostics.put("sessionCandles5m.count", session5m.size());
                SignalDecision decision = volumeSignalPassed
                        ? diagnosticDecision(inst, "LTP_UNAVAILABLE", diagnostics) : null;
                return new ScanOutcome(true, volumePassed, decision);
            }

            double ema20 = computeEma20(candles5m);

            ScreeningPipeline.PipelineResult result = screeningPipeline.evaluate(
                    token,
                    inst.getTradingSymbol(),
                    candles5m,
                    session5m,
                    candles2m,
                    ltp,
                    avg,
                    prevAvg,
                    prevPrevAvg,
                    volumeSlope,
                    atr,
                    ema20,
                    threeMinSlope,
                    fiveMinSlope,
                    filterSettings
            );

            Map<String, Object> diagnostics = result.getDiagnostics();
            diagnostics.putAll(inputDiagnostics);
            diagnostics.put("scheduler.ltp", ltp);
            diagnostics.put("scheduler.atr", atr);
            diagnostics.put("scheduler.ema20", ema20);
            diagnostics.put("scheduler.candles2m.count", candles2m.size());
            diagnostics.put("scheduler.sessionCandles5m.count", session5m.size());
            diagnostics.put("scheduler.threeMinSlope", threeMinSlope);
            diagnostics.put("scheduler.fiveMinSlope", fiveMinSlope);
            diagnostics.put("scheduler.volumeSlope", volumeSlope);

            TradeSignal signal = result.isAccepted() ? result.getSignal() : null;
            SignalDecision decision = SignalDecision.builder()
                    .tradingSymbol(inst.getTradingSymbol())
                    .accepted(result.isAccepted())
                    .reason(result.getReason())
                    .side(signal == null ? "" : signal.getSide())
                    .orderFlowScore(signal == null ? 0.0 : signal.getOrderFlowScore())
                    .sessionAvwap(signal == null ? 0.0 : signal.getSessionAvwap())
                    .impulseAvwap(signal == null ? 0.0 : signal.getImpulseAvwap())
                    .fvgLow(signal == null ? null : signal.getFvgLow())
                    .fvgHigh(signal == null ? null : signal.getFvgHigh())
                    .debugDetails(SignalDiagnostics.serialize(diagnostics))
                    .build();

            if (!result.isAccepted()) {
                return new ScanOutcome(true, volumePassed,
                        volumeSignalPassed ? decision : null);
            }

            RiskPlan plan = riskEngine.buildPlan(
                    signal.getSide(),
                    ltp,
                    atr,
                    inst.getTickSize() == null ? 0.05 : inst.getTickSize(),
                    profile,
                    null,
                    signal.getFvgLow(),
                    signal.getFvgHigh()
            );

            executeEntry(inst, plan, signal);

            return new ScanOutcome(true, volumePassed, decision);
        } catch (Exception e) {
            log.warn("Failed processing {}: {}", inst.getTradingSymbol(), e.getMessage());
            return new ScanOutcome(volumeChecked, volumePassed, null);
        }
    }

    private Map<String, Object> volumeDiagnostics(NseInstrument instrument,
                                                   String volumeSlot,
                                                   VolumeAnalysis volumeAnalysis,
                                                   List<HistoricalData> candles5m,
                                                   double currentRatio,
                                                   double previousRatio,
                                                   double previousPreviousRatio,
                                                   ScreeningPipeline.VolumeGateResult volumeGate) {
        int last = candles5m.size() - 1;
        Map<String, Object> diagnostics = new LinkedHashMap<>();
        diagnostics.put("symbol", instrument.getTradingSymbol());
        diagnostics.put("instrumentToken", instrument.getInstrumentToken());
        diagnostics.put("candles5m.count", candles5m.size());
        diagnostics.put("volume.currentRatio", currentRatio);
        diagnostics.put("volume.prevRatio", previousRatio);
        diagnostics.put("volume.prevPrevRatio", previousPreviousRatio);
        diagnostics.put("volume.threshold.current", 1.6);
        diagnostics.put("volume.threshold.previous", 1.2);
        diagnostics.put("volume.threshold.previousPrevious", 1.0);
        diagnostics.put("filters.VOLUME_GATE.enabled", volumeGate.isEnabled());
        diagnostics.put("filters.VOLUME_GATE.thresholdsMet", volumeGate.isThresholdsMet());
        diagnostics.put("filters.VOLUME_GATE.passed", volumeGate.isPassed());
        diagnostics.put("scheduler.volumeTimeSlot", volumeSlot);
        diagnostics.put("scheduler.volumeBaseline.current", volumeAnalysis.getCurrentVolumeAvg());
        diagnostics.put("scheduler.volumeBaseline.previous", volumeAnalysis.getPrevVolumeAvg());
        diagnostics.put("scheduler.volumeBaseline.previousPrevious", volumeAnalysis.getPrevPrevVolumeAvg());
        diagnostics.put("scheduler.latest5m.timestamp", candles5m.get(last).timeStamp);
        diagnostics.put("scheduler.latest5m.volume", candles5m.get(last).volume);
        diagnostics.put("scheduler.previous5m.timestamp", candles5m.get(last - 1).timeStamp);
        diagnostics.put("scheduler.previous5m.volume", candles5m.get(last - 1).volume);
        diagnostics.put("scheduler.previousPrevious5m.timestamp", candles5m.get(last - 2).timeStamp);
        diagnostics.put("scheduler.previousPrevious5m.volume", candles5m.get(last - 2).volume);
        return diagnostics;
    }

    private SignalDecision diagnosticDecision(NseInstrument instrument, String reason,
                                              Map<String, Object> diagnostics) {
        return SignalDecision.builder()
                .tradingSymbol(instrument.getTradingSymbol())
                .accepted(false)
                .reason(reason)
                .side("")
                .debugDetails(SignalDiagnostics.serialize(diagnostics))
                .build();
    }

    static double calculateThreeMinuteSlope(List<HistoricalData> candles1m) {
        if (candles1m == null || candles1m.size() < 4) {
            throw new IllegalArgumentException("Three-minute slope requires four one-minute candles");
        }
        int last = candles1m.size() - 1;
        return candles1m.get(last).close - candles1m.get(last - 3).close;
    }

    static double calculateFiveMinuteSlope(List<HistoricalData> candles5m) {
        if (candles5m == null || candles5m.size() < 2) {
            throw new IllegalArgumentException("Five-minute slope requires two five-minute candles");
        }
        int last = candles5m.size() - 1;
        return candles5m.get(last).close - candles5m.get(last - 1).close;
    }

    static double calculateVolumeSlope(double currentRatio, double previousRatio) {
        return currentRatio - previousRatio;
    }

    private boolean passesVolumeSignalGate(ScreeningPipeline.VolumeGateResult volumeGate,
                                           double volumeSlope) {
        return volumeGate.isThresholdsMet() && volumeSlope > 0;
    }

    private record ScanOutcome(boolean volumeChecked, boolean volumePassed,
                               SignalDecision signalDecision) {
    }

    private void executeEntry(NseInstrument inst, RiskPlan plan, TradeSignal signal) {
        String symbol = inst.getTradingSymbol() + "-EQ";
        String direction = plan.getSide();

        String orderId;
        try {
            orderId = kotakApiService.placeIntradayLimitOrder(
                    symbol,
                    plan.getTotalQuantity(),
                    plan.getEntryPrice(),
                    direction
            );
        } catch (Exception e) {
            log.error("Entry order failed for {}: {}", inst.getTradingSymbol(), e.getMessage());
            asyncPersistenceService.saveExecutionAudit(ExecutionAudit.builder()
                    .tradingSymbol(inst.getTradingSymbol())
                    .eventType("ENTRY_ORDER")
                    .triggerPrice(plan.getEntryPrice())
                    .orderFlowScore(signal.getOrderFlowScore())
                    .status("FAILED")
                    .details(e.getMessage())
                    .build());
            return;
        }

        TradeMonitor tm = TradeMonitor.builder()
                .orderId(orderId)
                .tradingSymbol(inst.getTradingSymbol())
                .quantity(plan.getTotalQuantity())
                .direction(direction)
                .entryPrice(plan.getEntryPrice())
                .status("ACTIVE")
                .strategyName("ALGO_" + signal.getReason())
                .build();

        tradeMonitorRepository.save(tm);

        pendingOrderSymbols.add(inst.getTradingSymbol());
        pendingCycles.put(inst.getTradingSymbol(), 0);

        asyncPersistenceService.saveExecutionAudit(ExecutionAudit.builder()
                .tradingSymbol(inst.getTradingSymbol())
                .eventType("ENTRY_ORDER")
                .triggerPrice(plan.getEntryPrice())
                .orderFlowScore(signal.getOrderFlowScore())
                .status("PLACED")
                .details("orderId=" + orderId)
                .build());
    }

    private String normalizeKotakSymbol(String symbol) {
        if (symbol == null || symbol.isBlank()) return symbol;
        return symbol.contains("-") ? symbol : (symbol + "-EQ");
    }

    private double computeEma20(List<HistoricalData> candles) {
        double ema = candles.get(0).close;
        for (int i = 1; i < candles.size(); i++) {
            ema = candles.get(i).close * 0.095 + ema * 0.905;
        }
        return ema;
    }

    private Date toDate(LocalTime time) {
        return Date.from(LocalDate.now().atTime(time)
                .atZone(ZoneId.systemDefault()).toInstant());
    }
}