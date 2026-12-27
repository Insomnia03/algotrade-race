package com.algotrade.trading.service;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class OrderFlowEngine {

    private static final class TickSample {
        final long tsMillis;
        final double price;

        TickSample(long tsMillis, double price) {
            this.tsMillis = tsMillis;
            this.price = price;
        }
    }

    private final long lookbackMillis = 15_000L;
    private final int minTicks = 8;

    private final Map<String, Deque<TickSample>> ticksBySymbol = new ConcurrentHashMap<>();

    public void onTick(String symbol, double ltp, long tsMillis) {
        Deque<TickSample> dq = ticksBySymbol.computeIfAbsent(symbol, k -> new ArrayDeque<>());
        synchronized (dq) {
            dq.addLast(new TickSample(tsMillis, ltp));
            while (!dq.isEmpty() && tsMillis - dq.peekFirst().tsMillis > lookbackMillis) {
                dq.pollFirst();
            }
        }
    }

    public double score(String symbol) {
        Deque<TickSample> dq = ticksBySymbol.get(symbol);
        if (dq == null) return 0.0;

        synchronized (dq) {
            if (dq.size() < minTicks) return 0.0;

            int up = 0;
            int down = 0;
            TickSample first = null;
            TickSample prev = null;
            TickSample last = null;

            for (TickSample s : dq) {
                if (first == null) first = s;
                if (prev != null) {
                    if (s.price > prev.price) up++;
                    else if (s.price < prev.price) down++;
                }
                prev = s;
                last = s;
            }

            if (first == null || last == null || first.price <= 0) return 0.0;

            int moves = Math.max(1, up + down);
            double imbalance = (double) (up - down) / moves;
            double momentum = (last.price - first.price) / first.price;
            double scaledMomentum = clamp(momentum * 80.0, -1.0, 1.0);

            return clamp(0.6 * imbalance + 0.4 * scaledMomentum, -1.0, 1.0);
        }
    }

    public void clear(String symbol) {
        ticksBySymbol.remove(symbol);
    }

    private double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}