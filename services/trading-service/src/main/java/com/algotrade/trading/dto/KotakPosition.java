package com.algotrade.trading.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KotakPosition {
    private String symbol;
    private String tradingSymbol;
    private int netQty;
    private double avgPrice;
    private double lotSize;
    private int precision;
    private long instrumentToken;
}