package com.algotrade.market.dto;

import lombok.Data;

@Data
public class KotakTokenRequest {
    private String sid;
    private String auth;
    private String authorization;
    private String neofinKey;
}