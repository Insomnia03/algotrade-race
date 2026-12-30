package com.algotrade.trading.service;

import com.algotrade.trading.config.TrailingProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TrailingStopEngine {

    private final TrailingProperties trailingProperties;

    public void updateTrailingStop(ActiveTradeState state, double ltp, double flowScore) {
        boolean isLong = "BUY".equals(state.getDirection());

        if (isLong) {
            if (ltp > state.getMaxPrice()) {
                state.setMaxPrice(ltp);
                double candidate = ltp - state.getTrailDelta();
                if (candidate > state.getTrailingStopLoss()) {
                    state.setTrailingStopLoss(candidate);
                }
            }
            if (flowScore < -trailingProperties.getFlowTightenThreshold()) {
                double tightened = ltp - (state.getTrailDelta() * 0.5);
                if (tightened > state.getTrailingStopLoss()) {
                    state.setTrailingStopLoss(tightened);
                }
            }
        } else {
            if (ltp < state.getMinPrice()) {
                state.setMinPrice(ltp);
                double candidate = ltp + state.getTrailDelta();
                if (candidate < state.getTrailingStopLoss()) {
                    state.setTrailingStopLoss(candidate);
                }
            }
            if (flowScore > trailingProperties.getFlowTightenThreshold()) {
                double tightened = ltp + (state.getTrailDelta() * 0.5);
                if (tightened < state.getTrailingStopLoss()) {
                    state.setTrailingStopLoss(tightened);
                }
            }
        }
    }

    /**
     * Returns exit action: null, "TARGET1", "TARGET2", "TARGET3", "TRAIL_HIT", "STOP_HIT"
     */
public String checkExit(ActiveTradeState state, double ltp) {
    boolean isLong = "BUY".equals(state.getDirection());

    boolean trailHit = isLong ? ltp <= state.getTrailingStopLoss() : ltp >= state.getTrailingStopLoss();
    boolean stopHit = isLong ? ltp <= state.getStopLossPrice() : ltp >= state.getStopLossPrice();

    if (trailHit) return "TRAIL_HIT";
    if (stopHit) return "STOP_HIT";

    if (!state.isTarget1Done()) {
        boolean t1Hit = isLong ? ltp >= state.getTarget1Price() : ltp <= state.getTarget1Price();
        if (t1Hit) return "TARGET1";
    }
    if (!state.isTarget2Done()) {
        boolean t2Hit = isLong ? ltp >= state.getTarget2Price() : ltp <= state.getTarget2Price();
        if (t2Hit) return "TARGET2";
    }
    if (!state.isTarget3Done()) {
        boolean t3Hit = isLong ? ltp >= state.getTarget3Price() : ltp <= state.getTarget3Price();
        if (t3Hit) return "TARGET3";
    }

    return null;
}
}