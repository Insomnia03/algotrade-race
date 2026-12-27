package com.algotrade.market.controller;

import com.algotrade.market.entity.TradingSettings;
import com.algotrade.market.repository.TradingSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/market/settings")
@RequiredArgsConstructor
public class SettingsController {

    private final TradingSettingsRepository repository;

    @GetMapping("/mode")
    public ResponseEntity<TradingSettings.TradingMode> getMode() {
        return repository.findTopByOrderByIdAsc()
                .map(TradingSettings::getMode)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.ok(TradingSettings.TradingMode.DEMO));
    }

    @PutMapping("/mode")
    public ResponseEntity<TradingSettings.TradingMode> setMode(@RequestParam TradingSettings.TradingMode mode) {
        TradingSettings settings = repository.findTopByOrderByIdAsc()
                .orElse(TradingSettings.builder().build());
        settings.setMode(mode);
        repository.save(settings);
        return ResponseEntity.ok(mode);
    }
}