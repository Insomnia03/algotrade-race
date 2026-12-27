package com.algotrade.market.service;

import com.algotrade.market.dto.RiskPlan;
import com.algotrade.market.entity.RiskProfile;
import org.springframework.stereotype.Service;

@Service
public class RiskEngine {

    public RiskPlan buildPlan(
            String side,
            double entryPrice,
            double atr,
            double tickSize,
            RiskProfile profile,
            Double structureStop,
            Double fvgLow,
            Double fvgHigh
    ) {
        double atrMultiplier = profile.getAtrMultiplier() != null ? profile.getAtrMultiplier() : 1.0;
        double riskAmount = profile.getRiskAmount() != null ? profile.getRiskAmount() : 200.0;

        double stopCandidate;
        if ("BUY".equals(side)) {
            stopCandidate = structureStop != null ? structureStop : (entryPrice - atr * atrMultiplier);
            if (fvgLow != null) {
                stopCandidate = Math.min(stopCandidate, fvgLow);
            }
        } else {
            stopCandidate = structureStop != null ? structureStop : (entryPrice + atr * atrMultiplier);
            if (fvgHigh != null) {
                stopCandidate = Math.max(stopCandidate, fvgHigh);
            }
        }

        double stopDistance = Math.abs(entryPrice - stopCandidate);
        stopDistance = Math.max(atr * 0.9, stopDistance);
        stopDistance = roundToTick(stopDistance, tickSize);

        int totalQty = Math.max(3, (int) Math.floor(riskAmount / Math.max(stopDistance, 0.01)));
        int legQty = Math.max(1, (int) Math.ceil(totalQty / 3.0));

        double t1 = roundToTick(stopDistance * (profile.getTarget1Multiplier() != null ? profile.getTarget1Multiplier() : 1.0), tickSize);
        double t2 = roundToTick(stopDistance * (profile.getTarget2Multiplier() != null ? profile.getTarget2Multiplier() : 1.8), tickSize);
        double t3 = roundToTick(stopDistance * (profile.getTarget3Multiplier() != null ? profile.getTarget3Multiplier() : 2.8), tickSize);

        return RiskPlan.builder()
                .side(side)
                .entryPrice(roundToTick(entryPrice, tickSize))
                .stopDistance(stopDistance)
                .target1Distance(t1)
                .target2Distance(t2)
                .target3Distance(t3)
                .totalQuantity(totalQty)
                .legQuantity(legQty)
                .build();
    }

    private double roundToTick(double value, double tick) {
        double t = tick > 0 ? tick : 0.05;
        return Math.round(value / t) * t;
    }
}