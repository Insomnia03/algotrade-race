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

    @PostMapping("/callback")
    public ResponseEntity<Map<String, String>> callback(@RequestParam String requestToken) throws KiteException {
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
}