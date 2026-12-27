package com.algotrade.market.controller;

import com.algotrade.market.dto.KotakTokenRequest;
import com.algotrade.market.dto.KotakTokenStatusResponse;
import com.algotrade.market.entity.KotakToken;
import com.algotrade.market.repository.KotakTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/market/kotak-token")
@RequiredArgsConstructor
public class KotakTokenController {

    private final KotakTokenRepository kotakTokenRepository;

    @GetMapping
    public ResponseEntity<KotakTokenStatusResponse> getStatus() {
        return kotakTokenRepository.findTopByIsActiveTrueOrderByUpdatedAtDesc()
                .map(t -> ResponseEntity.ok(KotakTokenStatusResponse.builder()
                        .active(Boolean.TRUE.equals(t.getIsActive()))
                        .sidMasked(mask(t.getSid()))
                        .authMasked(mask(t.getAuth()))
                        .authorizationMasked(mask(t.getAuthorization()))
                        .neofinKey(t.getNeofinKey())
                        .updatedAt(t.getUpdatedAt())
                        .build()))
                .orElse(ResponseEntity.ok(KotakTokenStatusResponse.builder()
                        .active(false)
                        .build()));
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> saveToken(@RequestBody KotakTokenRequest request) {
        kotakTokenRepository.findAll().forEach(t -> {
            if (Boolean.TRUE.equals(t.getIsActive())) {
                t.setIsActive(false);
                kotakTokenRepository.save(t);
            }
        });

        kotakTokenRepository.save(KotakToken.builder()
                .sid(request.getSid())
                .auth(request.getAuth())
                .authorization(request.getAuthorization())
                .neofinKey(request.getNeofinKey())
                .isActive(true)
                .updatedAt(LocalDateTime.now())
                .build());

        return ResponseEntity.ok(Map.of("status", "saved"));
    }

    private String mask(String value) {
        if (value == null || value.isBlank()) return "";
        if (value.length() <= 8) return "****";
        return value.substring(0, 4) + "****" + value.substring(value.length() - 4);
    }
}