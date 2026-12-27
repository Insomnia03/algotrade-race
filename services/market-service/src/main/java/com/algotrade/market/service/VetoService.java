package com.algotrade.market.service;

import com.algotrade.market.dto.Veto;
import com.zerodhatech.models.HistoricalData;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class VetoService {

    public Veto calculateVeto(List<HistoricalData> last3Candles, double atr) {
        Veto veto = new Veto();

        if (last3Candles == null || last3Candles.size() < 3) {
            veto.setNoDecision(true);
            return veto;
        }

        int redCandles = 0;
        int greenCandles = 0;
        for (HistoricalData candle : last3Candles) {
            if (candle.close < candle.open) redCandles++;
            if (candle.close > candle.open) greenCandles++;
        }

        if (redCandles >= 2) veto.setDoNotBuy(true);
        if (greenCandles >= 2) veto.setDoNotSell(true);

        HistoricalData last = last3Candles.get(last3Candles.size() - 1);
        if (last.close < last.open && (last.open - last.close) > 1.5 * atr) {
            veto.setDoNotContrarianBuy(true);
        }
        if (last.close > last.open && (last.close - last.open) > 1.5 * atr) {
            veto.setDoNotContrarianSell(true);
        }

        return veto;
    }
}