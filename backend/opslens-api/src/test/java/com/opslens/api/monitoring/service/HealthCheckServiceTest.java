package com.opslens.api.monitoring.service;


import com.opslens.api.application.entity.MonitoredApplication;
import com.opslens.api.application.repository.MonitoredApplicationRepository;
import com.opslens.api.monitoring.dto.HttpCheckOutcome;
import com.opslens.api.monitoring.entity.HealthCheckResult;
import com.opslens.api.monitoring.entity.HealthStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HealthCheckServiceTest {

    @Mock MonitoredApplicationRepository applicationRepository;
    @Mock HttpHealthChecker httpChecker;
    @Mock HealthCheckPersister persister;

    @InjectMocks HealthCheckService healthCheckService;

    @Test
    void check_shouldCallHttpAndPersist() {
        MonitoredApplication app = new MonitoredApplication();
        app.setId(1L);
        app.setHealthUrl("https://api.shop.com/health");

        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));

        HttpCheckOutcome outcome = new HttpCheckOutcome(
            HealthStatus.UP, 200, 120L, null);
        when(httpChecker.check("https://api.shop.com/health")).thenReturn(outcome);

        HealthCheckResult saved = new HealthCheckResult();
        saved.setId(99L);
        saved.setStatus(HealthStatus.UP);
        when(persister.persist(eq(1L), any(HttpCheckOutcome.class))).thenReturn(saved);

        HealthCheckResult result = healthCheckService.check(1L);

        assertThat(result.getId()).isEqualTo(99L);
        verify(httpChecker).check("https://api.shop.com/health");
        verify(persister).persist(eq(1L), eq(outcome));
    }
}