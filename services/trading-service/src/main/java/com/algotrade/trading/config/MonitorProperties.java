package com.algotrade.trading.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.monitor")
public class MonitorProperties {
    private long reconcileIntervalMs = 5000;
    private long flushIntervalMs = 30000;
}