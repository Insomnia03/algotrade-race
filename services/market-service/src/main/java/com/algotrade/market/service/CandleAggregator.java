package com.algotrade.market.service;

import com.zerodhatech.models.HistoricalData;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class CandleAggregator {

    private static final DateTimeFormatter OUTPUT_TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private CandleAggregator() {
    }

    static List<HistoricalData> aggregate(List<HistoricalData> minuteCandles, int intervalMinutes) {
        return aggregate(minuteCandles, intervalMinutes, null);
    }

    static List<HistoricalData> aggregate(List<HistoricalData> minuteCandles, int intervalMinutes,
                                          LocalDateTime cutoff) {
        if (intervalMinutes <= 0) {
            throw new IllegalArgumentException("Candle interval must be greater than zero");
        }
        if (minuteCandles == null || minuteCandles.isEmpty()) {
            return List.of();
        }

        List<TimedCandle> sorted = new ArrayList<>(minuteCandles.size());
        for (HistoricalData candle : minuteCandles) {
            sorted.add(new TimedCandle(parseTimestamp(candle.timeStamp), candle));
        }
        sorted.sort(Comparator.comparing(TimedCandle::timestamp));

        Map<LocalDateTime, HistoricalData> aggregated = new LinkedHashMap<>();
        for (TimedCandle timedCandle : sorted) {
            LocalDateTime sessionStart = timedCandle.timestamp().toLocalDate().atTime(9, 15);
            long minutesFromOpen = java.time.Duration.between(
                    sessionStart, timedCandle.timestamp()).toMinutes();
            if (minutesFromOpen < 0) {
                throw new IllegalArgumentException("Candle timestamp is before the trading session");
            }

            long bucketOffset = (minutesFromOpen / intervalMinutes) * intervalMinutes;
            LocalDateTime bucketStart = sessionStart.plusMinutes(bucketOffset);
            if (cutoff != null && bucketStart.isBefore(cutoff)) {
                continue;
            }
            HistoricalData existing = aggregated.get(bucketStart);
            if (existing == null) {
                HistoricalData bucket = new HistoricalData();
                bucket.timeStamp = bucketStart.format(OUTPUT_TIMESTAMP);
                bucket.open = timedCandle.candle().open;
                bucket.high = timedCandle.candle().high;
                bucket.low = timedCandle.candle().low;
                bucket.close = timedCandle.candle().close;
                bucket.volume = timedCandle.candle().volume;
                aggregated.put(bucketStart, bucket);
            } else {
                existing.high = Math.max(existing.high, timedCandle.candle().high);
                existing.low = Math.min(existing.low, timedCandle.candle().low);
                existing.close = timedCandle.candle().close;
                existing.volume += timedCandle.candle().volume;
            }
        }
        return new ArrayList<>(aggregated.values());
    }

    private static LocalDateTime parseTimestamp(String timestamp) {
        if (timestamp == null || timestamp.length() < 19) {
            throw new IllegalArgumentException("Invalid one-minute candle timestamp: " + timestamp);
        }
        return LocalDateTime.parse(timestamp.substring(0, 19).replace(' ', 'T'));
    }

    private record TimedCandle(LocalDateTime timestamp, HistoricalData candle) {
    }
}
