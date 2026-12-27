package com.algotrade.market.service;

import com.algotrade.market.entity.NseInstrument;
import com.algotrade.market.entity.VolumeAnalysis;
import com.algotrade.market.repository.NseInstrumentRepository;
import com.algotrade.market.repository.VolumeAnalysisRepository;
import com.zerodhatech.kiteconnect.KiteConnect;
import com.zerodhatech.kiteconnect.kitehttp.exceptions.KiteException;
import com.zerodhatech.models.HistoricalData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VolumeAnalysisService {

    private static final int TRADING_DAYS = 20;
    private static final String INTERVAL = "5minute";

    private final KiteClientProvider kiteClientProvider;
    private final NseInstrumentRepository instrumentRepository;
    private final VolumeAnalysisRepository volumeAnalysisRepository;

    @Transactional
    public int calculateAndStoreAll() throws KiteException {
        List<NseInstrument> instruments = instrumentRepository.findAll();
        if (instruments.isEmpty()) {
            log.warn("No instruments in DB; run instrument sync first.");
            return 0;
        }

        KiteConnect kite = kiteClientProvider.getClient();
        Date[] range = getDateRange();

        List<VolumeAnalysis> allRecords = new ArrayList<>();

        for (NseInstrument inst : instruments) {
            try {
                HistoricalData data = kite.getHistoricalData(
                        range[0], range[1],
                        String.valueOf(inst.getInstrumentToken()),
                        INTERVAL, false, false);

                if (data == null || data.dataArrayList == null || data.dataArrayList.isEmpty()) {
                    continue;
                }

                Map<String, Double> avgBySlot = data.dataArrayList.stream()
                        .collect(Collectors.groupingBy(
                                c -> extractTime(c.timeStamp),
                                Collectors.averagingLong(c -> c.volume)));

                List<String> sortedSlots = new ArrayList<>(avgBySlot.keySet());
                Collections.sort(sortedSlots);

                for (int i = 0; i < sortedSlots.size(); i++) {
                    String slot = sortedSlots.get(i);
                    double cur = avgBySlot.get(slot);
                    double prev = i > 0 ? avgBySlot.get(sortedSlots.get(i - 1)) : 0.0;
                    double prevPrev = i > 1 ? avgBySlot.get(sortedSlots.get(i - 2)) : 0.0;

                    allRecords.add(VolumeAnalysis.builder()
                            .stockSymbol(String.valueOf(inst.getInstrumentToken()))
                            .timeInterval(slot)
                            .currentVolumeAvg(cur)
                            .prevVolumeAvg(prev)
                            .prevPrevVolumeAvg(prevPrev)
                            .build());
                }
            } catch (Exception e) {
                log.warn("Volume analysis failed for {}: {}", inst.getTradingSymbol(), e.getMessage());
            }
        }

        volumeAnalysisRepository.deleteAllInBatch();
        volumeAnalysisRepository.saveAll(allRecords);
        log.info("Stored {} volume analysis rows for {} instruments", allRecords.size(), instruments.size());
        return allRecords.size();
    }

    private Date[] getDateRange() {
        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays((long) (TRADING_DAYS * 1.4));
        return new Date[]{
                Date.from(start.atStartOfDay(ZoneId.systemDefault()).toInstant()),
                Date.from(end.atStartOfDay(ZoneId.systemDefault()).toInstant())
        };
    }

    private String extractTime(String timestamp) {
        try {
            return timestamp.substring(11, 16);
        } catch (Exception e) {
            return "00:00";
        }
    }
}