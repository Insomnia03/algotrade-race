package com.algotrade.trading.service;

import com.algotrade.trading.entity.ZerodhaToken;
import com.algotrade.trading.repository.ZerodhaTokenRepository;
import com.zerodhatech.kiteconnect.KiteConnect;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KiteClientProvider {

    private final ZerodhaTokenRepository tokenRepository;

    public KiteConnect getClient() {
        ZerodhaToken token = tokenRepository.findTopByIsActiveTrueOrderByLoginTimeDesc()
                .orElseThrow(() -> new IllegalStateException("No active Zerodha token found"));

        KiteConnect kite = new KiteConnect(token.getApiKey());
        kite.setAccessToken(token.getAccessToken());
        return kite;
    }

    public boolean hasActiveToken() {
        return tokenRepository.findTopByIsActiveTrueOrderByLoginTimeDesc().isPresent();
    }
}