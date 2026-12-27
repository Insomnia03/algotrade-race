package com.algotrade.market.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TradeSignal {

    private boolean shouldTrade;
    private String side;
    private String reason;

    private double orderFlowScore;
    private double sessionAvwap;
    private double impulseAvwap;

    private Double fvgLow;
    private Double fvgHigh;
}