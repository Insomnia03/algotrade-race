package com.algotrade.trading.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.trailing")
public class TrailingProperties {
    private double defaultTrailDelta = 100.0;
    private double flowTightenThreshold = 0.55;
}