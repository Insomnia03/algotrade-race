package com.algotrade.market.service;

import com.zerodhatech.kiteconnect.KiteConnect;
import com.zerodhatech.kiteconnect.kitehttp.exceptions.KiteException;
import com.zerodhatech.models.HistoricalData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class KiteDataService {

    private final KiteClientProvider kiteClientProvider;

    public List<HistoricalData> getCandles(String instrumentToken, String interval, Date from, Date to) throws KiteException {
        try {
            KiteConnect kite = kiteClientProvider.getClient();
            HistoricalData data = kite.getHistoricalData(from, to, instrumentToken, interval, false, false);
            if (data == null || data.dataArrayList == null) {
                return List.of();
            }
            return data.dataArrayList;
        } catch (Exception e) {
            log.warn("Kite candle fetch failed token={} interval={}: {}", instrumentToken, interval, e.getMessage());
            return List.of();
        }
    }

    public List<HistoricalData> getFiveMinuteCandles(String instrumentToken, Date from, Date to) throws KiteException {
        return getCandles(instrumentToken, "5minute", from, to);
    }

    public List<HistoricalData> getTwoMinuteCandles(String instrumentToken, Date from, Date to) throws KiteException {
        return getCandles(instrumentToken, "2minute", from, to);
    }

    public double getLtp(String instrumentToken) throws KiteException {
        try {
            KiteConnect kite = kiteClientProvider.getClient();
            var ltpMap = kite.getLTP(new String[]{instrumentToken});
            if (ltpMap != null && ltpMap.containsKey(instrumentToken)) {
                return ltpMap.get(instrumentToken).lastPrice;
            }
        } catch (Exception e) {
            log.warn("LTP fetch failed token={}: {}", instrumentToken, e.getMessage());
        }
        return 0.0;
    }
}