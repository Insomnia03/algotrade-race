package com.algotrade.market.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

@Data
@Component
@ConfigurationProperties(prefix = "app.kotak")
public class KotakProperties {
    private boolean mock = true;
    private String placeOrderLink;
    private String positionsLink;
    private String quoteLink;
    private String accept;
    private String sid;
    private String auth;
    private String neofinKey;
    private String contentType;
    private String authorization;

    

    

    
}
