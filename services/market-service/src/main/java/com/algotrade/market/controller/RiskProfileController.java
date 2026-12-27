package com.algotrade.market.controller;

import com.algotrade.market.entity.RiskProfile;
import com.algotrade.market.repository.RiskProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/market/risk-profiles")
@RequiredArgsConstructor
public class RiskProfileController {

    private final RiskProfileRepository repository;

    @GetMapping
    public ResponseEntity<List<RiskProfile>> list() {
        return ResponseEntity.ok(repository.findByIsActiveTrue());
    }

    @GetMapping("/default")
    public ResponseEntity<RiskProfile> defaultProfile() {
        return repository.findTopByIsDefaultTrueAndIsActiveTrue()
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<RiskProfile> create(@RequestBody RiskProfile profile) {
        profile.setIsActive(true);
        return ResponseEntity.ok(repository.save(profile));
    }

    @PutMapping("/{id}")
    public ResponseEntity<RiskProfile> update(@PathVariable Long id, @RequestBody RiskProfile profile) {
        return repository.findById(id)
                .map(existing -> {
                    profile.setId(id);
                    return ResponseEntity.ok(repository.save(profile));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        repository.findById(id).ifPresent(p -> {
            p.setIsActive(false);
            repository.save(p);
        });
        return ResponseEntity.noContent().build();
    }
}