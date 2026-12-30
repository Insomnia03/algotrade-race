package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.market.config.RiskProperties;
import com.algotrade.market.config.SchedulerProperties;
import com.algotrade.market.entity.NseInstrument;
import com.algotrade.market.entity.VolumeAnalysis;
import com.algotrade.market.repository.AverageTrueRangeRepository;
import com.algotrade.market.repository.NseInstrumentRepository;
import com.algotrade.market.repository.RiskProfileRepository;
import com.algotrade.market.repository.TradeMonitorRepository;
import com.algotrade.market.repository.TradingSettingsRepository;
import com.algotrade.market.repository.VolumeAnalysisRepository;
import com.zerodhatech.models.HistoricalData;

class MarketSchedulerServiceTest {

    private KotakApiService kotakApiService;
    private KiteDataService kiteDataService;
    private ScreeningPipeline screeningPipeline;
    private AsyncPersistenceService asyncPersistenceService;
    private MarketSchedulerService service;

    @BeforeEach
    void setUp() {
        kotakApiService = mock(KotakApiService.class);
        kiteDataService = mock(KiteDataService.class);
        screeningPipeline = mock(ScreeningPipeline.class);
        asyncPersistenceService = mock(AsyncPersistenceService.class);
        service = new MarketSchedulerService(
            new SchedulerProperties(),
            new RiskProperties(),
            mock(NseInstrumentRepository.class),
            mock(VolumeAnalysisRepository.class),
            mock(AverageTrueRangeRepository.class),
            mock(RiskProfileRepository.class),
            mock(TradingSettingsRepository.class),
            mock(TradeMonitorRepository.class),
            kiteDataService,
            screeningPipeline,
            mock(RiskEngine.class),
            kotakApiService,
            asyncPersistenceService);
    }

    @Test
    void pendingOrderBecomesPositionWhenBrokerReportsNonzeroQuantity() throws Exception {
        pendingSymbols().add("INFY");
        pendingCycles().put("INFY", 0);
        when(kotakApiService.getActivePositionQuantities()).thenReturn(Map.of("INFY-EQ", 10));

        refreshPositions();

        assertFalse(pendingSymbols().contains("INFY"));
        assertFalse(pendingCycles().containsKey("INFY"));
        assertTrue(positionSymbols().contains("INFY"));
    }

    @Test
    void pendingOrderExpiresAfterTwoUnfilledCycles() throws Exception {
        pendingSymbols().add("INFY");
        when(kotakApiService.getActivePositionQuantities()).thenReturn(Map.of());

        refreshPositions();
        assertTrue(pendingSymbols().contains("INFY"));
        assertTrue(pendingCycles().containsKey("INFY"));

        refreshPositions();
        assertFalse(pendingSymbols().contains("INFY"));
        assertFalse(pendingCycles().containsKey("INFY"));
    }

    @Test
    void trackedPositionIsRemovedWhenItDisappearsFromBrokerSnapshot() throws Exception {
        positionSymbols().add("INFY");
        when(kotakApiService.getActivePositionQuantities()).thenReturn(Map.of());

        refreshPositions();

        assertFalse(positionSymbols().contains("INFY"));
    }

    @Test
    void volumeRejectedInstrumentSkipsRemainingMarketDataCallsAndPersistence() throws Throwable {
        String token = "123";
        NseInstrument instrument = NseInstrument.builder()
            .instrumentToken(123L)
            .tradingSymbol("INFY")
            .build();
        VolumeAnalysis volumeAnalysis = VolumeAnalysis.builder()
            .stockSymbol(token)
            .currentVolumeAvg(100.0)
            .prevVolumeAvg(100.0)
            .prevPrevVolumeAvg(100.0)
            .build();
        ScreeningPipeline.VolumeGateResult failedGate =
            mock(ScreeningPipeline.VolumeGateResult.class);
        when(failedGate.isPassed()).thenReturn(false);
        when(screeningPipeline.evaluateVolumeGate(anyDouble(), anyDouble(), anyDouble(), anyMap()))
            .thenReturn(failedGate);
        when(kiteDataService.getOneMinuteCandles(anyString(), any(Date.class), any(Date.class)))
            .thenReturn(oneMinuteCandles());

        Object outcome = processInstrument(
            instrument,
            Map.of(token, volumeAnalysis),
            Map.of(token, 2.0),
            Map.of("VOLUME_GATE", true),
            cycleEnd());

        Method volumePassed = outcome.getClass().getDeclaredMethod("volumePassed");
        Method decision = outcome.getClass().getDeclaredMethod("signalDecision");
        volumePassed.setAccessible(true);
        decision.setAccessible(true);
        assertFalse((boolean) volumePassed.invoke(outcome));
        assertNull(decision.invoke(outcome));
        verify(kiteDataService, times(1))
            .getOneMinuteCandles(anyString(), any(Date.class), any(Date.class));
        verify(kiteDataService, never())
            .getFiveMinuteCandles(anyString(), any(Date.class), any(Date.class));
        verify(kiteDataService, never()).getLtp(anyString());
        verify(asyncPersistenceService, never()).saveSignalDecisions(any());
    }

    @Test
    void nonPositiveVolumeSlopeSkipsRemainingRequestsAndPersistence() throws Throwable {
        String token = "123";
        NseInstrument instrument = NseInstrument.builder()
            .instrumentToken(123L)
            .tradingSymbol("INFY")
            .build();
        VolumeAnalysis volumeAnalysis = VolumeAnalysis.builder()
            .stockSymbol(token)
            .currentVolumeAvg(100.0)
            .prevVolumeAvg(100.0)
            .prevPrevVolumeAvg(100.0)
            .build();
        ScreeningPipeline.VolumeGateResult passingGate =
            mock(ScreeningPipeline.VolumeGateResult.class);
        when(passingGate.isPassed()).thenReturn(true);
        when(passingGate.isThresholdsMet()).thenReturn(true);
        when(screeningPipeline.evaluateVolumeGate(anyDouble(), anyDouble(), anyDouble(), anyMap()))
            .thenReturn(passingGate);
        when(kiteDataService.getOneMinuteCandles(anyString(), any(Date.class), any(Date.class)))
            .thenReturn(oneMinuteCandles());

        Object outcome = processInstrument(
            instrument,
            Map.of(token, volumeAnalysis),
            Map.of(token, 2.0),
            Map.of("VOLUME_GATE", true),
            cycleEnd());

        Method volumePassed = outcome.getClass().getDeclaredMethod("volumePassed");
        Method decision = outcome.getClass().getDeclaredMethod("signalDecision");
        volumePassed.setAccessible(true);
        decision.setAccessible(true);
        assertTrue((boolean) volumePassed.invoke(outcome));
        assertNull(decision.invoke(outcome));
        verify(kiteDataService, never())
            .getFiveMinuteCandles(anyString(), any(Date.class), any(Date.class));
        verify(kiteDataService, never()).getLtp(anyString());
        verify(asyncPersistenceService, never()).saveSignalDecisions(any());
    }

    @Test
    void calculatesPriceAndVolumeSlopesFromRecentChanges() {
        List<HistoricalData> oneMinute = List.of(
            candle(100), candle(100.5), candle(102), candle(103));
        List<HistoricalData> fiveMinute = List.of(candle(101), candle(103));

        assertEquals(3.0, MarketSchedulerService.calculateThreeMinuteSlope(oneMinute), 1e-9);
        assertEquals(2.0, MarketSchedulerService.calculateFiveMinuteSlope(fiveMinute), 1e-9);
        assertEquals(0.6, MarketSchedulerService.calculateVolumeSlope(1.8, 1.2), 1e-9);
    }

    private Object processInstrument(NseInstrument instrument,
                                     Map<String, VolumeAnalysis> volumeMap,
                                     Map<String, Double> atrMap,
                                     Map<String, Boolean> filterSettings,
                                     Date cycleEnd) throws Exception {
        Method method = MarketSchedulerService.class.getDeclaredMethod(
            "processInstrument", NseInstrument.class,
            com.algotrade.market.entity.RiskProfile.class,
            Map.class, Map.class, String.class, Date.class, Map.class);
        method.setAccessible(true);
        return method.invoke(service, instrument, null, volumeMap, atrMap, "09:30",
            cycleEnd, filterSettings);
    }

    private Date cycleEnd() {
        return Date.from(LocalDate.now().atTime(9, 35)
            .atZone(ZoneId.systemDefault()).toInstant());
    }

    private List<HistoricalData> oneMinuteCandles() {
        List<HistoricalData> candles = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            HistoricalData candle = new HistoricalData();
            candle.timeStamp = LocalDate.now().atTime(LocalTime.of(9, 15))
                .plusMinutes(i)
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
            candle.open = 100;
            candle.high = 101;
            candle.low = 99;
            candle.close = 100;
            candle.volume = 100;
            candles.add(candle);
        }
        return candles;
    }

    private HistoricalData candle(double close) {
        HistoricalData candle = new HistoricalData();
        candle.close = close;
        return candle;
    }

    private void refreshPositions() throws Exception {
        Method method = MarketSchedulerService.class.getDeclaredMethod("refreshPositionAndPending");
        method.setAccessible(true);
        method.invoke(service);
    }

    @SuppressWarnings("unchecked")
    private Set<String> pendingSymbols() throws Exception {
        return (Set<String>) field("pendingOrderSymbols").get(service);
    }

    @SuppressWarnings("unchecked")
    private Set<String> positionSymbols() throws Exception {
        return (Set<String>) field("positionSymbols").get(service);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Integer> pendingCycles() throws Exception {
        return (Map<String, Integer>) field("pendingCycles").get(service);
    }

    private Field field(String name) throws Exception {
        Field field = MarketSchedulerService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
