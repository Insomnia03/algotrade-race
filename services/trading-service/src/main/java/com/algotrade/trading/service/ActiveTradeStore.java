package com.algotrade.trading.service;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ActiveTradeStore {

    private final ConcurrentHashMap<String, ActiveTradeState> bySymbol = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, String> tokenToSymbol = new ConcurrentHashMap<>();

    public void add(ActiveTradeState state) {
        bySymbol.put(state.getTradingSymbol(), state);
        if (state.getInstrumentToken() != null) {
            tokenToSymbol.put(state.getInstrumentToken(), state.getTradingSymbol());
        }
    }

    public ActiveTradeState getBySymbol(String symbol) {
        return bySymbol.get(symbol);
    }

    public ActiveTradeState getByToken(Long token) {
        String symbol = tokenToSymbol.get(token);
        return symbol != null ? bySymbol.get(symbol) : null;
    }

    public String symbolForToken(Long token) {
        return tokenToSymbol.get(token);
    }

    public void remove(String symbol) {
        ActiveTradeState state = bySymbol.remove(symbol);
        if (state != null && state.getInstrumentToken() != null) {
            tokenToSymbol.remove(state.getInstrumentToken());
        }
    }

    public Collection<ActiveTradeState> all() {
        return bySymbol.values();
    }

    public Collection<String> allSymbols() {
        return bySymbol.keySet();
    }

    public boolean contains(String symbol) {
        return bySymbol.containsKey(symbol);
    }

    public boolean isEmpty() {
        return bySymbol.isEmpty();
    }
}