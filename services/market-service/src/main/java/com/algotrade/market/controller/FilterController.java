package com.algotrade.market.controller;

import com.algotrade.market.entity.FilterConfig;
import com.algotrade.market.repository.FilterConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/market/filters")
@RequiredArgsConstructor
public class FilterController {

    private final FilterConfigRepository repository;

    @GetMapping
    public ResponseEntity<List<FilterConfig>> list() {
        return ResponseEntity.ok(repository.findAll());
    }

    @PutMapping("/{filterName}")
    public ResponseEntity<FilterConfig> update(@PathVariable String filterName,
                                               @RequestBody FilterConfig config) {
        FilterConfig existing = repository.findByFilterName(filterName)
                .orElseGet(() -> FilterConfig.builder().filterName(filterName).build());
        existing.setEnabled(config.getEnabled());
        existing.setParamsJson(config.getParamsJson());
        existing.setUpdatedAt(LocalDateTime.now());
        return ResponseEntity.ok(repository.save(existing));
    }
}