package com.algotrade.market.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PriceAction {

    private String instrumentToken;
    private String timeInterval;

    private Boolean top25;
    private Boolean bottom25;
    private Boolean bullishPinBar;
    private Boolean bearishPinBar;
    private Boolean isInsideBar;
    private Boolean isBullishEngulf;
    private Boolean isBearishEngulf;

    private Double prevCandleHigh;
    private Double prevCandleLow;

    private Double stoplossBuy;
    private Double stoplossSell;
}