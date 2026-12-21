package com.opslens.api.incident.service;

import com.opslens.api.application.entity.MonitoredApplication;
import com.opslens.api.application.repository.MonitoredApplicationRepository;
import com.opslens.api.application.service.CurrentUserService;
import com.opslens.api.auth.entity.User;
import com.opslens.api.common.dto.PageResponse;
import com.opslens.api.common.exception.ResourceNotFoundException;
import com.opslens.api.incident.dto.IncidentResponse;
import com.opslens.api.incident.entity.*;
import com.opslens.api.incident.repository.IncidentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;
    private final MonitoredApplicationRepository applicationRepository;
    private final CurrentUserService currentUserService;

    public IncidentService(IncidentRepository incidentRepository,
                           MonitoredApplicationRepository applicationRepository,
                           CurrentUserService currentUserService) {
        this.incidentRepository = incidentRepository;
        this.applicationRepository = applicationRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public PageResponse<IncidentResponse> list(Pageable pageable,
                                               IncidentStatus status,
                                               IncidentSeverity severity,
                                               Long applicationId) {
        User currentUser = currentUserService.getCurrentUser();
        Page<Incident> page;

        if (currentUserService.isAdmin()) {
            page = incidentRepository.findAllFiltered(status, severity, applicationId, pageable);
        } else {
            page = incidentRepository.findAllFilteredByOwner(
                currentUser.getId(), status, severity, applicationId, pageable);
        }

        return PageResponse.from(page.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public IncidentResponse getById(Long id) {
        return toResponse(findAccessibleIncident(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<IncidentResponse> listByApplication(Long applicationId, Pageable pageable) {
        MonitoredApplication app = findAccessibleApplication(applicationId);
        Page<Incident> page = incidentRepository.findAllFiltered(
            null, null, app.getId(), pageable);
        return PageResponse.from(page.map(this::toResponse));
    }

    @Transactional
    public IncidentResponse acknowledge(Long id) {
        Incident incident = findAccessibleIncident(id);

        if (incident.getStatus() == IncidentStatus.RESOLVED) {
            throw new IllegalStateException("Cannot acknowledge a RESOLVED incident");
        }
        if (incident.getStatus() == IncidentStatus.ACKNOWLEDGED) {
            return toResponse(incident);  // idempotent
        }

        incident.setStatus(IncidentStatus.ACKNOWLEDGED);
        incident.setAcknowledgedAt(Instant.now());
        return toResponse(incidentRepository.save(incident));
    }

    @Transactional
    public IncidentResponse resolve(Long id) {
        Incident incident = findAccessibleIncident(id);

        if (incident.getStatus() == IncidentStatus.RESOLVED) {
            return toResponse(incident);  // idempotent
        }

        incident.setStatus(IncidentStatus.RESOLVED);
        incident.setResolvedAt(Instant.now());
        return toResponse(incidentRepository.save(incident));
    }

    private Incident findAccessibleIncident(Long id) {
        Incident incident = incidentRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + id));

        if (!currentUserService.isAdmin()) {
            Long ownerId = incident.getApplication().getOwner().getId();
            if (!ownerId.equals(currentUserService.getCurrentUser().getId())) {
                throw new AccessDeniedException("You do not have access to this incident");
            }
        }
        return incident;
    }

    private MonitoredApplication findAccessibleApplication(Long id) {
        MonitoredApplication app = applicationRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + id));

        if (!currentUserService.isAdmin()
                && !app.getOwner().getId().equals(currentUserService.getCurrentUser().getId())) {
            throw new AccessDeniedException("You do not have access to this application");
        }
        return app;
    }

    private IncidentResponse toResponse(Incident i) {
        return new IncidentResponse(
            i.getId(),
            i.getApplication().getId(),
            i.getApplication().getName(),
            i.getType(),
            i.getSeverity(),
            i.getStatus(),
            i.getMessage(),
            i.getDetectedAt(),
            i.getAcknowledgedAt(),
            i.getResolvedAt()
        );
    }
}