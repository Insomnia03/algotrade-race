package com.algotrade.trading.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.trading.entity.ExecutionAudit;
import com.algotrade.trading.repository.ExecutionAuditRepository;
import com.algotrade.trading.service.ActiveTradeState;
import com.algotrade.trading.service.ActiveTradeStore;
import com.algotrade.trading.service.KiteTickerService;
import com.algotrade.trading.service.PositionMonitorService;

class TradingControllerTest {

    private ActiveTradeStore store;
    private ExecutionAuditRepository auditRepository;
    private PositionMonitorService monitorService;
    private KiteTickerService tickerService;
    private TradingController controller;

    @BeforeEach
    void setUp() {
        store = new ActiveTradeStore();
        auditRepository = mock(ExecutionAuditRepository.class);
        monitorService = mock(PositionMonitorService.class);
        tickerService = mock(KiteTickerService.class);
        controller = new TradingController(store, auditRepository, monitorService, tickerService);
    }

    @Test
    void activeEndpointMapsTradeStateForApiResponse() {
        store.add(ActiveTradeState.builder()
            .tradingSymbol("INFY")
            .direction("BUY")
            .entryPrice(100.0)
            .target1Price(110.0)
            .target2Price(120.0)
            .target3Price(130.0)
            .trailingStopLoss(95.0)
            .lastLtp(105.0)
            .remainingQuantity(5)
            .exitSide("SELL")
            .active(true)
            .build());

        var result = controller.activeTrades();

        assertEquals(1, result.getBody().size());
        assertEquals("INFY", result.getBody().get(0).get("symbol"));
        assertEquals(105.0, result.getBody().get(0).get("lastLtp"));
        assertEquals(5, result.getBody().get(0).get("remainingQuantity"));
        assertEquals(120.0, result.getBody().get(0).get("target2Price"));
        assertEquals("SELL", result.getBody().get(0).get("exitSide"));
        assertEquals(true, result.getBody().get(0).get("active"));
    }

    @Test
    void tickerStatusReturnsActiveCountAndSymbols() {
        store.add(ActiveTradeState.builder().tradingSymbol("INFY").build());
        store.add(ActiveTradeState.builder().tradingSymbol("TCS").build());

        var result = controller.tickerStatus().getBody();

        assertEquals(2, result.get("activeTrades"));
        assertEquals(store.allSymbols(), result.get("symbols"));
    }

    @Test
    void manualExitRejectsUnknownSymbolAndRequestsExitForKnownTrade() {
        assertEquals("No active trade for symbol",
            controller.manualExit("INFY").getBody().get("error"));
        verify(monitorService, never()).manualExit("INFY");

        store.add(ActiveTradeState.builder().tradingSymbol("INFY").build());
        assertEquals("exit requested",
            controller.manualExit("INFY").getBody().get("status"));
        verify(monitorService).manualExit("INFY");
    }

    @Test
    void recentAuditReturnsRepositoryResults() {
        List<ExecutionAudit> audits = List.of(ExecutionAudit.builder().tradingSymbol("INFY").build());
        when(auditRepository.findTop200ByOrderByIdDesc()).thenReturn(audits);

        assertEquals(audits, controller.recentAudit().getBody());
    }

    @Test
    void snapshotDelegatesToPositionMonitor() {
        var snapshot = java.util.Map.<String, Object>of("summary", java.util.Map.of("activeCount", 0));
        when(monitorService.snapshot()).thenReturn(snapshot);

        assertEquals(snapshot, controller.snapshot().getBody());
    }
}
