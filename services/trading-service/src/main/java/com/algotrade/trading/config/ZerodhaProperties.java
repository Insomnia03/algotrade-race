package com.algotrade.trading.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.zerodha")
public class ZerodhaProperties {
    private String apiKey;
    private String apiSecret;
    private String userId;
}