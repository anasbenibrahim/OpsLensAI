package com.opslens.api.monitoring.scheduler;

import com.opslens.api.application.entity.MonitoredApplication;
import com.opslens.api.application.repository.MonitoredApplicationRepository;
import com.opslens.api.monitoring.config.MonitoringProperties;
import com.opslens.api.monitoring.service.HealthCheckService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(name = "opslens.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class HealthCheckScheduler {

    private static final Logger log = LoggerFactory.getLogger(HealthCheckScheduler.class);

    private final MonitoredApplicationRepository applicationRepository;
    private final HealthCheckService healthCheckService;
    private final TaskExecutor healthCheckExecutor;

    public HealthCheckScheduler(MonitoredApplicationRepository applicationRepository,
                                HealthCheckService healthCheckService,
                                TaskExecutor healthCheckExecutor) {
        this.applicationRepository = applicationRepository;
        this.healthCheckService = healthCheckService;
        this.healthCheckExecutor = healthCheckExecutor;
    }

    @Scheduled(fixedDelayString = "${opslens.monitoring.interval-ms:60000}")
    public void runAllChecks() {
        List<MonitoredApplication> active = applicationRepository.findByActiveTrue();

        if (active.isEmpty()) {
            log.debug("No active applications to monitor");
            return;
        }

        log.debug("Scheduling {} health checks", active.size());

        for (MonitoredApplication app : active) {
            healthCheckExecutor.execute(() -> {
                try {
                    healthCheckService.check(app.getId());
                } catch (Exception e) {
                    log.warn("Health check failed for app id={} name='{}': {}",
                        app.getId(), app.getName(), e.getMessage());
                }
            });
        }
    }
}