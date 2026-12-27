package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ActiveTradeStoreTest {

    @Test
    void addsGetsChecksAndRemovesActiveTradesBySymbol() {
        ActiveTradeStore store = new ActiveTradeStore();
        ActiveTradeState state = ActiveTradeState.builder()
            .tradingSymbol("INFY")
            .direction("BUY")
            .active(true)
            .build();

        store.add(state);

        assertTrue(store.contains("INFY"));
        assertSame(state, store.get("INFY"));
        assertEquals(1, store.getAll().size());

        store.remove("INFY");

        assertFalse(store.contains("INFY"));
        assertEquals(null, store.get("INFY"));
    }

    @Test
    void addingSameSymbolReplacesPreviousTrade() {
        ActiveTradeStore store = new ActiveTradeStore();
        ActiveTradeState first = ActiveTradeState.builder().tradingSymbol("INFY").build();
        ActiveTradeState replacement = ActiveTradeState.builder()
            .tradingSymbol("INFY")
            .tradeGroupId("group-2")
            .build();

        store.add(first);
        store.add(replacement);

        assertSame(replacement, store.get("INFY"));
        assertEquals(1, store.getAll().size());
    }
}
