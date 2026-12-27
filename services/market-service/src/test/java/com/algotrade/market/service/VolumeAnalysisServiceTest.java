package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.market.entity.NseInstrument;
import com.algotrade.market.repository.NseInstrumentRepository;
import com.algotrade.market.repository.VolumeAnalysisRepository;
import com.zerodhatech.kiteconnect.KiteConnect;
import com.zerodhatech.models.HistoricalData;

class VolumeAnalysisServiceTest {

    private KiteClientProvider clientProvider;
    private NseInstrumentRepository instrumentRepository;
    private VolumeAnalysisRepository volumeRepository;
    private VolumeAnalysisService service;

    @BeforeEach
    void setUp() {
        clientProvider = mock(KiteClientProvider.class);
        instrumentRepository = mock(NseInstrumentRepository.class);
        volumeRepository = mock(VolumeAnalysisRepository.class);
        service = new VolumeAnalysisService(clientProvider, instrumentRepository, volumeRepository);
    }

    @Test
    void skipsClientAndPersistenceWhenThereAreNoInstruments() throws Throwable {
        when(instrumentRepository.findAll()).thenReturn(List.of());

        assertEquals(0, service.calculateAndStoreAll());

        verify(clientProvider, never()).getClient();
        verify(volumeRepository, never()).deleteAllInBatch();
    }

    @Test
    void groupsVolumesByTimeSlotAndStoresPriorSlotAverages() throws Throwable {
        KiteConnect kite = mock(KiteConnect.class);
        when(clientProvider.getClient()).thenReturn(kite);
        when(instrumentRepository.findAll()).thenReturn(List.of(
            NseInstrument.builder().instrumentToken(123L).tradingSymbol("INFY").build()));
        HistoricalData history = new HistoricalData();
        history.dataArrayList = new ArrayList<>(List.of(
            candle("2026-12-26T09:15:00", 100),
            candle("2026-12-26T09:15:00", 300),
            candle("2026-12-26T09:20:00", 400),
            candle("2026-12-26T09:25:00", 800)
        ));
        when(kite.getHistoricalData(any(), any(), eq("123"), eq("5minute"), eq(false), eq(false)))
            .thenReturn(history);

        assertEquals(3, service.calculateAndStoreAll());

        verify(volumeRepository).deleteAllInBatch();
        verify(volumeRepository).saveAll(org.mockito.ArgumentMatchers.argThat(rows -> {
            List<com.algotrade.market.entity.VolumeAnalysis> stored = StreamSupport
                .stream(rows.spliterator(), false)
                .collect(Collectors.toList());
            return stored.size() == 3
                && stored.get(0).getTimeInterval().equals("09:15")
                && stored.get(0).getCurrentVolumeAvg() == 200.0
                && stored.get(0).getPrevVolumeAvg() == 0.0
                && stored.get(1).getCurrentVolumeAvg() == 400.0
                && stored.get(1).getPrevVolumeAvg() == 200.0
                && stored.get(2).getPrevPrevVolumeAvg() == 200.0;
        }));
    }

    private HistoricalData candle(String timeStamp, long volume) {
        HistoricalData candle = new HistoricalData();
        candle.timeStamp = timeStamp;
        candle.volume = volume;
        return candle;
    }
}
