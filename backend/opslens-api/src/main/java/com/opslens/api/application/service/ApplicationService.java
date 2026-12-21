package com.opslens.api.application.service;

import com.opslens.api.application.dto.*;
import com.opslens.api.application.entity.MonitoredApplication;
import com.opslens.api.application.repository.MonitoredApplicationRepository;
import com.opslens.api.auth.entity.User;
import com.opslens.api.common.dto.PageResponse;
import com.opslens.api.common.exception.DuplicateResourceException;
import com.opslens.api.common.exception.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplicationService {

    private final MonitoredApplicationRepository applicationRepository;
    private final CurrentUserService currentUserService;

    public ApplicationService(MonitoredApplicationRepository applicationRepository,
                              CurrentUserService currentUserService) {
        this.applicationRepository = applicationRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ApplicationResponse> list(Pageable pageable,
                                                  String search,
                                                  Boolean active) {
        User currentUser = currentUserService.getCurrentUser();
        Page<MonitoredApplication> page;

        if (currentUserService.isAdmin()) {
            if (search != null && !search.isBlank() && active != null) {
                page = applicationRepository.findByNameContainingIgnoreCaseAndActive(
                    search, active, pageable);
            } else if (search != null && !search.isBlank()) {
                page = applicationRepository.findByNameContainingIgnoreCase(
                    search, pageable);
            } else if (active != null) {
                page = applicationRepository.findByActive(active, pageable);
            } else {
                page = applicationRepository.findAll(pageable);
            }
        } else {
            if (search != null && !search.isBlank() && active != null) {
                page = applicationRepository.findByOwnerIdAndNameContainingIgnoreCaseAndActive(
                    currentUser.getId(), search, active, pageable);
            } else if (search != null && !search.isBlank()) {
                page = applicationRepository.findByOwnerIdAndNameContainingIgnoreCase(
                    currentUser.getId(), search, pageable);
            } else if (active != null) {
                page = applicationRepository.findByOwnerIdAndActive(
                    currentUser.getId(), active, pageable);
            } else {
                page = applicationRepository.findByOwnerId(
                    currentUser.getId(), pageable);
            }
        }

        return PageResponse.from(page.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public ApplicationResponse getById(Long id) {
        return toResponse(findOwnedApplication(id));
    }

    @Transactional
    public ApplicationResponse create(CreateApplicationRequest request) {
        User owner = currentUserService.getCurrentUser();

        if (applicationRepository.existsByOwnerIdAndName(owner.getId(), request.name())) {
            throw new DuplicateResourceException(
                "Application with name '" + request.name() + "' already exists");
        }

        MonitoredApplication app = new MonitoredApplication();
        app.setName(request.name().trim());
        app.setHealthUrl(request.healthUrl().trim());
        app.setDescription(request.description());
        app.setActive(true);
        app.setOwner(owner);

        return toResponse(applicationRepository.save(app));
    }

    @Transactional
    public ApplicationResponse update(Long id, UpdateApplicationRequest request) {
        MonitoredApplication app = findOwnedApplication(id);

        boolean nameChanged = !app.getName().equals(request.name());
        if (nameChanged && applicationRepository
                .existsByOwnerIdAndName(app.getOwner().getId(), request.name())) {
            throw new DuplicateResourceException(
                "Application with name '" + request.name() + "' already exists");
        }

        app.setName(request.name().trim());
        app.setHealthUrl(request.healthUrl().trim());
        app.setDescription(request.description());

        return toResponse(applicationRepository.save(app));
    }

    @Transactional
    public ApplicationResponse toggleActive(Long id) {
        MonitoredApplication app = findOwnedApplication(id);
        app.setActive(!app.isActive());
        return toResponse(applicationRepository.save(app));
    }

    @Transactional
    public void delete(Long id) {
        MonitoredApplication app = findOwnedApplication(id);
        applicationRepository.delete(app);
    }

    @Transactional(readOnly = true)
    public AdminStatsResponse getAdminStats() {
        long total = applicationRepository.count();
        long active = applicationRepository.countByActiveTrue();
        return new AdminStatsResponse(total, active);
    }

    private MonitoredApplication findOwnedApplication(Long id) {
        MonitoredApplication app = applicationRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Application not found: " + id));

        if (!currentUserService.isAdmin()
                && !app.getOwner().getId().equals(currentUserService.getCurrentUser().getId())) {
            throw new AccessDeniedException(
                "You do not have access to this application");
        }

        return app;
    }

    private ApplicationResponse toResponse(MonitoredApplication app) {
        User owner = app.getOwner();
        return new ApplicationResponse(
            app.getId(),
            app.getName(),
            app.getHealthUrl(),
            app.getDescription(),
            app.isActive(),
            new ApplicationResponse.OwnerSummary(
                owner.getId(), owner.getEmail(), owner.getFullName()),
            app.getCreatedAt(),
            app.getUpdatedAt()
        );
    }
}