package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.zerodhatech.kiteconnect.KiteConnect;
import com.zerodhatech.models.HistoricalData;

class KiteDataServiceTest {

    private KiteClientProvider clientProvider;
    private KiteDataService service;

    @BeforeEach
    void setUp() {
        clientProvider = mock(KiteClientProvider.class);
        service = new KiteDataService(clientProvider);
    }

    @Test
    void fetchesRequestedIntervalAndReturnsCandleData() throws Throwable {
        KiteConnect kite = mock(KiteConnect.class);
        when(clientProvider.getClient()).thenReturn(kite);
        HistoricalData history = new HistoricalData();
        history.dataArrayList = new ArrayList<>(List.of(new HistoricalData()));
        when(kite.getHistoricalData(any(Date.class), any(Date.class), eq("123"), eq("5minute"),
            eq(false), eq(false))).thenReturn(history);

        List<HistoricalData> candles = service.getFiveMinuteCandles("123", new Date(1), new Date(2));

        assertEquals(1, candles.size());
    }

    @Test
    void fetchesOneMinuteCandlesForHigherIntervalAggregation() throws Throwable {
        KiteConnect kite = mock(KiteConnect.class);
        when(clientProvider.getClient()).thenReturn(kite);
        HistoricalData history = new HistoricalData();
        history.dataArrayList = new ArrayList<>(List.of(new HistoricalData()));
        when(kite.getHistoricalData(any(Date.class), any(Date.class), eq("123"), eq("minute"),
            eq(false), eq(false))).thenReturn(history);

        assertEquals(1, service.getOneMinuteCandles("123", new Date(1), new Date(2)).size());
    }

    @Test
    void returnsEmptyCandlesWhenBrokerReturnsNoHistory() throws Throwable {
        KiteConnect kite = mock(KiteConnect.class);
        when(clientProvider.getClient()).thenReturn(kite);
        when(kite.getHistoricalData(any(Date.class), any(Date.class), eq("123"), eq("2minute"),
            eq(false), eq(false))).thenReturn(null);

        assertEquals(List.of(), service.getTwoMinuteCandles("123", new Date(1), new Date(2)));
    }

    @Test
    void returnsEmptyCandlesWhenBrokerCallFails() throws Throwable {
        KiteConnect kite = mock(KiteConnect.class);
        when(clientProvider.getClient()).thenReturn(kite);
        when(kite.getHistoricalData(any(Date.class), any(Date.class), eq("123"), eq("5minute"),
            eq(false), eq(false))).thenThrow(new RuntimeException("broker unavailable"));

        assertEquals(List.of(), service.getFiveMinuteCandles("123", new Date(1), new Date(2)));
    }

    @Test
    void interruptedThrottleReturnsEmptyDataAndRestoresInterruptFlag() throws Throwable {
        Thread.currentThread().interrupt();
        try {
            assertEquals(List.of(), service.getFiveMinuteCandles("123", new Date(1), new Date(2)));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }
}
