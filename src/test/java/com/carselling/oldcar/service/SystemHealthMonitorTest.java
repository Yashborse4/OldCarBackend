package com.carselling.oldcar.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.metrics.MetricsEndpoint;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SystemHealthMonitorTest {

    @Test
    void getHealthScore_returnsZeroWhenDown() {
        HealthEndpoint healthEndpoint = mock(HealthEndpoint.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<MetricsEndpoint> metricsProvider = mock(ObjectProvider.class);
        when(healthEndpoint.health()).thenReturn(Health.down().build());

        SystemHealthMonitor monitor = new SystemHealthMonitor(healthEndpoint, metricsProvider);
        assertEquals(0.0, monitor.getHealthScore());
    }

    @Test
    void getHealthScore_returnsOneWhenUpAndMetricsUnavailable() {
        HealthEndpoint healthEndpoint = mock(HealthEndpoint.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<MetricsEndpoint> metricsProvider = mock(ObjectProvider.class);
        when(healthEndpoint.health()).thenReturn(Health.up().build());
        when(metricsProvider.getIfAvailable()).thenReturn(null);

        SystemHealthMonitor monitor = new SystemHealthMonitor(healthEndpoint, metricsProvider);
        assertEquals(1.0, monitor.getHealthScore());
    }
}
