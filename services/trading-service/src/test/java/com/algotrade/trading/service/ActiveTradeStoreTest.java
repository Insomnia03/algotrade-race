package com.algotrade.trading.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ActiveTradeStoreTest {

    private ActiveTradeStore store;

    @BeforeEach
    void setUp() {
        store = new ActiveTradeStore();
    }

    @Test
    void indexesTradeBySymbolAndInstrumentToken() {
        ActiveTradeState state = trade("INFY", 123L);

        store.add(state);

        assertSame(state, store.getBySymbol("INFY"));
        assertSame(state, store.getByToken(123L));
        assertEquals("INFY", store.symbolForToken(123L));
        assertTrue(store.contains("INFY"));
        assertFalse(store.isEmpty());
        assertTrue(store.allSymbols().contains("INFY"));
    }

    @Test
    void removingTradeAlsoRemovesItsTokenMapping() {
        store.add(trade("INFY", 123L));

        store.remove("INFY");

        assertNull(store.getBySymbol("INFY"));
        assertNull(store.getByToken(123L));
        assertNull(store.symbolForToken(123L));
        assertTrue(store.isEmpty());
    }

    private ActiveTradeState trade(String symbol, Long token) {
        return ActiveTradeState.builder().tradingSymbol(symbol).instrumentToken(token).build();
    }
}
