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

import java.time.DayOfWeek;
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
    private final ActiveTradeStore activeTradeStore;
    private final AsyncPersistenceService asyncPersistenceService;

    private ScheduledExecutorService scheduler;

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
            if (isBehindSchedule()) {
                log.warn("Scheduler behind schedule, skipping this cycle");
                return;
            }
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

    private boolean isBehindSchedule() {
        LocalTime now = LocalTime.now();
        int lag = now.getSecond();
        return lag > schedulerProperties.getMaxLagSeconds();
    }

    private void runCycle(LocalTime now) throws KiteException {
        List<NseInstrument> instruments = instrumentRepository.findAll();
        if (instruments.isEmpty()) {
            log.warn("No instruments; skipping cycle");
            return;
        }

        RiskProfile profile = riskProfileRepository.findTopByIsDefaultTrueAndIsActiveTrue()
                .orElseThrow(() -> new IllegalStateException("No default active risk profile"));

        Map<String, VolumeAnalysis> volumeMap = volumeAnalysisRepository.findByTimeInterval(
                now.minusMinutes(5).withSecond(0).withNano(0).toString())
                .stream()
                .collect(Collectors.toMap(VolumeAnalysis::getStockSymbol, v -> v));

        Map<String, Double> atrMap = atrRepository.findAll()
                .stream()
                .collect(Collectors.toMap(AverageTrueRange::getInstrumentToken, AverageTrueRange::getTrueRange));

        Set<String> activeSymbols = activeTradeStore.getAll().keySet();

        for (NseInstrument inst : instruments) {
            if (activeSymbols.contains(inst.getTradingSymbol())) continue;

            processInstrument(inst, profile, volumeMap, atrMap);
        }
    }

    private void processInstrument(NseInstrument inst,
                                   RiskProfile profile,
                                   Map<String, VolumeAnalysis> volumeMap,
                                   Map<String, Double> atrMap) throws KiteException {
        try {
            String token = String.valueOf(inst.getInstrumentToken());
            Date from = toDate(LocalTime.now().minusMinutes(20));
            Date to = new Date();

            List<HistoricalData> candles5m = kiteDataService.getFiveMinuteCandles(token, from, to);
            if (candles5m.size() < 3) return;

            VolumeAnalysis va = volumeMap.get(token);
            if (va == null) return;

            double avg = candles5m.get(candles5m.size() - 1).volume / Math.max(va.getCurrentVolumeAvg(), 1e-6);
            double prevAvg = candles5m.get(candles5m.size() - 2).volume / Math.max(va.getPrevVolumeAvg(), 1e-6);
            double prevPrevAvg = candles5m.get(candles5m.size() - 3).volume / Math.max(va.getPrevPrevVolumeAvg(), 1e-6);

            double atr = atrMap.getOrDefault(token, 0.0);
            if (atr <= 0) return;

            List<HistoricalData> candles2m = kiteDataService.getTwoMinuteCandles(token, from, to);
            List<HistoricalData> session5m = kiteDataService.getFiveMinuteCandles(
                    token, toDate(LocalTime.of(9, 15)), to);

            double ltp = kiteDataService.getLtp(token);
            if (ltp <= 0) return;

            double ema20 = computeEma20(candles5m);
            double threeMinSlope = 0.0;
            double fiveMinSlope = 0.0;
            double volumeSlope = 0.0;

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
                    fiveMinSlope
            );

            SignalDecision sd = SignalDecision.builder()
                    .tradingSymbol(inst.getTradingSymbol())
                    .accepted(result.isAccepted())
                    .reason(result.getReason())
                    .side(result.isAccepted() ? result.getSignal().getSide() : "")
                    .orderFlowScore(result.isAccepted() ? result.getSignal().getOrderFlowScore() : 0.0)
                    .sessionAvwap(result.isAccepted() ? result.getSignal().getSessionAvwap() : 0.0)
                    .impulseAvwap(result.isAccepted() ? result.getSignal().getImpulseAvwap() : 0.0)
                    .fvgLow(result.isAccepted() ? result.getSignal().getFvgLow() : null)
                    .fvgHigh(result.isAccepted() ? result.getSignal().getFvgHigh() : null)
                    .build();
            asyncPersistenceService.saveSignalDecision(sd);

            if (!result.isAccepted()) return;

            TradeSignal signal = result.getSignal();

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

            executeEntry(inst, plan, signal, profile);

        } catch (Exception e) {
            log.warn("Failed processing {}: {}", inst.getTradingSymbol(), e.getMessage());
        }
    }

    private void executeEntry(NseInstrument inst, RiskPlan plan, TradeSignal signal, RiskProfile profile) {
        String symbol = inst.getTradingSymbol() + "-EQ";
        String direction = plan.getSide();
        double stop = "BUY".equals(direction)
                ? plan.getEntryPrice() - plan.getStopDistance()
                : plan.getEntryPrice() + plan.getStopDistance();

        double target1 = "BUY".equals(direction)
                ? plan.getEntryPrice() + plan.getTarget1Distance()
                : plan.getEntryPrice() - plan.getTarget1Distance();

        double target2 = "BUY".equals(direction)
                ? plan.getEntryPrice() + plan.getTarget2Distance()
                : plan.getEntryPrice() - plan.getTarget2Distance();

        double target3 = "BUY".equals(direction)
                ? plan.getEntryPrice() + plan.getTarget3Distance()
                : plan.getEntryPrice() - plan.getTarget3Distance();

        double tick = inst.getTickSize() == null ? 0.05 : inst.getTickSize();

        String orderId1 = kotakApiService.placeLimitOrder(
                symbol, plan.getLegQuantity(), plan.getEntryPrice(),
                direction, plan.getStopDistance(), plan.getTarget1Distance(), tick);
        String orderId2 = kotakApiService.placeLimitOrder(
                symbol, plan.getLegQuantity(), plan.getEntryPrice(),
                direction, plan.getStopDistance(), plan.getTarget2Distance(), tick);
        String orderId3 = kotakApiService.placeLimitOrder(
                symbol, plan.getLegQuantity(), plan.getEntryPrice(),
                direction, plan.getStopDistance(), plan.getTarget3Distance(), tick);

        String tradeGroupId = UUID.randomUUID().toString();
        TradeMonitor monitor = TradeMonitor.builder()
                .orderId(orderId1 + "," + orderId2 + "," + orderId3)
                .tradingSymbol(inst.getTradingSymbol())
                .quantity(plan.getTotalQuantity())
                .direction(direction)
                .entryPrice(plan.getEntryPrice())
                .targetPrice(target2)
                .initialStoploss(stop)
                .trailingStoploss(stop)
                .currentMarketPrice(plan.getEntryPrice())
                .status("PENDING")
                .strategyName("ALGO_" + signal.getReason())
                .build();
        tradeMonitorRepository.save(monitor);

        ActiveTradeState state = ActiveTradeState.builder()
                .tradingSymbol(inst.getTradingSymbol())
                .tradeGroupId(tradeGroupId)
                .direction(direction)
                .entryPrice(plan.getEntryPrice())
                .trailingStopLoss(stop)
                .maxPrice(plan.getEntryPrice())
                .minPrice(plan.getEntryPrice())
                .trailDelta(plan.getStopDistance())
                .active(true)
                .build();
        activeTradeStore.add(state);

        asyncPersistenceService.saveExecutionAudit(ExecutionAudit.builder()
                .tradingSymbol(inst.getTradingSymbol())
                .eventType("ENTRY_ORDER")
                .triggerPrice(plan.getEntryPrice())
                .orderFlowScore(signal.getOrderFlowScore())
                .status("PLACED")
                .details("legs=" + orderId1 + "," + orderId2 + "," + orderId3)
                .build());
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