package com.algotrade.market.service;

import com.algotrade.market.entity.NseInstrument;
import com.algotrade.market.repository.NseInstrumentRepository;
import com.zerodhatech.kiteconnect.kitehttp.exceptions.KiteException;
import com.zerodhatech.models.Instrument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.json.JSONException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InstrumentSyncService {

    private final KiteClientProvider kiteClientProvider;
    private final StockUniverseService stockUniverseService;
    private final NseInstrumentRepository instrumentRepository;

    @Transactional
    public int syncInstruments() throws Throwable, JSONException, KiteException {
        Set<String> universe = stockUniverseService.getUniverseSymbols()
                .stream()
                .map(String::trim)
                .map(String::toUpperCase)
                .collect(Collectors.toSet());

        List<Instrument> kiteInstruments = kiteClientProvider.getClient().getInstruments();

        List<NseInstrument> filtered = kiteInstruments.stream()
                .filter(i -> "NSE".equals(i.exchange))
                .filter(i -> "EQ".equals(i.instrument_type))
                .filter(i -> universe.contains(i.tradingsymbol.toUpperCase()))
                .map(i -> NseInstrument.builder()
                        .instrumentToken(i.instrument_token)
                        .exchangeToken(i.exchange_token)
                        .tradingSymbol(i.tradingsymbol)
                        .name(i.name)
                        .lastPrice(i.last_price)
                        .expiry(i.expiry == null ? null : new java.sql.Date(i.expiry.getTime()).toLocalDate())
                        .strike(i.strike)
                        .tickSize(i.tick_size)
                        .lotSize(i.lot_size)
                        .instrumentType(i.instrument_type)
                        .segment(i.segment)
                        .exchange(i.exchange)
                        .build())
                .collect(Collectors.toList());

        instrumentRepository.deleteAllInBatch();
        instrumentRepository.saveAll(filtered);

        log.info("Synced {} NSE EQ instruments filtered by universe", filtered.size());
        return filtered.size();
    }
}