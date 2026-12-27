package com.algotrade.market.controller;

import com.algotrade.market.config.SchedulerProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/market/scheduler")
@RequiredArgsConstructor
public class SchedulerController {

    private final SchedulerProperties schedulerProperties;

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        return ResponseEntity.ok(Map.of(
                "enabled", schedulerProperties.isEnabled(),
                "startTime", schedulerProperties.getStartTime(),
                "endTime", schedulerProperties.getEndTime(),
                "boundaryMinutes", schedulerProperties.getBoundaryMinutes()
        ));
    }

    @PostMapping("/enable")
    public ResponseEntity<Map<String, Object>> enable() {
        schedulerProperties.setEnabled(true);
        return ResponseEntity.ok(Map.of("enabled", true));
    }

    @PostMapping("/disable")
    public ResponseEntity<Map<String, Object>> disable() {
        schedulerProperties.setEnabled(false);
        return ResponseEntity.ok(Map.of("enabled", false));
    }
}