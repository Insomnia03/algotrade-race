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
        ActiveTradeState state = trade("BUY", 90.0, 110.0, 115.0, 120.0, 5.0);

        engine.updateTrailingStop(state, 110.0, 0.0);
        assertEquals(105.0, state.getTrailingStopLoss());
        engine.updateTrailingStop(state, 106.0, 0.0);
        assertEquals(105.0, state.getTrailingStopLoss());
        assertEquals(110.0, state.getMaxPrice());
    }

    @Test
    void adverseFlowTightensLongStopAndTargetsAreDetectedInSequence() {
        ActiveTradeState state = trade("BUY", 80.0, 110.0, 120.0, 130.0, 10.0);

        engine.updateTrailingStop(state, 110.0, -0.6);
        assertEquals(105.0, state.getTrailingStopLoss());
        assertEquals("TARGET1", engine.checkExit(state, 110.0));
        state.setTarget1Done(true);
        assertEquals("TARGET2", engine.checkExit(state, 120.0));
        state.setTarget2Done(true);
        assertEquals("TARGET3", engine.checkExit(state, 130.0));
        state.setTarget3Done(true);
        assertNull(engine.checkExit(state, 110.0));
    }

    @Test
    void shortStopMovesDownAndRecognizesStopAndTrailExits() {
        ActiveTradeState state = trade("SELL", 120.0, 95.0, 90.0, 85.0, 5.0);

        engine.updateTrailingStop(state, 90.0, 0.0);
        assertEquals(95.0, state.getTrailingStopLoss());
        assertEquals("TRAIL_HIT", engine.checkExit(state, 95.0));
        state.setTrailingStopLoss(125.0);
        assertEquals("STOP_HIT", engine.checkExit(state, 120.0));
    }

    private ActiveTradeState trade(String direction, double stop, double target1,
                                   double target2, double target3, double delta) {
        return ActiveTradeState.builder()
            .direction(direction)
            .stopLossPrice(stop)
            .trailingStopLoss(stop)
            .target1Price(target1)
            .target2Price(target2)
            .target3Price(target3)
            .maxPrice(100.0)
            .minPrice(100.0)
            .trailDelta(delta)
            .build();
    }
}
