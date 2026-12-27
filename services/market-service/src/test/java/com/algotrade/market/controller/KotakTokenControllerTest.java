package com.algotrade.market.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.algotrade.market.dto.KotakTokenRequest;
import com.algotrade.market.dto.KotakTokenStatusResponse;
import com.algotrade.market.entity.KotakToken;
import com.algotrade.market.repository.KotakTokenRepository;

class KotakTokenControllerTest {

    private KotakTokenRepository repository;
    private KotakTokenController controller;

    @BeforeEach
    void setUp() {
        repository = mock(KotakTokenRepository.class);
        controller = new KotakTokenController(repository);
    }

    @Test
    void returnsMaskedActiveTokenStatus() {
        LocalDateTime updatedAt = LocalDateTime.of(2026, 12, 27, 9, 30);
        when(repository.findTopByIsActiveTrueOrderByUpdatedAtDesc()).thenReturn(Optional.of(
            KotakToken.builder()
                .sid("sid-12345678")
                .auth("auth-12345678")
                .authorization("authorization-12345678")
                .neofinKey("neofin-key")
                .isActive(true)
                .updatedAt(updatedAt)
                .build()));

        KotakTokenStatusResponse response = controller.getStatus().getBody();

        assertTrue(response.isActive());
        assertEquals("sid-****5678", response.getSidMasked());
        assertEquals("auth****5678", response.getAuthMasked());
        assertEquals("auth****5678", response.getAuthorizationMasked());
        assertEquals("neofin-key", response.getNeofinKey());
        assertEquals(updatedAt, response.getUpdatedAt());
    }

    @Test
    void returnsInactiveStatusWhenNoTokenExists() {
        when(repository.findTopByIsActiveTrueOrderByUpdatedAtDesc()).thenReturn(Optional.empty());

        KotakTokenStatusResponse response = controller.getStatus().getBody();

        assertFalse(response.isActive());
        assertEquals(null, response.getSidMasked());
        assertEquals(null, response.getAuthMasked());
        assertEquals(null, response.getAuthorizationMasked());
    }

    @Test
    void deactivatesExistingTokenAndSavesNewActiveToken() {
        KotakToken existing = KotakToken.builder().isActive(true).build();
        when(repository.findAll()).thenReturn(List.of(existing));
        when(repository.save(any(KotakToken.class))).thenAnswer(invocation -> invocation.getArgument(0));
        KotakTokenRequest request = new KotakTokenRequest();
        request.setSid("new-sid");
        request.setAuth("new-auth");
        request.setAuthorization("new-authorization");
        request.setNeofinKey("new-key");

        assertEquals("saved", controller.saveToken(request).getBody().get("status"));

        assertFalse(existing.getIsActive());
        ArgumentCaptor<KotakToken> savedToken = ArgumentCaptor.forClass(KotakToken.class);
        verify(repository, org.mockito.Mockito.times(2)).save(savedToken.capture());
        KotakToken created = savedToken.getAllValues().get(1);
        assertEquals("new-sid", created.getSid());
        assertEquals("new-auth", created.getAuth());
        assertEquals("new-authorization", created.getAuthorization());
        assertEquals("new-key", created.getNeofinKey());
        assertTrue(created.getIsActive());
        assertTrue(created.getUpdatedAt() != null);
    }
}
