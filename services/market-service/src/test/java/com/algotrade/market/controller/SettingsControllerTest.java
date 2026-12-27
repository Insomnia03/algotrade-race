package com.algotrade.market.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.market.entity.TradingSettings;
import com.algotrade.market.repository.TradingSettingsRepository;

class SettingsControllerTest {

    private TradingSettingsRepository repository;
    private SettingsController controller;

    @BeforeEach
    void setUp() {
        repository = mock(TradingSettingsRepository.class);
        controller = new SettingsController(repository);
    }

    @Test
    void returnsDemoModeWhenNoSettingsExist() {
        when(repository.findTopByOrderByIdAsc()).thenReturn(Optional.empty());

        assertEquals(TradingSettings.TradingMode.DEMO, controller.getMode().getBody());
    }

    @Test
    void returnsPersistedMode() {
        when(repository.findTopByOrderByIdAsc()).thenReturn(Optional.of(
            TradingSettings.builder().mode(TradingSettings.TradingMode.LIVE).build()));

        assertEquals(TradingSettings.TradingMode.LIVE, controller.getMode().getBody());
    }

    @Test
    void savesSelectedModeToExistingSettings() {
        TradingSettings settings = TradingSettings.builder()
            .id(1L)
            .mode(TradingSettings.TradingMode.DEMO)
            .build();
        when(repository.findTopByOrderByIdAsc()).thenReturn(Optional.of(settings));
        when(repository.save(settings)).thenReturn(settings);

        assertEquals(TradingSettings.TradingMode.LIVE,
            controller.setMode(TradingSettings.TradingMode.LIVE).getBody());

        assertEquals(TradingSettings.TradingMode.LIVE, settings.getMode());
        verify(repository).save(settings);
    }

    @Test
    void createsSettingsWhenChangingModeBeforeInitialConfiguration() {
        when(repository.findTopByOrderByIdAsc()).thenReturn(Optional.empty());
        when(repository.save(org.mockito.ArgumentMatchers.any(TradingSettings.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals(TradingSettings.TradingMode.LIVE,
            controller.setMode(TradingSettings.TradingMode.LIVE).getBody());
        verify(repository).save(org.mockito.ArgumentMatchers.argThat(
            value -> value.getMode() == TradingSettings.TradingMode.LIVE));
    }
}
