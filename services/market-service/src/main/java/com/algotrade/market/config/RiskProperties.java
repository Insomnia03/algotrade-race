package com.algotrade.market.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

@Data
@Component
@ConfigurationProperties(prefix = "app.risk")
public class RiskProperties {
    private double defaultRiskAmount = 200.0;
    private double defaultTrailStopLoss = 100.0;
    private double defaultTargetAmount = 300.0;
    
    
}
