package com.algotrade.market.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class FvgZone {
    private String side;
    private double low;
    private double high;
}