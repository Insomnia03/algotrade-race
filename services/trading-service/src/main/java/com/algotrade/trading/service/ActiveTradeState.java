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

    private String direction;          // BUY or SELL
    private double entryPrice;
    private double targetPrice;
    private Double lastLtp;

    private double trailingStopLoss;
    private double initialStopLoss;

    private double maxPrice;
    private double minPrice;

    private double trailDelta;
    private double tickSize;

    private int liveQuantity;          // latest from Kotak 5s refresh
    private String exitSide;           // SELL for long, BUY for short

    private boolean active;
    private boolean exitInFlight;
    
}