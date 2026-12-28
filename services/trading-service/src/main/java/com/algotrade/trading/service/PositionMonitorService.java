package com.algotrade.trading.service;

import com.algotrade.trading.config.MonitorProperties;
import com.algotrade.trading.entity.NseInstrument;
import com.algotrade.trading.entity.TradeMonitor;
import com.algotrade.trading.repository.NseInstrumentRepository;
import com.algotrade.trading.repository.TradeMonitorRepository;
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
    private final TradeMonitorRepository tradeMonitorRepository;
    private final NseInstrumentRepository instrumentRepository;
    private final AsyncAuditService asyncAuditService;
    private final MonitorProperties monitorProperties;

    private ScheduledExecutorService reconciler;

    @PostConstruct
    public void start() throws KiteException {
        rehydrateFromDb();

        kiteTickerService.setTickHandler(this::handleTicks);
        if (kiteClientProvider.hasActiveToken()) {
            kiteTickerService.connect();
            subscribeAllActive();
        } else {
            log.warn("No active Zerodha token; WebSocket not started");
        }

        reconciler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "KotakReconciler");
            t.setDaemon(true);
            return t;
        });
        reconciler.scheduleAtFixedRate(
                this::reconcileQuantities,
                monitorProperties.getReconcileIntervalMs(),
                monitorProperties.getReconcileIntervalMs(),
                TimeUnit.MILLISECONDS
        );

        log.info("PositionMonitorService started. Active trades: {}", activeTradeStore.all().size());
    }

    @PreDestroy
    public void stop() {
        if (reconciler != null) reconciler.shutdownNow();
        kiteTickerService.disconnect();
        log.info("PositionMonitorService stopped");
    }

    private void rehydrateFromDb() {
        List<TradeMonitor> active = tradeMonitorRepository.findByStatusIn(
                List.of("PENDING", "ACTIVE", "PARTIAL_EXIT"));

        for (TradeMonitor tm : active) {
            Optional<NseInstrument> instOpt = instrumentRepository.findByTradingSymbol(tm.getTradingSymbol());
            if (instOpt.isEmpty()) {
                log.warn("No instrument found for symbol {}", tm.getTradingSymbol());
                continue;
            }
            NseInstrument inst = instOpt.get();

            String exitSide = "BUY".equals(tm.getDirection()) ? "SELL" : "BUY";
            double entry = tm.getEntryPrice();
            double stop = tm.getInitialStoploss() != null ? tm.getInitialStoploss() : entry;
            double trailDelta = Math.max(Math.abs(entry - stop), 0.05);

            ActiveTradeState state = ActiveTradeState.builder()
                    .tradingSymbol(tm.getTradingSymbol())
                    .instrumentToken(inst.getInstrumentToken())
                    .direction(tm.getDirection())
                    .entryPrice(entry)
                    .targetPrice(tm.getTargetPrice() != null ? tm.getTargetPrice() : 0.0)
                    .initialStopLoss(stop)
                    .trailingStopLoss(tm.getTrailingStoploss() != null ? tm.getTrailingStoploss() : stop)
                    .maxPrice(entry)
                    .minPrice(entry)
                    .trailDelta(trailDelta)
                    .tickSize(inst.getTickSize() != null ? inst.getTickSize() : 0.05)
                    .liveQuantity(tm.getQuantity() != null ? tm.getQuantity() : 0)
                    .exitSide(exitSide)
                    .active(true)
                    .exitInFlight(false)
                    .build();

            activeTradeStore.add(state);
        }
        log.info("Rehydrated {} active trades from DB", activeTradeStore.all().size());
    }

    private void subscribeAllActive() {
        List<Long> tokens = new ArrayList<>();
        for (ActiveTradeState state : activeTradeStore.all()) {
            if (state.getInstrumentToken() != null) {
                tokens.add(state.getInstrumentToken());
            }
        }
        if (!tokens.isEmpty()) {
            kiteTickerService.subscribe(tokens);
            log.info("Subscribed {} tokens to KiteTicker", tokens.size());
        }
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
        String symbol = activeTradeStore.symbolForToken(token);
        if (symbol == null) return;

        ActiveTradeState state = activeTradeStore.getByToken(token);
        if (state == null) return;

        double ltp = tick.getLastTradedPrice();
        if (ltp <= 0) return;
        state.setLastLtp(ltp);

        orderFlowEngine.onTick(symbol, ltp, System.currentTimeMillis());
        double flowScore = orderFlowEngine.score(symbol);

        trailingStopEngine.updateTrailingStop(state, ltp, flowScore);

        String exitReason = trailingStopEngine.checkExitReason(state, ltp);
        if (exitReason != null) {
            queueExit(state, exitReason, ltp, flowScore);
        }
    }

    private void queueExit(ActiveTradeState state, String reason, double ltp, double flowScore) {
        String symbol = state.getTradingSymbol();

        if (state.isExitInFlight()) return;
        state.setExitInFlight(true);

        try {
            int qty = state.getLiveQuantity();
            if (qty <= 0) {
                removeActive(symbol);
                asyncAuditService.finalizeTradeMonitor(
                        symbol, ltp, reason, state.getTrailingStopLoss(), "EXITED");
                return;
            }

            String kotakSymbol = normalizeKotakSymbol(symbol);
            String response = kotakApiService.placeIntradayLimitOrder(
                    kotakSymbol,
                    qty,
                    ltp,
                    state.getExitSide()
            );

            log.info("Exit placed for {} qty={} side={} reason={} response={}",
                    symbol, qty, state.getExitSide(), reason, response);

            removeActive(symbol);

            asyncAuditService.saveExitAudit(
                    symbol, ltp, flowScore, "PLACED",
                    reason + " | qty=" + qty + " | side=" + state.getExitSide());
            asyncAuditService.finalizeTradeMonitor(
                    symbol, ltp, reason, state.getTrailingStopLoss(), "EXITED");

        } catch (Exception e) {
            log.error("Exit failed for {}: {}", symbol, e.getMessage());
            state.setExitInFlight(false);
            asyncAuditService.saveExitAudit(
                    symbol, ltp, flowScore, "FAILED", e.getMessage());
        }
    }

    private void reconcileQuantities() {
        if (activeTradeStore.isEmpty()) return;

        try {
            Map<String, Integer> positions = kotakApiService.getActivePositionQuantities();

            for (ActiveTradeState state : activeTradeStore.all()) {
                String sym = state.getTradingSymbol();
                String kotakSym = normalizeKotakSymbol(sym);

                Integer qty = positions.get(sym);
                if (qty == null) qty = positions.get(kotakSym);
                if (qty == null) qty = 0;

                state.setLiveQuantity(qty);

                if (qty == 0) {
                    log.info("Kotak quantity 0 for {}; removing active trade", sym);
                    removeActive(sym);
                    asyncAuditService.finalizeTradeMonitor(
                            sym, null, "KOTAK_CLOSED", state.getTrailingStopLoss(), "EXITED");
                }
            }
        } catch (Exception e) {
            log.warn("Position reconciliation failed: {}", e.getMessage());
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
        double pnl = isLong
                ? (ltp - entry) * s.getLiveQuantity()
                : (entry - ltp) * s.getLiveQuantity();

        totalPnl += pnl;
        totalQty += s.getLiveQuantity();

        Map<String, Object> m = new HashMap<>();
        m.put("symbol", s.getTradingSymbol());
        m.put("direction", s.getDirection());
        m.put("entryPrice", entry);
        m.put("lastLtp", ltp);
        m.put("liveQuantity", s.getLiveQuantity());
        m.put("trailingStopLoss", s.getTrailingStopLoss());
        m.put("targetPrice", s.getTargetPrice());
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