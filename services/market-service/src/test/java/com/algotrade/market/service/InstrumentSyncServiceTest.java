package com.algotrade.market.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.market.entity.NseInstrument;
import com.algotrade.market.repository.NseInstrumentRepository;
import com.zerodhatech.kiteconnect.KiteConnect;
import com.zerodhatech.models.Instrument;

class InstrumentSyncServiceTest {

    private KiteClientProvider clientProvider;
    private StockUniverseService stockUniverseService;
    private NseInstrumentRepository instrumentRepository;
    private InstrumentSyncService service;

    @BeforeEach
    void setUp() {
        clientProvider = mock(KiteClientProvider.class);
        stockUniverseService = mock(StockUniverseService.class);
        instrumentRepository = mock(NseInstrumentRepository.class);
        service = new InstrumentSyncService(clientProvider, stockUniverseService, instrumentRepository);
    }

    @Test
    void storesOnlyUniverseNseEquityInstruments() throws Throwable {
        KiteConnect kite = mock(KiteConnect.class);
        when(clientProvider.getClient()).thenReturn(kite);
        when(stockUniverseService.getUniverseSymbols()).thenReturn(List.of(" infy "));
        when(kite.getInstruments()).thenReturn(List.of(
            instrument("INFY", "NSE", "EQ", 123L),
            instrument("TCS", "NSE", "EQ", 456L),
            instrument("INFY", "BSE", "EQ", 789L),
            instrument("INFY", "NSE", "FUT", 999L)));

        assertEquals(1, service.syncInstruments());

        verify(instrumentRepository).deleteAllInBatch();
        verify(instrumentRepository).saveAll(argThat(rows -> {
            List<NseInstrument> saved = StreamSupport.stream(rows.spliterator(), false)
                .collect(Collectors.toList());
            return saved.size() == 1
                && saved.get(0).getTradingSymbol().equals("INFY")
                && saved.get(0).getInstrumentToken().equals(123L);
        }));
    }

    @Test
    void clearsOldRowsWhenNoInstrumentMatchesUniverse() throws Throwable {
        KiteConnect kite = mock(KiteConnect.class);
        when(clientProvider.getClient()).thenReturn(kite);
        when(stockUniverseService.getUniverseSymbols()).thenReturn(List.of("INFY"));
        when(kite.getInstruments()).thenReturn(new ArrayList<>(List.of(instrument("TCS", "NSE", "EQ", 456L))));

        assertEquals(0, service.syncInstruments());

        verify(instrumentRepository).deleteAllInBatch();
        verify(instrumentRepository).saveAll(argThat(rows -> !rows.iterator().hasNext()));
        verify(instrumentRepository, never()).deleteAll();
    }

    private Instrument instrument(String symbol, String exchange, String type, long token) {
        Instrument instrument = new Instrument();
        instrument.tradingsymbol = symbol;
        instrument.exchange = exchange;
        instrument.instrument_type = type;
        instrument.instrument_token = token;
        instrument.exchange_token = token + 1;
        instrument.name = symbol;
        instrument.last_price = 100.0;
        instrument.tick_size = 0.05;
        instrument.lot_size = 1;
        instrument.segment = exchange + "-" + type;
        return instrument;
    }
}
