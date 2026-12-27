package com.algotrade.market.service;

import org.springframework.stereotype.Component;

import com.algotrade.market.entity.ZerodhaToken;
import com.algotrade.market.repository.ZerodhaTokenRepository;
import com.zerodhatech.kiteconnect.KiteConnect;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class KiteClientProvider {
    
    private final ZerodhaTokenRepository zerodhaTokenRepository;

    public KiteConnect getClient() {
        ZerodhaToken zerodhaToken = zerodhaTokenRepository.findTopByIsActiveTrueOrderByLoginTimeDesc()
                .orElseThrow(() -> new IllegalStateException("No active Zerodha token found"));

                KiteConnect kite = new KiteConnect(zerodhaToken.getApiKey());
                kite.setAccessToken(zerodhaToken.getAccessToken());
                return kite;
    }

    public boolean hasActiveToken() {
        return zerodhaTokenRepository.findTopByIsActiveTrueOrderByLoginTimeDesc().isPresent();
    }
    
}
