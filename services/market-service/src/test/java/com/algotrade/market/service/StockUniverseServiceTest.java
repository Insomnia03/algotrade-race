package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.algotrade.market.config.ZerodhaProperties;

class StockUniverseServiceTest {

    @Test
    void loadsAndTrimsSymbolsFromConfiguredClasspathFile() {
        ZerodhaProperties properties = new ZerodhaProperties();
        properties.setUniverseFile("stocks/FilterSymbol250.csv");

        List<String> symbols = new StockUniverseService(properties).getUniverseSymbols();

        assertFalse(symbols.isEmpty());
        assertTrue(symbols.contains("360ONE"));
        assertTrue(symbols.stream().noneMatch(String::isBlank));
    }

    @Test
    void returnsEmptyUniverseWhenConfiguredResourceDoesNotExist() {
        ZerodhaProperties properties = new ZerodhaProperties();
        properties.setUniverseFile("stocks/missing.csv");

        assertTrue(new StockUniverseService(properties).getUniverseSymbols().isEmpty());
    }
}
