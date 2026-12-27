package com.algotrade.trading.service;

import com.algotrade.trading.config.TrailingProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TrailingStopEngine {

    private final TrailingProperties trailingProperties;

    /**
     * Updates trail only in favorable direction.
     * Returns updated SL (same value if no update).
     */
    public double updateTrailingStop(ActiveTradeState state, double ltp, double flowScore) {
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

        return state.getTrailingStopLoss();
    }

    /**
     * Determines if exit is triggered based on target/trailing stop.
     */
    public String checkExitReason(ActiveTradeState state, double ltp) {
        boolean isLong = "BUY".equals(state.getDirection());

        boolean targetHit = isLong ? ltp >= state.getTargetPrice() : ltp <= state.getTargetPrice();
        boolean trailHit = isLong ? ltp <= state.getTrailingStopLoss() : ltp >= state.getTrailingStopLoss();

        if (trailHit) return "TRAIL_HIT";
        if (targetHit) return "TARGET_HIT";
        return null;
    }
}