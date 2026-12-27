package com.algotrade.trading.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.trading.config.MonitorProperties;
import com.algotrade.trading.repository.NseInstrumentRepository;
import com.algotrade.trading.repository.TradeMonitorRepository;

class PositionMonitorServiceTest {

    private ActiveTradeStore tradeStore;
    private KiteTickerService tickerService;
    private KotakApiService kotakApiService;
    private AsyncAuditService auditService;
    private PositionMonitorService service;

    @BeforeEach
    void setUp() {
        tradeStore = new ActiveTradeStore();
        tickerService = mock(KiteTickerService.class);
        kotakApiService = mock(KotakApiService.class);
        auditService = mock(AsyncAuditService.class);
        service = new PositionMonitorService(
            tradeStore,
            tickerService,
            mock(KiteClientProvider.class),
            kotakApiService,
            mock(OrderFlowEngine.class),
            mock(TrailingStopEngine.class),
            mock(TradeMonitorRepository.class),
            mock(NseInstrumentRepository.class),
            auditService,
            new MonitorProperties());
    }

    @Test
    void manualExitPlacesOrderAtLastPriceAndRemovesActiveTrade() {
        ActiveTradeState state = activeTrade(5);
        state.setLastLtp(101.25);
        tradeStore.add(state);
        when(kotakApiService.placeIntradayLimitOrder("INFY-EQ", 5, 101.25, "SELL"))
            .thenReturn("order-1");

        service.manualExit("INFY");

        verify(kotakApiService).placeIntradayLimitOrder("INFY-EQ", 5, 101.25, "SELL");
        verify(tickerService).unsubscribe(List.of(123L));
        verify(auditService).saveExitAudit(eq("INFY"), eq(101.25), eq(0.0),
            eq("PLACED"), eq("MANUAL_EXIT | qty=5 | side=SELL"));
        verify(auditService).finalizeTradeMonitor("INFY", 101.25, "MANUAL_EXIT", 95.0, "EXITED");
        assertFalse(tradeStore.contains("INFY"));
    }

    @Test
    void manualExitWithoutLiveQuantityFinalizesWithoutSendingAnOrder() {
        tradeStore.add(activeTrade(0));

        service.manualExit("INFY");

        verify(kotakApiService, never()).placeIntradayLimitOrder(
            org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyInt(),
            org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyString());
        verify(auditService).finalizeTradeMonitor("INFY", 100.0, "MANUAL_EXIT", 95.0, "EXITED");
        assertFalse(tradeStore.contains("INFY"));
    }

    @Test
    void failedExitKeepsTradeActiveAndAllowsAnotherAttempt() {
        ActiveTradeState state = activeTrade(2);
        tradeStore.add(state);
        when(kotakApiService.placeIntradayLimitOrder("INFY-EQ", 2, 100.0, "SELL"))
            .thenThrow(new RuntimeException("broker unavailable"));

        service.manualExit("INFY");

        assertTrue(tradeStore.contains("INFY"));
        assertFalse(state.isExitInFlight());
        verify(auditService).saveExitAudit("INFY", 100.0, 0.0, "FAILED", "broker unavailable");
    }

    @Test
    void manualExitForMissingTradeDoesNothing() {
        service.manualExit("INFY");

        verify(kotakApiService, never()).placeIntradayLimitOrder(
            org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyInt(),
            org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyString());
    }

    private ActiveTradeState activeTrade(int quantity) {
        return ActiveTradeState.builder()
            .tradingSymbol("INFY")
            .instrumentToken(123L)
            .direction("BUY")
            .entryPrice(100.0)
            .initialStopLoss(95.0)
            .trailingStopLoss(95.0)
            .liveQuantity(quantity)
            .exitSide("SELL")
            .active(true)
            .build();
    }
}
