package com.algotrade.market.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskPlan {
    private String side;
    private double entryPrice;
    private double stopDistance;
    private double target1Distance;
    private double target2Distance;
    private double target3Distance;
    private int totalQuantity;
    private int legQuantity;
}