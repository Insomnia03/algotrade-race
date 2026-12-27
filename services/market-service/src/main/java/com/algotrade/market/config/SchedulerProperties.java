package com.algotrade.market.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

@Data
@Component
@ConfigurationProperties(prefix = "app.scheduler")
public class SchedulerProperties {
    private boolean enabled = true;
    private String startTime = "09:35";
    private String endTime = "15:00";
    private int boundaryMinutes = 5;
    private int maxLagSeconds = 30;
    
}
