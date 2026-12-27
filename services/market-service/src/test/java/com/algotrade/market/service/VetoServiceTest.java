package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.algotrade.market.dto.Veto;
import com.zerodhatech.models.HistoricalData;

class VetoServiceTest {

    private final VetoService vetoService = new VetoService();

    @Test
    void insufficientCandlesProduceNoDecision() {
        Veto veto = vetoService.calculateVeto(List.of(candle(10, 9)), 1.0);

        assertTrue(veto.isNoDecision());
    }

    @Test
    void twoRedCandlesBlockBuysAndLargeLastRedCandleBlocksContrarianBuys() {
        Veto veto = vetoService.calculateVeto(List.of(
            candle(12, 11),
            candle(11, 9),
            candle(10, 7)
        ), 1.0);

        assertFalse(veto.isNoDecision());
        assertTrue(veto.isDoNotBuy());
        assertTrue(veto.isDoNotContrarianBuy());
        assertFalse(veto.isDoNotSell());
    }

    @Test
    void twoGreenCandlesBlockSellsAndLargeLastGreenCandleBlocksContrarianSells() {
        Veto veto = vetoService.calculateVeto(List.of(
            candle(9, 10),
            candle(10, 12),
            candle(11, 14)
        ), 1.0);

        assertTrue(veto.isDoNotSell());
        assertTrue(veto.isDoNotContrarianSell());
        assertFalse(veto.isDoNotBuy());
    }

    private HistoricalData candle(double open, double close) {
        HistoricalData candle = new HistoricalData();
        candle.open = open;
        candle.close = close;
        return candle;
    }
}
