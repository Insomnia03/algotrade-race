package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.algotrade.market.dto.RiskPlan;
import com.algotrade.market.entity.RiskProfile;

class RiskEngineTest {

    private final RiskEngine riskEngine = new RiskEngine();

    @Test
    void buildsBuyPlanUsingAtrAndRoundsValuesToTick() {
        RiskProfile profile = RiskProfile.builder()
            .riskAmount(200.0)
            .atrMultiplier(1.0)
            .target1Multiplier(1.0)
            .target2Multiplier(1.8)
            .target3Multiplier(2.8)
            .build();

        RiskPlan plan = riskEngine.buildPlan("BUY", 100.03, 2.0, 0.05, profile,
            null, null, null);

        assertEquals("BUY", plan.getSide());
        assertEquals(100.05, plan.getEntryPrice(), 1e-9);
        assertEquals(2.0, plan.getStopDistance(), 1e-9);
        assertEquals(2.0, plan.getTarget1Distance(), 1e-9);
        assertEquals(3.6, plan.getTarget2Distance(), 1e-9);
        assertEquals(5.6, plan.getTarget3Distance(), 1e-9);
        assertEquals(100, plan.getTotalQuantity());
        assertEquals(34, plan.getLegQuantity());
    }

    @Test
    void widensBuyStopToIncludeStructureAndFvgAndKeepsMinimumQuantity() {
        RiskProfile profile = RiskProfile.builder()
            .riskAmount(1.0)
            .atrMultiplier(1.0)
            .build();

        RiskPlan plan = riskEngine.buildPlan("BUY", 100.0, 2.0, 0.05, profile,
            99.0, 97.0, null);

        assertEquals(3.0, plan.getStopDistance(), 1e-9);
        assertEquals(3, plan.getTotalQuantity());
        assertEquals(1, plan.getLegQuantity());
    }

    @Test
    void sellPlanUsesUpperFvgBoundAndDefaultProfileValues() {
        RiskProfile profile = RiskProfile.builder().build();

        RiskPlan plan = riskEngine.buildPlan("SELL", 100.0, 2.0, 0.05, profile,
            null, null, 104.0);

        assertEquals(4.0, plan.getStopDistance(), 1e-9);
        assertEquals(200.0 / 4.0, plan.getTotalQuantity());
        assertEquals(4.0, plan.getTarget1Distance(), 1e-9);
        assertEquals(7.2, plan.getTarget2Distance(), 1e-9);
        assertEquals(11.2, plan.getTarget3Distance(), 1e-9);
    }
}
