package com.algotrade.market.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

@Data
@Component
@ConfigurationProperties(prefix = "app.zerodha")
public class ZerodhaProperties {
    private String apiKey;
    private String apiSecret;
    private String userId;
    private String universeFile;
    
}
