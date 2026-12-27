package com.algotrade.market.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.algotrade.market.config.SchedulerProperties;

class SchedulerControllerTest {

    @Test
    void reportsConfiguredSchedulerWindow() {
        SchedulerProperties properties = new SchedulerProperties();
        properties.setEnabled(false);
        properties.setStartTime("09:30");
        properties.setEndTime("15:10");
        properties.setBoundaryMinutes(10);
        SchedulerController controller = new SchedulerController(properties);

        var status = controller.status().getBody();

        assertEquals(false, status.get("enabled"));
        assertEquals("09:30", status.get("startTime"));
        assertEquals("15:10", status.get("endTime"));
        assertEquals(10, status.get("boundaryMinutes"));
    }

    @Test
    void enableAndDisableUpdateConfigurationImmediately() {
        SchedulerProperties properties = new SchedulerProperties();
        SchedulerController controller = new SchedulerController(properties);

        assertTrue((Boolean) controller.enable().getBody().get("enabled"));
        assertTrue(properties.isEnabled());
        assertFalse((Boolean) controller.disable().getBody().get("enabled"));
        assertFalse(properties.isEnabled());
    }
}
