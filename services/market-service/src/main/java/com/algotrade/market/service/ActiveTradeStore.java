package com.algotrade.market.service;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

@Component
public class ActiveTradeStore {

    private final ConcurrentHashMap<String, ActiveTradeState> activeTrades = new ConcurrentHashMap<>();

    public void add(ActiveTradeState state) {
        activeTrades.put(state.getTradingSymbol(), state);
    }

    public ActiveTradeState get(String symbol) {
        return activeTrades.get(symbol);
    }

    public void remove(String symbol) {
        activeTrades.remove(symbol);
    }

    public boolean contains(String symbol) {
        return activeTrades.containsKey(symbol);
    }

    public ConcurrentHashMap<String, ActiveTradeState> getAll() {
        return activeTrades;
    }
}