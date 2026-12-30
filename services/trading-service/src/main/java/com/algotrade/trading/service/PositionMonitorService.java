package com.algotrade.trading.service;

import com.algotrade.trading.config.MonitorProperties;
import com.algotrade.trading.dto.KotakPosition;
import com.algotrade.trading.entity.AverageTrueRange;
import com.algotrade.trading.entity.NseInstrument;
import com.algotrade.trading.entity.RiskProfile;
import com.algotrade.trading.repository.*;
import com.zerodhatech.kiteconnect.kitehttp.exceptions.KiteException;
import com.zerodhatech.models.Tick;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class PositionMonitorService {

    private final ActiveTradeStore activeTradeStore;
    private final KiteTickerService kiteTickerService;
    private final KiteClientProvider kiteClientProvider;
    private final KotakApiService kotakApiService;
    private final OrderFlowEngine orderFlowEngine;
    private final TrailingStopEngine trailingStopEngine;
    private final NseInstrumentRepository instrumentRepository;
    private final AverageTrueRangeRepository atrRepository;
    private final RiskProfileRepository riskProfileRepository;
    private final AsyncAuditService asyncAuditService;
    private final MonitorProperties monitorProperties;

    private ScheduledExecutorService reconciler;

    private final Map<String, Double> atrMap = new ConcurrentHashMap<>();
    private final Map<String, Long> symbolTokenMap = new ConcurrentHashMap<>();
    private volatile RiskProfile riskProfile;

    @PostConstruct
    public void start() throws KiteException {
        loadRiskAndAtrAndInstruments();

        kiteTickerService.setTickHandler(this::handleTicks);
        if (kiteClientProvider.hasActiveToken()) {
            kiteTickerService.connect();
        } else {
            log.warn("No active Zerodha token; WebSocket not started");
        }

        reconciler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "KotakReconciler");
            t.setDaemon(true);
            return t;
        });
        reconciler.scheduleAtFixedRate(
                this::reconcilePositions,
                monitorProperties.getReconcileIntervalMs(),
                monitorProperties.getReconcileIntervalMs(),
                TimeUnit.MILLISECONDS
        );

        log.info("PositionMonitorService started");
    }

    @PreDestroy
    public void stop() {
        if (reconciler != null) reconciler.shutdownNow();
        kiteTickerService.disconnect();
    }

    private void loadRiskAndAtrAndInstruments() {
        riskProfileRepository.findTopByIsDefaultTrueAndIsActiveTrue()
                .ifPresentOrElse(rp -> riskProfile = rp,
                        () -> log.warn("No default risk profile; using defaults"));

        for (AverageTrueRange atr : atrRepository.findAll()) {
            atrMap.put(atr.getInstrumentToken(), atr.getTrueRange());
        }

        for (NseInstrument inst : instrumentRepository.findAll()) {
            symbolTokenMap.put(inst.getTradingSymbol(), inst.getInstrumentToken());
        }

        log.info("Loaded riskProfile={}, atrCount={}, instrumentCount={}",
                riskProfile != null, atrMap.size(), symbolTokenMap.size());
    }

    private void reconcilePositions() {
        try {
            List<KotakPosition> positions = kotakApiService.getActivePositions();

            for (KotakPosition pos : positions) {
                String sym = pos.getSymbol();
                int netQty = pos.getNetQty();
                if (netQty == 0) continue;

                Long token = pos.getInstrumentToken() > 0
                        ? pos.getInstrumentToken()
                        : symbolTokenMap.get(sym);
                if (token == null) {
                    log.warn("No instrument token for {}", sym);
                    continue;
                }

                ActiveTradeState existing = activeTradeStore.getBySymbol(sym);
                if (existing == null) {
                    ActiveTradeState state = buildState(pos, token);
                    activeTradeStore.add(state);
                    kiteTickerService.subscribe(List.of(token));
                    log.info("New position detected {} qty={} dir={} entry={}",
                            sym, state.getTotalQuantity(), state.getDirection(), state.getEntryPrice());
                } else {
                    existing.setRemainingQuantity(Math.abs(netQty));
                    if (Math.abs(netQty) == 0) {
                        removeActive(sym);
                    }
                }
            }

            // also remove symbols that disappeared from positions
            for (ActiveTradeState state : new ArrayList<>(activeTradeStore.all())) {
                boolean found = positions.stream().anyMatch(p -> p.getSymbol().equals(state.getTradingSymbol()));
                if (!found) {
                    removeActive(state.getTradingSymbol());
                }
            }

        } catch (Exception e) {
            log.warn("Position reconciliation failed: {}", e.getMessage());
        }
    }

    private ActiveTradeState buildState(KotakPosition pos, Long token) {
        boolean isLong = pos.getNetQty() > 0;
        String direction = isLong ? "BUY" : "SELL";
        String exitSide = isLong ? "SELL" : "BUY";
        double entry = pos.getAvgPrice();
        double tick = getTickSize(pos.getSymbol());
        double atr = atrMap.getOrDefault(String.valueOf(token), 0.0);
        double stopDistance = computeStopDistance(atr, tick);
        double stop = isLong ? entry - stopDistance : entry + stopDistance;

        return ActiveTradeState.builder()
                .tradingSymbol(pos.getSymbol())
                .instrumentToken(token)
                .direction(direction)
                .entryPrice(entry)
                .stopLossPrice(stop)
                .trailingStopLoss(stop)
                .target1Price(computeTarget(entry, stopDistance, 1, isLong))
                .target2Price(computeTarget(entry, stopDistance, 2, isLong))
                .target3Price(computeTarget(entry, stopDistance, 3, isLong))
                .maxPrice(entry)
                .minPrice(entry)
                .trailDelta(stopDistance)
                .totalQuantity(Math.abs(pos.getNetQty()))
                .remainingQuantity(Math.abs(pos.getNetQty()))
                .target1Done(false)
                .target2Done(false)
                .target3Done(false)
                .lastLtp(null)
                .active(true)
                .exitInFlight(false)
                .exitSide(exitSide) // add field to ActiveTradeState
                .build();
    }

    private double getTickSize(String symbol) {
        return instrumentRepository.findByTradingSymbol(symbol)
                .map(NseInstrument::getTickSize)
                .filter(ts -> ts != null && ts > 0)
                .orElse(0.05);
    }

    private double computeStopDistance(double atr, double tick) {
        double mult = riskProfile != null && riskProfile.getAtrMultiplier() != null
                ? riskProfile.getAtrMultiplier() : 1.0;
        double dist = Math.max(atr * mult, atr * 0.9);
        if (dist <= 0) dist = 0.05;
        return roundToTick(dist, tick);
    }

    private double computeTarget(double entry, double stopDistance, int n, boolean isLong) {
        double mult;
        if (riskProfile == null) {
            mult = n == 1 ? 1.0 : n == 2 ? 1.8 : 2.8;
        } else {
            mult = n == 1 ? (riskProfile.getTarget1Multiplier() != null ? riskProfile.getTarget1Multiplier() : 1.0)
                    : n == 2 ? (riskProfile.getTarget2Multiplier() != null ? riskProfile.getTarget2Multiplier() : 1.8)
                    : (riskProfile.getTarget3Multiplier() != null ? riskProfile.getTarget3Multiplier() : 2.8);
        }
        double dist = stopDistance * mult;
        return isLong ? entry + dist : entry - dist;
    }

    private double roundToTick(double value, double tick) {
        double t = tick > 0 ? tick : 0.05;
        return Math.round(value / t) * t;
    }

    private void handleTicks(List<Tick> ticks) {
        if (ticks == null) return;
        for (Tick tick : ticks) {
            try {
                processTick(tick);
            } catch (Exception e) {
                log.error("Tick processing failed", e);
            }
        }
    }

    private void processTick(Tick tick) {
        Long token = tick.getInstrumentToken();
        ActiveTradeState state = activeTradeStore.getByToken(token);
        if (state == null) return;

        double ltp = tick.getLastTradedPrice();
        if (ltp <= 0) return;
        state.setLastLtp(ltp);

        orderFlowEngine.onTick(state.getTradingSymbol(), ltp, System.currentTimeMillis());
        double flowScore = orderFlowEngine.score(state.getTradingSymbol());

        trailingStopEngine.updateTrailingStop(state, ltp, flowScore);

        String action = trailingStopEngine.checkExit(state, ltp);
        if (action != null) {
            queueExit(state, action, ltp, flowScore);
        }
    }

    private void queueExit(ActiveTradeState state, String action, double ltp, double flowScore) {
        String symbol = state.getTradingSymbol();
        if (state.isExitInFlight()) return;
        state.setExitInFlight(true);

        try {
            int qtyToExit;
            boolean finalExit;

            if ("TARGET1".equals(action) || "TARGET2".equals(action)) {
                qtyToExit = Math.max(1, state.getRemainingQuantity() / 3);
                finalExit = false;
            } else {
                qtyToExit = state.getRemainingQuantity();
                finalExit = true;
            }

            if (qtyToExit <= 0) {
                removeActive(symbol);
                return;
            }

            String kotakSymbol = normalizeKotakSymbol(symbol);
            String response = kotakApiService.placeIntradayLimitOrder(
                    kotakSymbol, qtyToExit, ltp, state.getExitSide());

            log.info("Exit placed {} qty={} action={} response={}", symbol, qtyToExit, action, response);

            if ("TARGET1".equals(action)) state.setTarget1Done(true);
            else if ("TARGET2".equals(action)) state.setTarget2Done(true);
            else if ("TARGET3".equals(action)) state.setTarget3Done(true);

            state.setRemainingQuantity(state.getRemainingQuantity() - qtyToExit);

            asyncAuditService.saveExitAudit(
                    symbol, ltp, flowScore, "PLACED",
                    action + " | qty=" + qtyToExit + " | side=" + state.getExitSide());

            if (finalExit || state.getRemainingQuantity() <= 0) {
                removeActive(symbol);
            } else {
                state.setExitInFlight(false);
            }

        } catch (Exception e) {
            log.error("Exit failed {}: {}", symbol, e.getMessage());
            state.setExitInFlight(false);
            asyncAuditService.saveExitAudit(symbol, ltp, flowScore, "FAILED", e.getMessage());
        }
    }

    private void removeActive(String symbol) {
        ActiveTradeState removed = activeTradeStore.getBySymbol(symbol);
        if (removed != null && removed.getInstrumentToken() != null) {
            kiteTickerService.unsubscribe(List.of(removed.getInstrumentToken()));
        }
        activeTradeStore.remove(symbol);
        orderFlowEngine.clear(symbol);
    }

    private String normalizeKotakSymbol(String symbol) {
        if (symbol == null || symbol.isBlank()) return symbol;
        return symbol.contains("-") ? symbol : (symbol + "-EQ");
    }

    public void manualExit(String symbol) {
        ActiveTradeState state = activeTradeStore.getBySymbol(symbol);
        if (state == null) return;
        double price = state.getLastLtp() != null ? state.getLastLtp() : state.getEntryPrice();
        queueExit(state, "MANUAL_EXIT", price, 0.0);
    }

    public Map<String, Object> snapshot() {
        List<Map<String, Object>> positions = new ArrayList<>();
        double totalPnl = 0;
        int totalQty = 0;

        for (ActiveTradeState s : activeTradeStore.all()) {
            double entry = s.getEntryPrice();
            double ltp = s.getLastLtp() != null ? s.getLastLtp() : entry;
            boolean isLong = "BUY".equals(s.getDirection());
            int qty = s.getRemainingQuantity();
            double pnl = isLong ? (ltp - entry) * qty : (entry - ltp) * qty;

            totalPnl += pnl;
            totalQty += qty;

            Map<String, Object> m = new HashMap<>();
            m.put("symbol", s.getTradingSymbol());
            m.put("direction", s.getDirection());
            m.put("entryPrice", entry);
            m.put("lastLtp", ltp);
            m.put("remainingQuantity", qty);
            m.put("trailingStopLoss", s.getTrailingStopLoss());
            m.put("target1Price", s.getTarget1Price());
            m.put("target2Price", s.getTarget2Price());
            m.put("target3Price", s.getTarget3Price());
            m.put("target1Done", s.isTarget1Done());
            m.put("target2Done", s.isTarget2Done());
            m.put("target3Done", s.isTarget3Done());
            m.put("pnl", pnl);
            positions.add(m);
        }

        Map<String, Object> summary = new HashMap<>();
        summary.put("activeCount", positions.size());
        summary.put("totalQuantity", totalQty);
        summary.put("totalPnl", totalPnl);

        Map<String, Object> res = new HashMap<>();
        res.put("positions", positions);
        res.put("summary", summary);
        return res;
    }
}