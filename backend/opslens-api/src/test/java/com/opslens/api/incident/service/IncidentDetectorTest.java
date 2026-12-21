package com.opslens.api.incident.service;


import com.opslens.api.application.entity.MonitoredApplication;
import com.opslens.api.incident.config.IncidentProperties;
import com.opslens.api.incident.entity.*;
import com.opslens.api.incident.repository.IncidentRepository;
import com.opslens.api.monitoring.dto.HttpCheckOutcome;
import com.opslens.api.monitoring.entity.HealthStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IncidentDetectorTest {

    @Mock IncidentRepository incidentRepository;
    @Mock IncidentProperties properties;
    @InjectMocks IncidentDetector detector;

    private MonitoredApplication app;

    @BeforeEach
    void setUp() {
        app = new MonitoredApplication();
        app.setId(1L);
        app.setName("E-commerce API");
    }

    @Test
    void evaluate_down_belowThreshold_doesNothing() {
        when(properties.getFailureThreshold()).thenReturn(3);
        app.setConsecutiveFailures(2);
        HttpCheckOutcome outcome = new HttpCheckOutcome(HealthStatus.DOWN, 500, 100L, "err");

        detector.evaluate(app, outcome);

        verifyNoInteractions(incidentRepository);
    }

    @Test
    void evaluate_down_atThresholdNoExistingIncident_createsOpenIncident() {
        when(properties.getFailureThreshold()).thenReturn(3);
        app.setConsecutiveFailures(3);
        when(incidentRepository.findByApplicationIdAndStatusNot(1L, IncidentStatus.RESOLVED))
            .thenReturn(List.of());
        HttpCheckOutcome outcome = new HttpCheckOutcome(HealthStatus.DOWN, 500, 100L, "Server Error");

        detector.evaluate(app, outcome);

        ArgumentCaptor<Incident> captor = ArgumentCaptor.forClass(Incident.class);
        verify(incidentRepository).save(captor.capture());
        Incident saved = captor.getValue();

        assertThat(saved.getStatus()).isEqualTo(IncidentStatus.OPEN);
        assertThat(saved.getType()).isEqualTo(IncidentType.HTTP_ERROR);
        assertThat(saved.getSeverity()).isEqualTo(IncidentSeverity.HIGH);
    }

    @Test
    void evaluate_down_atThresholdWithActiveIncident_doesNotCreateAnother() {
        when(properties.getFailureThreshold()).thenReturn(3);
        app.setConsecutiveFailures(3);
        when(incidentRepository.findByApplicationIdAndStatusNot(1L, IncidentStatus.RESOLVED))
            .thenReturn(List.of(new Incident()));
        HttpCheckOutcome outcome = new HttpCheckOutcome(HealthStatus.DOWN, 500, 100L, "err");

        detector.evaluate(app, outcome);

        verify(incidentRepository, never()).save(any());
    }

    @Test
    void evaluate_down_timeout_createsTimeoutIncident() {
        when(properties.getFailureThreshold()).thenReturn(3);
        app.setConsecutiveFailures(3);
        when(incidentRepository.findByApplicationIdAndStatusNot(1L, IncidentStatus.RESOLVED))
            .thenReturn(List.of());
        HttpCheckOutcome outcome = new HttpCheckOutcome(
            HealthStatus.DOWN, null, 5000L, "I/O error: Read timed out");

        detector.evaluate(app, outcome);

        ArgumentCaptor<Incident> captor = ArgumentCaptor.forClass(Incident.class);
        verify(incidentRepository).save(captor.capture());
        assertThat(captor.getValue().getType()).isEqualTo(IncidentType.TIMEOUT);
        assertThat(captor.getValue().getSeverity()).isEqualTo(IncidentSeverity.HIGH);
    }

    @Test
    void evaluate_up_resolvesActiveIncident() {
        app.setConsecutiveFailures(0);
        Incident active = new Incident();
        active.setStatus(IncidentStatus.OPEN);
        when(incidentRepository.findByApplicationIdAndStatusNot(1L, IncidentStatus.RESOLVED))
            .thenReturn(List.of(active));
        HttpCheckOutcome outcome = new HttpCheckOutcome(HealthStatus.UP, 200, 50L, null);

        detector.evaluate(app, outcome);

        assertThat(active.getStatus()).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(active.getResolvedAt()).isNotNull();
        verify(incidentRepository).save(active);
    }

    @Test
    void evaluate_up_noActiveIncident_doesNothing() {
        app.setConsecutiveFailures(0);
        when(incidentRepository.findByApplicationIdAndStatusNot(1L, IncidentStatus.RESOLVED))
            .thenReturn(List.of());
        HttpCheckOutcome outcome = new HttpCheckOutcome(HealthStatus.UP, 200, 50L, null);

        detector.evaluate(app, outcome);

        verify(incidentRepository, never()).save(any());
    }
}