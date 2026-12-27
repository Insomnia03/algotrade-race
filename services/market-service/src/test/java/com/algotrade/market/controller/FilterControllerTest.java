package com.algotrade.market.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.algotrade.market.entity.FilterConfig;
import com.algotrade.market.repository.FilterConfigRepository;

class FilterControllerTest {

    private FilterConfigRepository repository;
    private FilterController controller;

    @BeforeEach
    void setUp() {
        repository = mock(FilterConfigRepository.class);
        controller = new FilterController(repository);
    }

    @Test
    void listsRepositoryFilters() {
        List<FilterConfig> filters = List.of(
            FilterConfig.builder().filterName("VOLUME_GATE").enabled(true).build());
        when(repository.findAll()).thenReturn(filters);

        assertSame(filters, controller.list().getBody());
    }

    @Test
    void updatesExistingFilterSettings() {
        FilterConfig existing = FilterConfig.builder()
            .filterName("VOLUME_GATE")
            .enabled(true)
            .build();
        FilterConfig update = FilterConfig.builder()
            .enabled(false)
            .paramsJson("{\"minimum\":2}")
            .build();
        when(repository.findByFilterName("VOLUME_GATE")).thenReturn(Optional.of(existing));
        when(repository.save(existing)).thenReturn(existing);

        FilterConfig result = controller.update("VOLUME_GATE", update).getBody();

        assertSame(existing, result);
        assertEquals(false, result.getEnabled());
        assertEquals("{\"minimum\":2}", result.getParamsJson());
        assertEquals("VOLUME_GATE", result.getFilterName());
        verify(repository).save(existing);
    }

    @Test
    void createsFilterConfigurationWhenItDoesNotExist() {
        FilterConfig update = FilterConfig.builder()
            .enabled(false)
            .paramsJson("{}")
            .build();
        when(repository.findByFilterName("CUSTOM")).thenReturn(Optional.empty());
        when(repository.save(org.mockito.ArgumentMatchers.any(FilterConfig.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        FilterConfig result = controller.update("CUSTOM", update).getBody();

        assertEquals("CUSTOM", result.getFilterName());
        assertEquals(false, result.getEnabled());
        verify(repository).save(result);
    }
}
