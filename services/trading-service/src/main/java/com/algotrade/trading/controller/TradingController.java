package com.algotrade.trading.controller;

import com.algotrade.trading.entity.ExecutionAudit;
import com.algotrade.trading.repository.ExecutionAuditRepository;
import com.algotrade.trading.service.ActiveTradeState;
import com.algotrade.trading.service.ActiveTradeStore;
import com.algotrade.trading.service.KiteTickerService;
import com.algotrade.trading.service.PositionMonitorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/trading")
@RequiredArgsConstructor
public class TradingController {

    private final ActiveTradeStore activeTradeStore;
    private final ExecutionAuditRepository executionAuditRepository;
    private final PositionMonitorService positionMonitorService;
    private final KiteTickerService kiteTickerService;

    @GetMapping("/active")
    public ResponseEntity<List<Map<String, Object>>> activeTrades() {
        List<Map<String, Object>> result = activeTradeStore.all().stream()
                .map(this::toMap)
                .toList();
        return ResponseEntity.ok(result);
    }

    @GetMapping("/ticker/status")
    public ResponseEntity<Map<String, Object>> tickerStatus() {
        Map<String, Object> res = new HashMap<>();
        res.put("activeTrades", activeTradeStore.all().size());
        res.put("symbols", activeTradeStore.allSymbols());
        return ResponseEntity.ok(res);
    }

    @PostMapping("/exit/{symbol}")
    public ResponseEntity<Map<String, String>> manualExit(@PathVariable String symbol) {
        ActiveTradeState state = activeTradeStore.getBySymbol(symbol);
        if (state == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "No active trade for symbol"));
        }

        positionMonitorService.manualExit(symbol);
        return ResponseEntity.ok(Map.of("status", "exit requested"));
    }

    @GetMapping("/audit/recent")
    public ResponseEntity<List<ExecutionAudit>> recentAudit() {
        return ResponseEntity.ok(executionAuditRepository.findTop200ByOrderByIdDesc());
    }

    @GetMapping("/snapshot")
    public ResponseEntity<Map<String, Object>> snapshot() {
        return ResponseEntity.ok(positionMonitorService.snapshot());
    }

private Map<String, Object> toMap(ActiveTradeState s) {
    Map<String, Object> m = new HashMap<>();
    m.put("symbol", s.getTradingSymbol());
    m.put("direction", s.getDirection());
    m.put("entryPrice", s.getEntryPrice());
    m.put("lastLtp", s.getLastLtp());
    m.put("remainingQuantity", s.getRemainingQuantity());
    m.put("trailingStopLoss", s.getTrailingStopLoss());
    m.put("target1Price", s.getTarget1Price());
    m.put("target2Price", s.getTarget2Price());
    m.put("target3Price", s.getTarget3Price());
    m.put("target1Done", s.isTarget1Done());
    m.put("target2Done", s.isTarget2Done());
    m.put("target3Done", s.isTarget3Done());
    m.put("exitSide", s.getExitSide());
    m.put("active", s.isActive());
    return m;
}
}