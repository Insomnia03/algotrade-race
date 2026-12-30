package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.market.dto.PriceAction;
import com.algotrade.market.dto.TradeSignal;
import com.algotrade.market.dto.Veto;
import com.algotrade.market.entity.FilterConfig;
import com.algotrade.market.repository.FilterConfigRepository;
import com.zerodhatech.models.HistoricalData;

class ScreeningPipelineTest {

    private FilterConfigRepository filterRepository;
    private PriceActionService priceActionService;
    private VetoService vetoService;
    private MarketSignalEngine signalEngine;
    private ScreeningPipeline pipeline;

    @BeforeEach
    void setUp() {
        filterRepository = mock(FilterConfigRepository.class);
        priceActionService = mock(PriceActionService.class);
        vetoService = mock(VetoService.class);
        signalEngine = mock(MarketSignalEngine.class);
        pipeline = new ScreeningPipeline(filterRepository, priceActionService, vetoService, signalEngine);
    }

    @Test
    void rejectsInsufficientCandlesWithoutReadingFilterConfiguration() {
        ScreeningPipeline.PipelineResult result = evaluate(List.of());

        assertFalse(result.isAccepted());
        assertEquals("INSUFFICIENT_DATA", result.getReason());
        verify(filterRepository, never()).findByFilterName(any());
    }

    @Test
    void loadsFilterSettingsInOneSnapshot() {
        when(filterRepository.findAll()).thenReturn(List.of(
            FilterConfig.builder().filterName("VOLUME_GATE").enabled(true).build(),
            FilterConfig.builder().filterName("PRICE_ACTION").enabled(false).build()));

        Map<String, Boolean> settings = pipeline.loadEnabledFilterSnapshot();

        assertEquals(Map.of("VOLUME_GATE", true, "PRICE_ACTION", false), settings);
        verify(filterRepository).findAll();
    }

    @Test
    void enabledVolumeGateRejectsBeforePriceActionOrSignalEngine() {
        when(filterRepository.findByFilterName("VOLUME_GATE"))
            .thenReturn(Optional.of(FilterConfig.builder().enabled(true).build()));

        ScreeningPipeline.PipelineResult result = pipeline.evaluate(
            "token", "INFY", threeCandles(), threeCandles(), threeCandles(),
            100, 1.5, 1.2, 1.0, 0.1, 2, 100, 1, 1
        );

        assertEquals("VOLUME_FILTER_FAIL", result.getReason());
        assertEquals("VOLUME_GATE", result.getDiagnostics().get("failedAt"));
        assertEquals(false, result.getDiagnostics().get("filters.VOLUME_GATE.passed"));
        assertEquals(1.5, result.getDiagnostics().get("volume.currentRatio"));
        assertEquals(1.6, result.getDiagnostics().get("volume.threshold.current"));
        verify(priceActionService, never()).buildPriceAction(any(), any(), anyList());
        verify(signalEngine, never()).decide(any(), anyList(), anyList(), anyDouble(),
            anyDouble(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), anyDouble(),
            anyDouble(), anyDouble(), anyDouble(), any());
    }

    @Test
    void enabledPriceActionGateRejectsNullPatternBeforeVeto() {
        when(filterRepository.findByFilterName(any()))
            .thenReturn(Optional.of(FilterConfig.builder().enabled(true).build()));
        when(priceActionService.buildPriceAction(eq("token"), eq("09:30"), anyList()))
            .thenReturn(null);

        ScreeningPipeline.PipelineResult result = evaluate(threeCandles());

        assertEquals("PRICE_ACTION_FAIL", result.getReason());
        verify(vetoService, never()).calculateVeto(anyList(), anyDouble());
    }

    @Test
    void disabledOptionalGatesPassAndReturnSignalEngineDecision() {
        when(filterRepository.findByFilterName(any())).thenReturn(Optional.of(
            FilterConfig.builder().enabled(false).build()));
        TradeSignal signal = TradeSignal.builder()
            .shouldTrade(true)
            .side("BUY")
            .reason("ACCEPTED")
            .build();
        when(signalEngine.decide(any(), anyList(), anyList(), anyDouble(), anyDouble(),
            anyDouble(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), anyDouble(),
            anyDouble(), anyDouble(), any())).thenReturn(signal);

        ScreeningPipeline.PipelineResult result = evaluate(threeCandles());

        assertTrue(result.isAccepted());
        assertSame(signal, result.getSignal());
        assertEquals("ACCEPTED", result.getReason());
        verify(priceActionService, never()).buildPriceAction(any(), any(), anyList());
        verify(vetoService, never()).calculateVeto(anyList(), anyDouble());
    }

    private ScreeningPipeline.PipelineResult evaluate(List<HistoricalData> candles) {
        return pipeline.evaluate("token", "INFY", candles, candles, candles,
            100, 1.6, 1.2, 1.0, 0.1, 2, 100, 1, 1);
    }

    private List<HistoricalData> threeCandles() {
        HistoricalData first = new HistoricalData();
        first.timeStamp = "2026-12-27 09:25:00";
        HistoricalData second = new HistoricalData();
        second.timeStamp = "2026-12-27 09:30:00";
        HistoricalData third = new HistoricalData();
        third.timeStamp = "2026-12-27 09:35:00";
        return List.of(first, second, third);
    }
}
