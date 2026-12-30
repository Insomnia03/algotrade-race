package com.algotrade.market.service;

import com.algotrade.market.config.ZerodhaProperties;
import com.algotrade.market.entity.ZerodhaToken;
import com.algotrade.market.repository.ZerodhaTokenRepository;
import com.zerodhatech.kiteconnect.KiteConnect;
import com.zerodhatech.kiteconnect.kitehttp.exceptions.KiteException;
import com.zerodhatech.models.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class ZerodhaAuthService {

    private final ZerodhaProperties props;
    private final ZerodhaTokenRepository tokenRepository;
    private final InstrumentSyncService instrumentSyncService;

    public String getLoginUrl() {
    log.info("Zerodha apiKey={}, userId={}", props.getApiKey(), props.getUserId());

    KiteConnect kite = new KiteConnect(props.getApiKey());
    kite.setUserId(props.getUserId());
    String url = kite.getLoginURL();
    log.info("Zerodha loginUrl={}", url);
    return url;
    }

    @Transactional
    public void handleCallback(String requestToken) throws KiteException, IOException {
        KiteConnect kite = new KiteConnect(props.getApiKey());
        User user = kite.generateSession(requestToken, props.getApiSecret());

        tokenRepository.findAll().forEach(t -> {
            if (Boolean.TRUE.equals(t.getIsActive())) {
                t.setIsActive(false);
                tokenRepository.save(t);
            }
        });

        ZerodhaToken token = ZerodhaToken.builder()
                .apiKey(props.getApiKey())
                .apiSecret(props.getApiSecret())
                .accessToken(user.accessToken)
                .publicToken(user.publicToken)
                .isActive(true)
                .loginTime(LocalDateTime.now())
                .build();

        tokenRepository.save(token);
        log.info("Zerodha token saved for user {}", props.getUserId());
    }
}