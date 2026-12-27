package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.algotrade.market.dto.PriceAction;
import com.zerodhatech.models.HistoricalData;

class PriceActionServiceTest {

    private final PriceActionService priceActionService = new PriceActionService();

    @Test
    void returnsNullWhenThereAreTooFewCandles() {
        assertNull(priceActionService.buildPriceAction("token", "5minute",
            List.of(candle(1, 2, 0, 1))));
    }

    @Test
    void identifiesTopCloseBullishPinAndInsideBar() {
        HistoricalData previous = candle(5, 10, 4, 8);
        HistoricalData current = candle(6.5, 7.0, 5.0, 6.8);

        PriceAction result = priceActionService.buildPriceAction(
            "123", "5minute", List.of(candle(1, 2, 0, 1), previous, current));

        assertNotNull(result);
        assertEquals("123", result.getInstrumentToken());
        assertEquals("5minute", result.getTimeInterval());
        assertTrue(result.getTop25());
        assertTrue(result.getBullishPinBar());
        assertTrue(result.getIsInsideBar());
        assertEquals(10.0, result.getPrevCandleHigh());
        assertEquals(4.0, result.getPrevCandleLow());
        assertEquals(5.0, result.getStoplossBuy());
        assertEquals(7.0, result.getStoplossSell());
    }

    @Test
    void identifiesBullishEngulfingPattern() {
        HistoricalData previous = candle(10.0, 10.0, 7.0, 8.0);
        HistoricalData current = candle(7.5, 11.0, 6.5, 10.5);

        PriceAction result = priceActionService.buildPriceAction(
            "123", "2minute", List.of(candle(1, 2, 0, 1), previous, current));

        assertTrue(result.getIsBullishEngulf());
        assertFalse(result.getIsBearishEngulf());
    }

    private HistoricalData candle(double open, double high, double low, double close) {
        HistoricalData candle = new HistoricalData();
        candle.open = open;
        candle.high = high;
        candle.low = low;
        candle.close = close;
        return candle;
    }
}
