package com.algotrade.trading.service;

import com.zerodhatech.kiteconnect.KiteConnect;
import com.zerodhatech.kiteconnect.kitehttp.exceptions.KiteException;
import com.zerodhatech.ticker.KiteTicker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@Slf4j
@Service
@RequiredArgsConstructor
public class KiteTickerService {

    private final KiteClientProvider kiteClientProvider;

    private KiteTicker ticker;
    private Consumer<List<com.zerodhatech.models.Tick>> tickHandler;

    public void setTickHandler(Consumer<List<com.zerodhatech.models.Tick>> handler) {
        this.tickHandler = handler;
    }

    public synchronized void connect() throws KiteException {
        if (ticker != null) return;

        KiteConnect kite = kiteClientProvider.getClient();
        ticker = new KiteTicker(kite.getAccessToken(), kite.getApiKey());

        ticker.setOnConnectedListener(() -> log.info("KiteTicker connected"));
        ticker.setOnTickerArrivalListener(ticks -> {
            if (tickHandler != null) {
                tickHandler.accept(ticks);
            }
        });
        ticker.setOnErrorListener(new com.zerodhatech.ticker.OnError() {
            @Override
            public void onError(Exception e) {
                log.error("KiteTicker error: {}", e.getMessage());
            }

            @Override
            public void onError(com.zerodhatech.kiteconnect.kitehttp.exceptions.KiteException e) {
                log.error("KiteTicker kite error: {}", e.getMessage());
            }

            @Override
            public void onError(String error) {
                log.error("KiteTicker error: {}", error);
            }
        });

        ticker.setTryReconnection(true);
        ticker.setMaximumRetryInterval(30);
        ticker.setMaximumRetries(10);
        ticker.connect();
    }

    public synchronized void subscribe(List<Long> instrumentTokens) {
        if (ticker == null || instrumentTokens == null || instrumentTokens.isEmpty()) return;
        ArrayList<Long> tokens = new ArrayList<>(instrumentTokens);
        ticker.subscribe(tokens);
        ticker.setMode(tokens, KiteTicker.modeLTP);
    }

    public synchronized void unsubscribe(List<Long> instrumentTokens) {
        if (ticker == null || instrumentTokens == null || instrumentTokens.isEmpty()) return;
        ArrayList<Long> tokens = new ArrayList<>(instrumentTokens);
        ticker.unsubscribe(tokens);
    }

    public synchronized void disconnect() {
        if (ticker != null) {
            ticker.disconnect();
            ticker = null;
        }
    }
}