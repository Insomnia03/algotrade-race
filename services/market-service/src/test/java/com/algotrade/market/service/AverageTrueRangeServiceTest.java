package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.market.entity.NseInstrument;
import com.algotrade.market.repository.AverageTrueRangeRepository;
import com.algotrade.market.repository.NseInstrumentRepository;
import com.zerodhatech.kiteconnect.KiteConnect;
import com.zerodhatech.models.HistoricalData;

class AverageTrueRangeServiceTest {

    private KiteClientProvider clientProvider;
    private NseInstrumentRepository instrumentRepository;
    private AverageTrueRangeRepository atrRepository;
    private AverageTrueRangeService service;

    @BeforeEach
    void setUp() {
        clientProvider = mock(KiteClientProvider.class);
        instrumentRepository = mock(NseInstrumentRepository.class);
        atrRepository = mock(AverageTrueRangeRepository.class);
        service = new AverageTrueRangeService(clientProvider, instrumentRepository, atrRepository);
    }

    @Test
    void skipsBrokerAndStorageWhenThereAreNoInstruments() throws Throwable {
        when(instrumentRepository.findAll()).thenReturn(List.of());

        assertEquals(0, service.calculateAndStoreAll());

        verify(clientProvider, never()).getClient();
        verify(atrRepository, never()).deleteAllInBatch();
    }

    @Test
    void calculatesPeriodAtrAndReplacesStoredRows() throws Throwable {
        KiteConnect kite = mock(KiteConnect.class);
        when(clientProvider.getClient()).thenReturn(kite);
        when(instrumentRepository.findAll()).thenReturn(List.of(
            NseInstrument.builder().instrumentToken(123L).tradingSymbol("INFY").build()));

        HistoricalData history = new HistoricalData();
        history.dataArrayList = new ArrayList<>();
        history.dataArrayList.add(candle(100, 101, 99));
        for (int i = 0; i < 21; i++) {
            history.dataArrayList.add(candle(100, 102, 100));
        }
        when(kite.getHistoricalData(any(), any(), eq("123"), eq("15minute"), eq(false), eq(false)))
            .thenReturn(history);

        assertEquals(1, service.calculateAndStoreAll());

        verify(atrRepository).deleteAllInBatch();
        verify(atrRepository).saveAll(org.mockito.ArgumentMatchers.argThat(rows ->
            StreamSupport.stream(rows.spliterator(), false).anyMatch(row ->
                row.getInstrumentToken().equals("123") && row.getTrueRange() == 2.0)));
    }

    @Test
    void replacesOldRowsWithEmptyResultWhenHistoryIsTooShort() throws Throwable {
        KiteConnect kite = mock(KiteConnect.class);
        when(clientProvider.getClient()).thenReturn(kite);
        when(instrumentRepository.findAll()).thenReturn(List.of(
            NseInstrument.builder().instrumentToken(123L).tradingSymbol("INFY").build()));
        HistoricalData history = new HistoricalData();
        history.dataArrayList = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            history.dataArrayList.add(candle(100, 102, 100));
        }
        when(kite.getHistoricalData(any(), any(), eq("123"), eq("15minute"), eq(false), eq(false)))
            .thenReturn(history);

        assertEquals(0, service.calculateAndStoreAll());

        verify(atrRepository).deleteAllInBatch();
        verify(atrRepository).saveAll(anyList());
    }

    private HistoricalData candle(double close, double high, double low) {
        HistoricalData candle = new HistoricalData();
        candle.close = close;
        candle.high = high;
        candle.low = low;
        return candle;
    }
}
