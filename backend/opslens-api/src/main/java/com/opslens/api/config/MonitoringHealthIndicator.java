package com.opslens.api.config;

import com.opslens.api.application.repository.MonitoredApplicationRepository;
import com.opslens.api.monitoring.entity.HealthStatus;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;
import org.springframework.stereotype.Component;

@Component("opslensMonitoring")
public class MonitoringHealthIndicator implements HealthIndicator {

    private static final Status DEGRADED = new Status("DEGRADED");

    private final MonitoredApplicationRepository applicationRepository;

    public MonitoringHealthIndicator(MonitoredApplicationRepository applicationRepository) {
        this.applicationRepository = applicationRepository;
    }

    @Override
    public Health health() {
        long total = applicationRepository.count();
        long down = applicationRepository.countByActiveTrueAndLastStatus(HealthStatus.DOWN);

        Health.Builder builder = down == 0
            ? Health.up()
            : Health.status(DEGRADED);

        return builder
            .withDetail("totalApplications", total)
            .withDetail("downApplications", down)
            .build();
    }
}