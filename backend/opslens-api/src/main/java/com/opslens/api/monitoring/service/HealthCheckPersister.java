package com.opslens.api.monitoring.service;

import com.opslens.api.application.entity.MonitoredApplication;
import com.opslens.api.application.repository.MonitoredApplicationRepository;
import com.opslens.api.common.exception.ResourceNotFoundException;
import com.opslens.api.monitoring.dto.HttpCheckOutcome;
import com.opslens.api.monitoring.entity.HealthCheckResult;
import com.opslens.api.monitoring.entity.HealthStatus;
import com.opslens.api.monitoring.repository.HealthCheckResultRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.opslens.api.incident.service.IncidentDetector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;

@Service
public class HealthCheckPersister {

    private final MonitoredApplicationRepository applicationRepository;
    private final HealthCheckResultRepository resultRepository;
    private final IncidentDetector incidentDetector;
    private static final Logger log = LoggerFactory.getLogger(HealthCheckPersister.class);

    public HealthCheckPersister(MonitoredApplicationRepository applicationRepository,
                                HealthCheckResultRepository resultRepository,
                                IncidentDetector incidentDetector) {   // ← new
        this.applicationRepository = applicationRepository;
        this.resultRepository = resultRepository;
        this.incidentDetector = incidentDetector;
    }

    @Transactional
    public HealthCheckResult persist(Long applicationId, HttpCheckOutcome outcome) {
        MonitoredApplication app = applicationRepository.findById(applicationId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Application not found: " + applicationId));

        Instant now = Instant.now();

        app.setLastStatus(outcome.status());
        app.setLastCheckAt(now);
        if (outcome.status() == HealthStatus.UP) {
            app.setConsecutiveFailures(0);
        } else {
            app.setConsecutiveFailures(app.getConsecutiveFailures() + 1);
        }
        applicationRepository.save(app);

        HealthCheckResult result = new HealthCheckResult();
        result.setApplication(app);
        result.setStatus(outcome.status());
        result.setHttpStatus(outcome.httpStatus());
        result.setResponseTimeMs(outcome.responseTimeMs());
        result.setErrorMessage(truncate(outcome.errorMessage()));
        result.setCheckedAt(now);
        resultRepository.save(result);

        // Incident detection — wrapped so a detection failure doesn't lose the check
        try {
            incidentDetector.evaluate(app, outcome);
        } catch (Exception e) {
            log.warn("Incident detection failed for appId={}: {}", app.getId(), e.getMessage());
        }

        return result;
    }

    private String truncate(String msg) {
        if (msg == null) return null;
        return msg.length() > 1000 ? msg.substring(0, 1000) : msg;
    }
}