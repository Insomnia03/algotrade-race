package com.algotrade.market.service;

import com.algotrade.market.dto.FvgZone;
import com.algotrade.market.dto.TradeSignal;
import com.algotrade.market.dto.Veto;
import com.zerodhatech.models.HistoricalData;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MarketSignalEngine {

    public TradeSignal decide(
            String tradingSymbol,
            List<HistoricalData> entryCandles,
            List<HistoricalData> sessionCandles,
            double lastLtp,
            double rollingVwap,
            double ema20,
            double threeMinSlope,
            double fiveMinSlope,
            double avg,
            double prevAvg,
            double prevPrevAvg,
            double volumeSlope,
            double atr,
            Veto veto
    ) {

        if (entryCandles == null || entryCandles.size() < 6
                || sessionCandles == null || sessionCandles.size() < 6) {
            return reject("INSUFFICIENT_DATA", 0, 0, 0, null);
        }

        boolean volumePass = avg >= 1.6 && prevAvg >= 1.2 && prevPrevAvg >= 1.0 && volumeSlope > 0;
        if (!volumePass) {
            return reject("VOLUME_FILTER_FAIL", 0, 0, 0, null);
        }

        FvgZone fvg = findLatestValidFvg(entryCandles, atr);
        if (fvg == null) {
            return reject("NO_VALID_FVG", 0, 0, 0, null);
        }

        if (!isInsideEntryZone(lastLtp, fvg)) {
            return reject("ENTRY_ZONE_MISS", 0, 0, 0, fvg);
        }

        double sessionAvwap = anchoredVwap(sessionCandles, 0);
        int impulseIndex = findImpulseAnchor(sessionCandles);
        double impulseAvwap = anchoredVwap(sessionCandles, impulseIndex);

        boolean longSide = lastLtp > sessionAvwap
                && lastLtp > impulseAvwap
                && fiveMinSlope > 0
                && threeMinSlope > 0
                && !veto.isDoNotBuy();

        boolean shortSide = lastLtp < sessionAvwap
                && lastLtp < impulseAvwap
                && fiveMinSlope < 0
                && threeMinSlope < 0
                && !veto.isDoNotSell();

        if (!longSide && !shortSide) {
            return reject("TREND_ALIGNMENT_FAIL", 0, sessionAvwap, impulseAvwap, fvg);
        }

        String side = longSide ? "BUY" : "SELL";
        double score = longSide ? 1.0 : -1.0;

        return TradeSignal.builder()
                .shouldTrade(true)
                .side(side)
                .reason("ACCEPTED")
                .orderFlowScore(score)
                .sessionAvwap(sessionAvwap)
                .impulseAvwap(impulseAvwap)
                .fvgLow(fvg != null ? fvg.getLow() : null)
                .fvgHigh(fvg != null ? fvg.getHigh() : null)
                .build();
    }

    private TradeSignal reject(String reason, double score, double sessionAvwap,
                               double impulseAvwap, FvgZone fvg) {
        return TradeSignal.builder()
                .shouldTrade(false)
                .side("")
                .reason(reason)
                .orderFlowScore(score)
                .sessionAvwap(sessionAvwap)
                .impulseAvwap(impulseAvwap)
                .fvgLow(fvg != null ? fvg.getLow() : null)
                .fvgHigh(fvg != null ? fvg.getHigh() : null)
                .build();
    }

    private FvgZone findLatestValidFvg(List<HistoricalData> candles, double atr) {
        for (int i = candles.size() - 1; i >= 2; i--) {
            HistoricalData c0 = candles.get(i - 2);
            HistoricalData c1 = candles.get(i - 1);
            HistoricalData c2 = candles.get(i);

            double gapSize = c0.low - c2.high;
            if (gapSize > 0.2 * atr) {
                return new FvgZone("BUY", c2.high, c0.low);
            }

            double gapDown = c2.low - c0.high;
            if (gapDown > 0.2 * atr) {
                return new FvgZone("SELL", c0.high, c2.low);
            }
        }
        return null;
    }

    private boolean isInsideEntryZone(double ltp, FvgZone fvg) {
        return ltp >= fvg.getLow() && ltp <= fvg.getHigh();
    }

    private double anchoredVwap(List<HistoricalData> candles, int startIndex) {
        double sumTPV = 0.0;
        double sumVol = 0.0;

        for (int i = startIndex; i < candles.size(); i++) {
            HistoricalData c = candles.get(i);
            double tp = (c.high + c.low + c.close) / 3.0;
            sumTPV += tp * c.volume;
            sumVol += c.volume;
        }
        return sumVol > 0 ? sumTPV / sumVol : 0.0;
    }

    private int findImpulseAnchor(List<HistoricalData> sessionCandles) {
        int bestIdx = Math.max(0, sessionCandles.size() - 6);
        double bestMove = 0.0;

        for (int i = 1; i < sessionCandles.size(); i++) {
            double move = Math.abs(sessionCandles.get(i).close - sessionCandles.get(i - 1).close);
            if (move > bestMove) {
                bestMove = move;
                bestIdx = i;
            }
        }
        return bestIdx;
    }
}