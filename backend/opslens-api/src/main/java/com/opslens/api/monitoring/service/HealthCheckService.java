package com.opslens.api.monitoring.service;

import com.opslens.api.application.entity.MonitoredApplication;
import com.opslens.api.application.repository.MonitoredApplicationRepository;
import com.opslens.api.common.exception.ResourceNotFoundException;
import com.opslens.api.monitoring.dto.HttpCheckOutcome;
import com.opslens.api.monitoring.entity.HealthCheckResult;
import org.springframework.stereotype.Service;

@Service
public class HealthCheckService {

    private final MonitoredApplicationRepository applicationRepository;
    private final HttpHealthChecker httpChecker;
    private final HealthCheckPersister persister;

    public HealthCheckService(MonitoredApplicationRepository applicationRepository,
                              HttpHealthChecker httpChecker,
                              HealthCheckPersister persister) {
        this.applicationRepository = applicationRepository;
        this.httpChecker = httpChecker;
        this.persister = persister;
    }

    /**
     * Non @Transactional : l'appel HTTP ne doit pas retenir une connexion DB.
     * La persistance est déléguée à HealthCheckPersister (@Transactional).
     */
    public HealthCheckResult check(Long applicationId) {
        MonitoredApplication app = applicationRepository.findById(applicationId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Application not found: " + applicationId));

        HttpCheckOutcome outcome = httpChecker.check(app.getHealthUrl());

        return persister.persist(applicationId, outcome);
    }
}