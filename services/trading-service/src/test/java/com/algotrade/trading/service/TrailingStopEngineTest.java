package com.algotrade.trading.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.trading.config.TrailingProperties;

class TrailingStopEngineTest {

    private TrailingStopEngine engine;
    private TrailingProperties properties;

    @BeforeEach
    void setUp() {
        properties = new TrailingProperties();
        properties.setFlowTightenThreshold(0.5);
        engine = new TrailingStopEngine(properties);
    }

    @Test
    void longStopMovesUpWithNewHighAndNeverLoosens() {
        ActiveTradeState state = trade("BUY", 90.0, 100.0, 5.0);

        assertEquals(105.0, engine.updateTrailingStop(state, 110.0, 0.0));
        assertEquals(105.0, engine.updateTrailingStop(state, 106.0, 0.0));
        assertEquals(110.0, state.getMaxPrice());
    }

    @Test
    void adverseFlowTightensLongStopAndTargetExitIsDetected() {
        ActiveTradeState state = trade("BUY", 90.0, 120.0, 10.0);

        assertEquals(105.0, engine.updateTrailingStop(state, 110.0, -0.6));
        assertEquals("TARGET_HIT", engine.checkExitReason(state, 120.0));
        assertNull(engine.checkExitReason(state, 110.0));
    }

    @Test
    void shortStopMovesDownAndRecognizesTrailExit() {
        ActiveTradeState state = trade("SELL", 110.0, 80.0, 5.0);

        assertEquals(95.0, engine.updateTrailingStop(state, 90.0, 0.0));
        assertEquals("TRAIL_HIT", engine.checkExitReason(state, 95.0));
    }

    private ActiveTradeState trade(String direction, double stop, double target, double delta) {
        return ActiveTradeState.builder()
            .direction(direction)
            .trailingStopLoss(stop)
            .initialStopLoss(stop)
            .targetPrice(target)
            .maxPrice(100.0)
            .minPrice(100.0)
            .trailDelta(delta)
            .build();
    }
}
