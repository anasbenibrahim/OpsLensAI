package com.opslens.api.monitoring.service;

import com.opslens.api.application.entity.MonitoredApplication;
import com.opslens.api.application.repository.MonitoredApplicationRepository;
import com.opslens.api.application.service.CurrentUserService;
import com.opslens.api.common.dto.PageResponse;
import com.opslens.api.common.exception.ResourceNotFoundException;
import com.opslens.api.monitoring.dto.ApplicationHealthResponse;
import com.opslens.api.monitoring.dto.HealthCheckResultResponse;
import com.opslens.api.monitoring.entity.HealthCheckResult;
import com.opslens.api.monitoring.entity.HealthStatus;
import com.opslens.api.monitoring.repository.HealthCheckResultRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class ApplicationHealthService {

    private final MonitoredApplicationRepository applicationRepository;
    private final HealthCheckResultRepository resultRepository;
    private final CurrentUserService currentUserService;

    public ApplicationHealthService(MonitoredApplicationRepository applicationRepository,
                                    HealthCheckResultRepository resultRepository,
                                    CurrentUserService currentUserService) {
        this.applicationRepository = applicationRepository;
        this.resultRepository = resultRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public ApplicationHealthResponse getHealth(Long applicationId) {
        MonitoredApplication app = findOwnedApplication(applicationId);

        Instant since = Instant.now().minus(24, ChronoUnit.HOURS);
        long total = resultRepository.countByApplicationIdAndCheckedAtAfter(applicationId, since);
        long up = resultRepository.countByApplicationIdAndStatusAndCheckedAtAfter(
            applicationId, HealthStatus.UP, since);
        double uptime = total == 0 ? 0.0 : (up * 100.0) / total;

        // dernier résultat pour récupérer responseTime
        Long lastResponseTime = resultRepository
            .findByApplicationIdOrderByCheckedAtDesc(applicationId, Pageable.ofSize(1))
            .stream().findFirst()
            .map(HealthCheckResult::getResponseTimeMs)
            .orElse(null);

        return new ApplicationHealthResponse(
            app.getId(),
            app.getName(),
            app.getLastStatus(),
            app.getLastCheckAt(),
            lastResponseTime,
            app.getConsecutiveFailures(),
            Math.round(uptime * 100.0) / 100.0,  // arrondi 2 décimales
            total,
            up
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<HealthCheckResultResponse> getHistory(Long applicationId,
                                                              Pageable pageable) {
        findOwnedApplication(applicationId);
        return PageResponse.from(
            resultRepository
                .findByApplicationIdOrderByCheckedAtDesc(applicationId, pageable)
                .map(this::toResponse)
        );
    }

    private MonitoredApplication findOwnedApplication(Long id) {
        MonitoredApplication app = applicationRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Application not found: " + id));

        if (!currentUserService.isAdmin()
                && !app.getOwner().getId().equals(currentUserService.getCurrentUser().getId())) {
            throw new AccessDeniedException("You do not have access to this application");
        }
        return app;
    }

    private HealthCheckResultResponse toResponse(HealthCheckResult r) {
        return new HealthCheckResultResponse(
            r.getId(), r.getStatus(), r.getHttpStatus(),
            r.getResponseTimeMs(), r.getErrorMessage(), r.getCheckedAt()
        );
    }
}