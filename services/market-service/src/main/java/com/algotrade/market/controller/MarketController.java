package com.algotrade.market.controller;

import com.algotrade.market.entity.SignalDecision;
import com.algotrade.market.repository.SignalDecisionRepository;
import com.algotrade.market.service.InstrumentSyncService;
import com.algotrade.market.service.VolumeAnalysisService;
import com.algotrade.market.service.AverageTrueRangeService;
import com.algotrade.market.service.ZerodhaAuthService;
import com.zerodhatech.kiteconnect.kitehttp.exceptions.KiteException;

import lombok.RequiredArgsConstructor;

import org.json.JSONException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/market")
@RequiredArgsConstructor
public class MarketController {

    private final ZerodhaAuthService zerodhaAuthService;
    private final InstrumentSyncService instrumentSyncService;
    private final VolumeAnalysisService volumeAnalysisService;
    private final AverageTrueRangeService atrService;
    private final SignalDecisionRepository signalDecisionRepository;

    @GetMapping("/login-url")
    public ResponseEntity<Map<String, String>> loginUrl() {
        return ResponseEntity.ok(Map.of("loginUrl", zerodhaAuthService.getLoginUrl()));
    }

    @GetMapping("/callback")
    public ResponseEntity<Map<String, String>> callback(
            @RequestParam("request_token") String requestToken
        ) throws KiteException {
        try {
            zerodhaAuthService.handleCallback(requestToken);
            return ResponseEntity.ok(Map.of("status", "success"));
            } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/instruments/sync")
    public ResponseEntity<Map<String, Object>> syncInstruments() throws JSONException, KiteException, Throwable {
        int count = instrumentSyncService.syncInstruments();
        return ResponseEntity.ok(Map.of("count", count));
    }

    @PostMapping("/volume/refresh")
    public ResponseEntity<Map<String, Object>> refreshVolume() throws KiteException {
        int count = volumeAnalysisService.calculateAndStoreAll();
        return ResponseEntity.ok(Map.of("count", count));
    }

    @PostMapping("/atr/refresh")
    public ResponseEntity<Map<String, Object>> refreshAtr() throws KiteException {
        int count = atrService.calculateAndStoreAll();
        return ResponseEntity.ok(Map.of("count", count));
    }

    @GetMapping("/signals/recent")
    public ResponseEntity<List<SignalDecision>> recentSignals() {
        return ResponseEntity.ok(signalDecisionRepository.findTop200ByOrderByIdDesc());
    }

    @GetMapping("/signals")
public ResponseEntity<Page<SignalDecision>> signals(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size,
        @RequestParam(defaultValue = "id,desc") String sort,
        @RequestParam(required = false) String filter
) {
    String[] sortParts = sort.split(",");
    String sortField = sortParts[0];
    Sort.Direction dir = sortParts.length > 1 && sortParts[1].equalsIgnoreCase("asc")
            ? Sort.Direction.ASC : Sort.Direction.DESC;

    Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sortField));

    if (filter == null || filter.isBlank()) {
        return ResponseEntity.ok(signalDecisionRepository.findAll(pageable));
    }

    return ResponseEntity.ok(signalDecisionRepository
            .findByTradingSymbolContainingIgnoreCaseOrReasonContainingIgnoreCase(filter, filter, pageable));
}
}