package com.algotrade.market.service;

import com.algotrade.market.config.ZerodhaProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class StockUniverseService {

    private final ZerodhaProperties zerodhaProperties;

    public List<String> getUniverseSymbols() {
        List<String> symbols = new ArrayList<>();
        String path = zerodhaProperties.getUniverseFile();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new ClassPathResource(path).getInputStream(), StandardCharsets.UTF_8))) {

            String line;
            while ((line = reader.readLine()) != null) {
                String symbol = line.trim().replace("\uFEFF", "");
                if (!symbol.isEmpty()) {
                    symbols.add(symbol);
                }
            }
            log.info("Loaded {} symbols from {}", symbols.size(), path);
        } catch (Exception e) {
            log.error("Failed to load universe file {}", path, e);
        }
        return symbols;
    }
}