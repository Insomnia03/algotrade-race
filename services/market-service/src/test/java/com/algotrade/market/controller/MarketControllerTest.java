package com.algotrade.market.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.algotrade.market.entity.SignalDecision;
import com.algotrade.market.repository.SignalDecisionRepository;
import com.algotrade.market.service.AverageTrueRangeService;
import com.algotrade.market.service.InstrumentSyncService;
import com.algotrade.market.service.VolumeAnalysisService;
import com.algotrade.market.service.ZerodhaAuthService;

class MarketControllerTest {

    private ZerodhaAuthService authService;
    private InstrumentSyncService instrumentSyncService;
    private VolumeAnalysisService volumeService;
    private AverageTrueRangeService atrService;
    private SignalDecisionRepository signalRepository;
    private MarketController controller;

    @BeforeEach
    void setUp() {
        authService = mock(ZerodhaAuthService.class);
        instrumentSyncService = mock(InstrumentSyncService.class);
        volumeService = mock(VolumeAnalysisService.class);
        atrService = mock(AverageTrueRangeService.class);
        signalRepository = mock(SignalDecisionRepository.class);
        controller = new MarketController(authService, instrumentSyncService,
            volumeService, atrService, signalRepository);
    }

    @Test
    void returnsZerodhaLoginUrl() {
        when(authService.getLoginUrl()).thenReturn("https://broker.example/login");

        assertEquals("https://broker.example/login",
            controller.loginUrl().getBody().get("loginUrl"));
    }

    @Test
    void callbackReportsSuccessAndConvertsServiceFailureToBadRequest() throws Throwable {
        assertEquals("success", controller.callback("request-token").getBody().get("status"));

        org.mockito.Mockito.doThrow(new IllegalStateException("invalid request token"))
            .when(authService).handleCallback("bad-token");
        var failure = controller.callback("bad-token");

        assertEquals(HttpStatus.BAD_REQUEST, failure.getStatusCode());
        assertEquals("invalid request token", failure.getBody().get("error"));
        verify(authService).handleCallback("request-token");
    }

    @Test
    void refreshEndpointsReturnProcessedCounts() throws Throwable {
        when(instrumentSyncService.syncInstruments()).thenReturn(12);
        when(volumeService.calculateAndStoreAll()).thenReturn(8);
        when(atrService.calculateAndStoreAll()).thenReturn(7);

        assertEquals(12, controller.syncInstruments().getBody().get("count"));
        assertEquals(8, controller.refreshVolume().getBody().get("count"));
        assertEquals(7, controller.refreshAtr().getBody().get("count"));
    }

    @Test
    void returnsRecentSignalDecisions() {
        List<SignalDecision> signals = List.of(
            SignalDecision.builder().tradingSymbol("INFY").accepted(true).build());
        when(signalRepository.findTop200ByOrderByIdDesc()).thenReturn(signals);

        assertEquals(signals, controller.recentSignals().getBody());
    }

    @Test
    void returnsPagedSignalsWithRequestedSort() {
        Page<SignalDecision> page = new PageImpl<>(List.of(
            SignalDecision.builder().tradingSymbol("INFY").build()));
        when(signalRepository.findAll(org.mockito.ArgumentMatchers.any(Pageable.class))).thenReturn(page);

        Page<SignalDecision> response = controller.signals(2, 10, "tradingSymbol,asc", null).getBody();

        assertEquals(page, response);
        verify(signalRepository).findAll(PageRequest.of(2, 10,
            Sort.by(Sort.Direction.ASC, "tradingSymbol")));
    }

    @Test
    void filtersPagedSignalsBySymbolOrReason() {
        Page<SignalDecision> page = new PageImpl<>(List.of());
        when(signalRepository.findByTradingSymbolContainingIgnoreCaseOrReasonContainingIgnoreCase(
            org.mockito.ArgumentMatchers.eq("infy"),
            org.mockito.ArgumentMatchers.eq("infy"),
            org.mockito.ArgumentMatchers.any(Pageable.class))).thenReturn(page);

        Page<SignalDecision> response = controller.signals(0, 20, "id,desc", "infy").getBody();

        assertEquals(page, response);
        verify(signalRepository).findByTradingSymbolContainingIgnoreCaseOrReasonContainingIgnoreCase(
            "infy", "infy", PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "id")));
    }
}
