package com.algotrade.market.service;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActiveTradeState {
    private String tradingSymbol;
    private String tradeGroupId;
    private String direction;
    private double entryPrice;
    private double trailingStopLoss;
    private double maxPrice;
    private double minPrice;
    private double trailDelta;
    private boolean active;
}