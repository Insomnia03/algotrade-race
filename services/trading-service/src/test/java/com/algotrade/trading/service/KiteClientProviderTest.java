package com.algotrade.trading.service;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.trading.entity.ZerodhaToken;
import com.algotrade.trading.repository.ZerodhaTokenRepository;

class KiteClientProviderTest {

    private ZerodhaTokenRepository repository;
    private KiteClientProvider provider;

    @BeforeEach
    void setUp() {
        repository = mock(ZerodhaTokenRepository.class);
        provider = new KiteClientProvider(repository);
    }

    @Test
    void buildsClientFromActiveToken() {
        when(repository.findTopByIsActiveTrueOrderByLoginTimeDesc()).thenReturn(Optional.of(
            ZerodhaToken.builder().apiKey("api-key").accessToken("access-token").build()));

        assertNotNull(provider.getClient());
        assertTrue(provider.hasActiveToken());
    }

    @Test
    void reportsMissingActiveToken() {
        when(repository.findTopByIsActiveTrueOrderByLoginTimeDesc()).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, provider::getClient);
        assertTrue(!provider.hasActiveToken());
    }
}
