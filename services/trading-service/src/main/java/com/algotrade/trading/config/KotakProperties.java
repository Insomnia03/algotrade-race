package com.algotrade.trading.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.kotak")
public class KotakProperties {
    private boolean mock = true;
    private String placeOrderLink;
    private String positionsLink;
    private String accept;
    private String sid;
    private String auth;
    private String neofinKey;
    private String contentType;
    private String authorization;
}