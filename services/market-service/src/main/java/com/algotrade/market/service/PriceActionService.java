package com.algotrade.market.service;

import com.algotrade.market.dto.PriceAction;
import com.zerodhatech.models.HistoricalData;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PriceActionService {

    public PriceAction buildPriceAction(String instrumentToken, String timeInterval, List<HistoricalData> candles) {
        if (candles == null || candles.size() < 3) {
            return null;
        }

        HistoricalData current = candles.get(candles.size() - 1);
        HistoricalData previous = candles.get(candles.size() - 2);

        boolean top25 = isCloseInTop25(current);
        boolean bottom25 = isCloseInBottom25(current);
        boolean bullishPinBar = isBullishPinBar(current);
        boolean bearishPinBar = isBearishPinBar(current);
        boolean insideBar = isInsideBar(current, previous);
        boolean bullishEngulf = isBullishEngulfing(current, previous);
        boolean bearishEngulf = isBearishEngulfing(current, previous);

        PriceAction pa = PriceAction.builder()
                .instrumentToken(instrumentToken)
                .timeInterval(timeInterval)
                .top25(top25)
                .bottom25(bottom25)
                .bullishPinBar(bullishPinBar)
                .bearishPinBar(bearishPinBar)
                .isInsideBar(insideBar)
                .isBullishEngulf(bullishEngulf)
                .isBearishEngulf(bearishEngulf)
                .prevCandleHigh(previous.high)
                .prevCandleLow(previous.low)
                .stoplossBuy(current.low)
                .stoplossSell(current.high)
                .build();

        return pa;
    }

    private boolean isCloseInTop25(HistoricalData candle) {
        double range = candle.high - candle.low;
        return range > 0 && (candle.close - candle.low) / range >= 0.75;
    }

    private boolean isCloseInBottom25(HistoricalData candle) {
        double range = candle.high - candle.low;
        return range > 0 && (candle.high - candle.close) / range >= 0.75;
    }

    private boolean isBullishPinBar(HistoricalData candle) {
        double body = Math.abs(candle.open - candle.close);
        double lowerWick = Math.min(candle.open, candle.close) - candle.low;
        return lowerWick >= 2 * body && (candle.close - candle.low) >= (candle.high - candle.close);
    }

    private boolean isBearishPinBar(HistoricalData candle) {
        double body = Math.abs(candle.open - candle.close);
        double upperWick = candle.high - Math.max(candle.open, candle.close);
        return upperWick >= 2 * body && (candle.high - candle.close) >= (candle.close - candle.low);
    }

    private boolean isInsideBar(HistoricalData current, HistoricalData previous) {
        return current.high < previous.high && current.low > previous.low;
    }

    private boolean isBullishEngulfing(HistoricalData current, HistoricalData previous) {
        return current.close > current.open
                && previous.close < previous.open
                && current.open < previous.close
                && current.close > previous.open
                && current.high > previous.high
                && current.low < previous.low;
    }

    private boolean isBearishEngulfing(HistoricalData current, HistoricalData previous) {
        return current.close < current.open
                && previous.close > previous.open
                && current.open > previous.close
                && current.close < previous.open
                && current.high > previous.high
                && current.low < previous.low;
    }
}