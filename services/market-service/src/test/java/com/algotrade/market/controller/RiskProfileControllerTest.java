package com.algotrade.market.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.algotrade.market.entity.RiskProfile;
import com.algotrade.market.repository.RiskProfileRepository;

class RiskProfileControllerTest {

    private RiskProfileRepository repository;
    private RiskProfileController controller;

    @BeforeEach
    void setUp() {
        repository = mock(RiskProfileRepository.class);
        controller = new RiskProfileController(repository);
    }

    @Test
    void listsOnlyActiveProfiles() {
        List<RiskProfile> profiles = List.of(RiskProfile.builder().name("Default").build());
        when(repository.findByIsActiveTrue()).thenReturn(profiles);

        assertSame(profiles, controller.list().getBody());
    }

    @Test
    void defaultProfileIsNotFoundWhenNoneExists() {
        when(repository.findTopByIsDefaultTrueAndIsActiveTrue()).thenReturn(Optional.empty());

        assertEquals(HttpStatus.NOT_FOUND, controller.defaultProfile().getStatusCode());
    }

    @Test
    void createMarksNewProfileActive() {
        RiskProfile profile = RiskProfile.builder().name("Scalping").isActive(false).build();
        when(repository.save(profile)).thenReturn(profile);

        assertSame(profile, controller.create(profile).getBody());

        assertTrue(profile.getIsActive());
        verify(repository).save(profile);
    }

    @Test
    void updateReturnsNotFoundOrSavesWithRequestedId() {
        RiskProfile update = RiskProfile.builder().name("Updated").build();
        when(repository.findById(7L))
            .thenReturn(Optional.empty())
            .thenReturn(Optional.of(RiskProfile.builder().id(7L).name("Old").build()));
        when(repository.save(update)).thenReturn(update);

        assertEquals(HttpStatus.NOT_FOUND, controller.update(7L, update).getStatusCode());

        assertSame(update, controller.update(7L, update).getBody());
        assertEquals(7L, update.getId());
        verify(repository).save(update);
    }

    @Test
    void deleteSoftDeletesFoundProfileAndAlwaysReturnsNoContent() {
        RiskProfile profile = RiskProfile.builder().id(5L).isActive(true).build();
        when(repository.findById(5L)).thenReturn(Optional.of(profile));
        when(repository.findById(6L)).thenReturn(Optional.empty());

        assertEquals(HttpStatus.NO_CONTENT, controller.delete(5L).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT, controller.delete(6L).getStatusCode());

        assertEquals(false, profile.getIsActive());
        verify(repository).save(profile);
    }
}
