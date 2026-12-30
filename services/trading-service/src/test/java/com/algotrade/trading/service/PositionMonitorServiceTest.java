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
import com.algotrade.trading.dto.KotakPosition;
import com.algotrade.trading.entity.AverageTrueRange;
import com.algotrade.trading.entity.NseInstrument;
import com.algotrade.trading.entity.RiskProfile;
import com.algotrade.trading.repository.AverageTrueRangeRepository;
import com.algotrade.trading.repository.NseInstrumentRepository;
import com.algotrade.trading.repository.RiskProfileRepository;

class PositionMonitorServiceTest {

    private ActiveTradeStore tradeStore;
    private KiteTickerService tickerService;
    private KiteClientProvider kiteClientProvider;
    private KotakApiService kotakApiService;
    private AsyncAuditService auditService;
    private NseInstrumentRepository instrumentRepository;
    private AverageTrueRangeRepository atrRepository;
    private RiskProfileRepository riskProfileRepository;
    private PositionMonitorService service;

    @BeforeEach
    void setUp() {
        tradeStore = new ActiveTradeStore();
        tickerService = mock(KiteTickerService.class);
        kiteClientProvider = mock(KiteClientProvider.class);
        kotakApiService = mock(KotakApiService.class);
        auditService = mock(AsyncAuditService.class);
        instrumentRepository = mock(NseInstrumentRepository.class);
        atrRepository = mock(AverageTrueRangeRepository.class);
        riskProfileRepository = mock(RiskProfileRepository.class);
        MonitorProperties monitorProperties = new MonitorProperties();
        monitorProperties.setReconcileIntervalMs(3_600_000);
        service = new PositionMonitorService(
            tradeStore,
            tickerService,
            kiteClientProvider,
            kotakApiService,
            mock(OrderFlowEngine.class),
            mock(TrailingStopEngine.class),
            instrumentRepository,
            atrRepository,
            riskProfileRepository,
            auditService,
            monitorProperties);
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
        assertFalse(tradeStore.contains("INFY"));
    }

    @Test
    void manualExitWithoutRemainingQuantityRemovesTradeWithoutSendingOrder() {
        tradeStore.add(activeTrade(0));

        service.manualExit("INFY");

        verify(kotakApiService, never()).placeIntradayLimitOrder(
            org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyInt(),
            org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyString());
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
            .stopLossPrice(95.0)
            .trailingStopLoss(95.0)
            .target1Price(110.0)
            .target2Price(120.0)
            .target3Price(130.0)
            .totalQuantity(quantity)
            .remainingQuantity(quantity)
            .exitSide("SELL")
            .active(true)
            .build();
    }

    @Test
    void snapshotCalculatesPnlAndPositionTotals() {
        ActiveTradeState state = activeTrade(4);
        state.setLastLtp(105.0);
        tradeStore.add(state);

        var snapshot = service.snapshot();
        var summary = (java.util.Map<?, ?>) snapshot.get("summary");
        var position = (java.util.Map<?, ?>) ((List<?>) snapshot.get("positions")).get(0);

        org.junit.jupiter.api.Assertions.assertEquals(20.0, summary.get("totalPnl"));
        org.junit.jupiter.api.Assertions.assertEquals(4, summary.get("totalQuantity"));
        org.junit.jupiter.api.Assertions.assertEquals(20.0, position.get("pnl"));
    }

    @Test
    void shortPositionSnapshotUsesShortPnlFormula() {
        ActiveTradeState state = activeTrade(3);
        state.setDirection("SELL");
        state.setLastLtp(95.0);
        tradeStore.add(state);

        var snapshot = service.snapshot();
        var position = (java.util.Map<?, ?>) ((List<?>) snapshot.get("positions")).get(0);

        org.junit.jupiter.api.Assertions.assertEquals(15.0, position.get("pnl"));
    }

    @Test
    void manualExitUsesRemainingQuantityAfterPartialTargets() {
        ActiveTradeState state = activeTrade(10);
        state.setRemainingQuantity(4);
        state.setLastLtp(102.0);
        tradeStore.add(state);
        when(kotakApiService.placeIntradayLimitOrder("INFY-EQ", 4, 102.0, "SELL"))
            .thenReturn("order-2");

        service.manualExit("INFY");

        verify(kotakApiService).placeIntradayLimitOrder("INFY-EQ", 4, 102.0, "SELL");
    }

    @Test
    void reconciliationBuildsLongPositionUsingLoadedRiskAndAtr() throws Throwable {
        NseInstrument instrument = NseInstrument.builder()
            .tradingSymbol("INFY").instrumentToken(123L).tickSize(0.05).build();
        when(instrumentRepository.findAll()).thenReturn(List.of(instrument));
        when(instrumentRepository.findByTradingSymbol("INFY")).thenReturn(java.util.Optional.of(instrument));
        when(atrRepository.findAll()).thenReturn(List.of(
            AverageTrueRange.builder().instrumentToken("123").trueRange(2.0).build()));
        when(riskProfileRepository.findTopByIsDefaultTrueAndIsActiveTrue()).thenReturn(java.util.Optional.of(
            RiskProfile.builder().atrMultiplier(1.5).target1Multiplier(1.0)
                .target2Multiplier(2.0).target3Multiplier(3.0).build()));
        when(kotakApiService.getActivePositions()).thenReturn(List.of(
            KotakPosition.builder().symbol("INFY").tradingSymbol("INFY-EQ")
                .netQty(6).avgPrice(100.0).instrumentToken(123L).build()));

        service.start();
        try {
            invokeReconciliation();

            ActiveTradeState state = tradeStore.getBySymbol("INFY");
            org.junit.jupiter.api.Assertions.assertEquals("BUY", state.getDirection());
            org.junit.jupiter.api.Assertions.assertEquals(6, state.getRemainingQuantity());
            org.junit.jupiter.api.Assertions.assertEquals(97.0, state.getStopLossPrice());
            org.junit.jupiter.api.Assertions.assertEquals(103.0, state.getTarget1Price());
            org.junit.jupiter.api.Assertions.assertEquals(106.0, state.getTarget2Price());
            verify(tickerService).subscribe(List.of(123L));
        } finally {
            service.stop();
        }
    }

    @Test
    void targetExitReducesRemainingQuantityAndKeepsTradeOpen() throws Exception {
        ActiveTradeState state = activeTrade(10);
        tradeStore.add(state);
        when(kotakApiService.placeIntradayLimitOrder("INFY-EQ", 3, 110.0, "SELL"))
            .thenReturn("partial-exit");

        invokeQueueExit(state, "TARGET1", 110.0);

        org.junit.jupiter.api.Assertions.assertEquals(7, state.getRemainingQuantity());
        assertTrue(state.isTarget1Done());
        assertFalse(state.isExitInFlight());
        assertTrue(tradeStore.contains("INFY"));
        verify(kotakApiService).placeIntradayLimitOrder("INFY-EQ", 3, 110.0, "SELL");
    }

    private void invokeReconciliation() throws Exception {
        var method = PositionMonitorService.class.getDeclaredMethod("reconcilePositions");
        method.setAccessible(true);
        method.invoke(service);
    }

    private void invokeQueueExit(ActiveTradeState state, String action, double ltp) throws Exception {
        var method = PositionMonitorService.class.getDeclaredMethod(
            "queueExit", ActiveTradeState.class, String.class, double.class, double.class);
        method.setAccessible(true);
        method.invoke(service, state, action, ltp, 0.0);
    }
}
