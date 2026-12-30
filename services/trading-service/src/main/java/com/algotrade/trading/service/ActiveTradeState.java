package com.algotrade.trading.service;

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
private Long instrumentToken;
private String direction;
private double entryPrice;
private double stopLossPrice;
private double trailingStopLoss;
private double target1Price;
private double target2Price;
private double target3Price;
private double maxPrice;
private double minPrice;
private double trailDelta;
private int totalQuantity;
private int remainingQuantity;
private boolean target1Done;
private boolean target2Done;
private boolean target3Done;
private Double lastLtp;
private boolean active;
private boolean exitInFlight;
private String exitSide;
}