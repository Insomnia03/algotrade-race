package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.algotrade.market.dto.TradeSignal;
import com.algotrade.market.dto.Veto;
import com.zerodhatech.models.HistoricalData;

class MarketSignalEngineTest {

    private final MarketSignalEngine engine = new MarketSignalEngine();

    @Test
    void rejectsInsufficientCandlesAndVolumeBeforeSearchingForSetup() {
        TradeSignal insufficient = engine.decide("INFY", candles(5, 90),
            candles(6, 90), 90, 0, 90, 1, 1, 2, 1, 1, 1, 1, new Veto());
        TradeSignal volumeRejected = engine.decide("INFY", buyEntryCandles(),
            candles(6, 90), 99.95, 0, 90, 1, 1, 1, 1, 1, 1, 1, new Veto());

        assertFalse(insufficient.isShouldTrade());
        assertEquals("INSUFFICIENT_DATA", insufficient.getReason());
        assertEquals("VOLUME_FILTER_FAIL", volumeRejected.getReason());
    }

    @Test
    void acceptsLongSignalWhenPriceIsInsideDemandFvgAndTrendIsAligned() {
        TradeSignal signal = engine.decide("INFY", buyEntryCandles(),
            candles(6, 90), 99.85, 0, 90, 1, 1, 1.6, 1.2, 1.0, 0.1, 1,
            new Veto());

        assertTrue(signal.isShouldTrade());
        assertEquals("BUY", signal.getSide());
        assertEquals("ACCEPTED", signal.getReason());
        assertEquals(1.0, signal.getOrderFlowScore());
        assertEquals(99.7, signal.getFvgLow(), 1e-9);
        assertEquals(100.0, signal.getFvgHigh(), 1e-9);
    }

    @Test
    void acceptsShortSignalWhenPriceIsInsideSupplyFvgAndTrendIsAligned() {
        List<HistoricalData> entryCandles = candles(6, 110);
        entryCandles.set(3, candle(99, 100, 98, 99));
        entryCandles.set(4, candle(100, 101, 99, 100));
        entryCandles.set(5, candle(101, 102, 100.5, 101));

        TradeSignal signal = engine.decide("INFY", entryCandles,
            candles(6, 110), 100.25, 0, 110, -1, -1, 1.6, 1.2, 1.0, 0.1, 1,
            new Veto());

        assertTrue(signal.isShouldTrade());
        assertEquals("SELL", signal.getSide());
        assertEquals(-1.0, signal.getOrderFlowScore());
        assertEquals(100.0, signal.getFvgLow(), 1e-9);
        assertEquals(100.5, signal.getFvgHigh(), 1e-9);
    }

    @Test
    void rejectsOutsideEntryZoneAndTrendThatConflictsWithVeto() {
        TradeSignal zoneMiss = engine.decide("INFY", buyEntryCandles(),
            candles(6, 90), 100.5, 0, 90, 1, 1, 1.6, 1.2, 1.0, 0.1, 1,
            new Veto());
        Veto veto = new Veto();
        veto.setDoNotBuy(true);
        TradeSignal vetoed = engine.decide("INFY", buyEntryCandles(),
            candles(6, 90), 99.85, 0, 90, 1, 1, 1.6, 1.2, 1.0, 0.1, 1, veto);

        assertEquals("ENTRY_ZONE_MISS", zoneMiss.getReason());
        assertEquals("TREND_ALIGNMENT_FAIL", vetoed.getReason());
    }

    private List<HistoricalData> buyEntryCandles() {
        List<HistoricalData> candles = candles(6, 100);
        candles.set(3, candle(100.5, 101, 100, 100.5));
        candles.set(4, candle(100, 100.5, 99, 100));
        candles.set(5, candle(99.6, 99.7, 99.4, 99.6));
        return candles;
    }

    private List<HistoricalData> candles(int count, double price) {
        List<HistoricalData> candles = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            candles.add(candle(price, price + 1, price - 1, price));
        }
        return candles;
    }

    private HistoricalData candle(double open, double high, double low, double close) {
        HistoricalData candle = new HistoricalData();
        candle.open = open;
        candle.high = high;
        candle.low = low;
        candle.close = close;
        candle.volume = 100;
        return candle;
    }
}
