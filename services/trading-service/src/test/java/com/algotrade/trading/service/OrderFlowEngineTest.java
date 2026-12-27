package com.algotrade.trading.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OrderFlowEngineTest {

    private OrderFlowEngine engine;

    @BeforeEach
    void setUp() {
        engine = new OrderFlowEngine();
    }

    @Test
    void requiresEightSamplesAndScoresConsistentUpwardFlowPositively() {
        assertEquals(0.0, engine.score("INFY"));
        addTicks("INFY", 100.0, 1_000L, 8, 1.0);

        assertTrue(engine.score("INFY") > 0.9);
    }

    @Test
    void scoresDownwardFlowNegativelyAndClampsScore() {
        addTicks("INFY", 200.0, 1_000L, 12, -5.0);

        assertEquals(-1.0, engine.score("INFY"));
    }

    @Test
    void discardsSamplesOutsideLookbackAndCanClearSymbolHistory() {
        addTicks("INFY", 100.0, 1_000L, 8, 1.0);
        engine.onTick("INFY", 100.0, 24_000L);

        assertEquals(0.0, engine.score("INFY"));

        engine.clear("INFY");
        assertEquals(0.0, engine.score("INFY"));
    }

    private void addTicks(String symbol, double start, long timestamp, int count, double delta) {
        for (int i = 0; i < count; i++) {
            engine.onTick(symbol, start + i * delta, timestamp + i * 1_000L);
        }
    }
}
