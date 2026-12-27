package com.algotrade.market.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Veto {
    private boolean doNotBuy;
    private boolean doNotSell;
    private boolean doNotContrarianBuy;
    private boolean doNotContrarianSell;
    private boolean noDecision;
}