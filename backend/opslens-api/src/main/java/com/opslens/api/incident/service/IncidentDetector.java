package com.opslens.api.incident.service;

import com.opslens.api.application.entity.MonitoredApplication;
import com.opslens.api.incident.config.IncidentProperties;
import com.opslens.api.incident.entity.*;
import com.opslens.api.incident.repository.IncidentRepository;
import com.opslens.api.monitoring.dto.HttpCheckOutcome;
import com.opslens.api.monitoring.entity.HealthStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class IncidentDetector {

    private static final Logger log = LoggerFactory.getLogger(IncidentDetector.class);

    private final IncidentRepository incidentRepository;
    private final IncidentProperties properties;

    public IncidentDetector(IncidentRepository incidentRepository,
                            IncidentProperties properties) {
        this.incidentRepository = incidentRepository;
        this.properties = properties;
    }

    /**
     * Called by HealthCheckPersister AFTER the app state was updated.
     * Runs in the same transaction as the health check.
     */
    @Transactional
    public void evaluate(MonitoredApplication app, HttpCheckOutcome outcome) {
        if (outcome.status() == HealthStatus.DOWN) {
            evaluateDown(app, outcome);
        } else if (outcome.status() == HealthStatus.UP) {
            evaluateUp(app);
        }
    }

    private void evaluateDown(MonitoredApplication app, HttpCheckOutcome outcome) {
        if (app.getConsecutiveFailures() < properties.getFailureThreshold()) {
            return;
        }

        // Check if an active incident already exists (OPEN or ACKNOWLEDGED)
        List<Incident> active = incidentRepository
            .findByApplicationIdAndStatusNot(app.getId(), IncidentStatus.RESOLVED);

        if (!active.isEmpty()) {
            return; // already tracked
        }

        IncidentType type = determineType(outcome);
        IncidentSeverity severity = determineSeverity(outcome, type);

        Incident incident = new Incident();
        incident.setApplication(app);
        incident.setType(type);
        incident.setSeverity(severity);
        incident.setStatus(IncidentStatus.OPEN);
        incident.setMessage(buildMessage(outcome));

        incidentRepository.save(incident);

        log.info("Incident created: appId={} name='{}' type={} severity={}",
            app.getId(), app.getName(), type, severity);
    }

    private void evaluateUp(MonitoredApplication app) {
        List<Incident> active = incidentRepository
            .findByApplicationIdAndStatusNot(app.getId(), IncidentStatus.RESOLVED);

        if (active.isEmpty()) {
            return;
        }

        Instant now = Instant.now();
        for (Incident incident : active) {
            incident.setStatus(IncidentStatus.RESOLVED);
            incident.setResolvedAt(now);
            incidentRepository.save(incident);
        }

        log.info("Resolved {} incident(s) for appId={} name='{}'",
            active.size(), app.getId(), app.getName());
    }

    private IncidentType determineType(HttpCheckOutcome outcome) {
        if (outcome.httpStatus() == null) {
            String err = outcome.errorMessage() == null ? "" : outcome.errorMessage().toLowerCase();
            if (err.contains("timed out") || err.contains("timeout")) {
                return IncidentType.TIMEOUT;
            }
            return IncidentType.DOWNTIME;
        }
        return IncidentType.HTTP_ERROR;
    }

    private IncidentSeverity determineSeverity(HttpCheckOutcome outcome, IncidentType type) {
        return switch (type) {
            case TIMEOUT -> IncidentSeverity.HIGH;
            case DOWNTIME -> IncidentSeverity.HIGH;
            case HTTP_ERROR -> outcome.httpStatus() != null && outcome.httpStatus() >= 500
                ? IncidentSeverity.HIGH
                : IncidentSeverity.MEDIUM;
            case SLOW_RESPONSE -> IncidentSeverity.LOW;
        };
    }

    private String buildMessage(HttpCheckOutcome outcome) {
        if (outcome.errorMessage() != null && !outcome.errorMessage().isBlank()) {
            return truncate(outcome.errorMessage());
        }
        if (outcome.httpStatus() != null) {
            return "HTTP " + outcome.httpStatus() + " returned";
        }
        return "Application is unreachable";
    }

    private String truncate(String msg) {
        return msg.length() > 1000 ? msg.substring(0, 1000) : msg;
    }
}