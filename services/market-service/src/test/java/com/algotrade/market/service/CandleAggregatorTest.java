package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

import com.zerodhatech.models.HistoricalData;

class CandleAggregatorTest {

    @Test
    void aggregatesOneMinuteCandlesIntoSessionAlignedTwoAndFiveMinuteBars() {
        List<HistoricalData> minuteCandles = List.of(
                candle("2026-12-29T09:19:59+0530", 103.5, 105, 103, 104.5, 14),
                candle("2026-12-29T09:15:59+0530", 100, 101, 99, 100.5, 10),
                candle("2026-12-29T09:20:59+0530", 104.5, 106, 104, 105.5, 15),
                candle("2026-12-29T09:17:59+0530", 101.5, 103, 101, 102.5, 12),
                candle("2026-12-29T09:16:59+0530", 100.5, 102, 100, 101.5, 11),
                candle("2026-12-29T09:18:59+0530", 102.5, 104, 102, 103.5, 13));

        List<HistoricalData> fiveMinute = CandleAggregator.aggregate(minuteCandles, 5);
        List<HistoricalData> twoMinute = CandleAggregator.aggregate(minuteCandles, 2);

        assertEquals(2, fiveMinute.size());
        assertEquals("2026-12-29T09:15:00", fiveMinute.get(0).timeStamp);
        assertEquals(100, fiveMinute.get(0).open);
        assertEquals(105, fiveMinute.get(0).high);
        assertEquals(99, fiveMinute.get(0).low);
        assertEquals(104.5, fiveMinute.get(0).close);
        assertEquals(60, fiveMinute.get(0).volume);
        assertEquals("2026-12-29T09:20:00", fiveMinute.get(1).timeStamp);
        assertEquals(LocalTime.of(9, 25).minusMinutes(5).toString(),
                fiveMinute.get(1).timeStamp.substring(11, 16));

        assertEquals(3, twoMinute.size());
        assertEquals("2026-12-29T09:15:00", twoMinute.get(0).timeStamp);
        assertEquals(21, twoMinute.get(0).volume);
        assertEquals("2026-12-29T09:17:00", twoMinute.get(1).timeStamp);
        assertEquals(25, twoMinute.get(1).volume);
    }

    @Test
    void dropsPartialBucketThatStartsBeforeTheRequestedWindow() {
        List<HistoricalData> minuteCandles = List.of(
                candle("2026-12-29T09:20:59+0530", 100, 101, 99, 100, 10),
                candle("2026-12-29T09:21:59+0530", 100, 102, 99, 101, 20),
                candle("2026-12-29T09:22:59+0530", 101, 103, 100, 102, 30));

        List<HistoricalData> twoMinute = CandleAggregator.aggregate(
                minuteCandles, 2, java.time.LocalDateTime.of(2026, 12, 29, 9, 20));

        assertEquals(1, twoMinute.size());
        assertEquals("2026-12-29T09:21:00", twoMinute.get(0).timeStamp);
        assertEquals(50, twoMinute.get(0).volume);
    }

    private HistoricalData candle(String time, double open, double high, double low,
                                  double close, long volume) {
        HistoricalData candle = new HistoricalData();
        candle.timeStamp = time;
        candle.open = open;
        candle.high = high;
        candle.low = low;
        candle.close = close;
        candle.volume = volume;
        return candle;
    }
}
