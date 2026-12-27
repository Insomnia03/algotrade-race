package com.algotrade.market.service;

import com.algotrade.market.entity.AverageTrueRange;
import com.algotrade.market.entity.NseInstrument;
import com.algotrade.market.repository.AverageTrueRangeRepository;
import com.algotrade.market.repository.NseInstrumentRepository;
import com.zerodhatech.kiteconnect.KiteConnect;
import com.zerodhatech.kiteconnect.kitehttp.exceptions.KiteException;
import com.zerodhatech.models.HistoricalData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class AverageTrueRangeService {

    private static final int TRADING_DAYS = 10;
    private static final int ATR_PERIODS = 21;
    private static final String INTERVAL = "15minute";

    private final KiteClientProvider kiteClientProvider;
    private final NseInstrumentRepository instrumentRepository;
    private final AverageTrueRangeRepository atrRepository;

    @Transactional
    public int calculateAndStoreAll() throws KiteException {
        List<NseInstrument> instruments = instrumentRepository.findAll();
        if (instruments.isEmpty()) {
            log.warn("No instruments in DB; run instrument sync first.");
            return 0;
        }

        KiteConnect kite = kiteClientProvider.getClient();
        Date from = Date.from(LocalDate.now().minusDays(TRADING_DAYS)
                .atStartOfDay(ZoneId.systemDefault()).toInstant());
        Date to = new Date();

        List<AverageTrueRange> rows = new ArrayList<>();

        for (NseInstrument inst : instruments) {
            try {
                HistoricalData data = kite.getHistoricalData(
                        from, to,
                        String.valueOf(inst.getInstrumentToken()),
                        INTERVAL, false, false);

                if (data == null || data.dataArrayList == null || data.dataArrayList.size() <= ATR_PERIODS) {
                    continue;
                }

                double atr = computeAtr(data.dataArrayList, ATR_PERIODS);
                rows.add(AverageTrueRange.builder()
                        .instrumentToken(String.valueOf(inst.getInstrumentToken()))
                        .trueRange(atr)
                        .build());
            } catch (Exception e) {
                log.warn("ATR failed for {}: {}", inst.getTradingSymbol(), e.getMessage());
            }
        }

        atrRepository.deleteAllInBatch();
        atrRepository.saveAll(rows);
        log.info("Stored ATR for {} instruments", rows.size());
        return rows.size();
    }

    private double computeAtr(List<HistoricalData> candles, int periods) {
        double sum = 0.0;
        int start = candles.size() - periods;
        for (int i = start; i < candles.size(); i++) {
            HistoricalData cur = candles.get(i);
            HistoricalData prev = candles.get(i - 1);

            double tr = Math.max(cur.high - cur.low,
                    Math.max(Math.abs(cur.high - prev.close),
                            Math.abs(cur.low - prev.close)));
            sum += tr;
        }
        return BigDecimal.valueOf(sum / periods)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}