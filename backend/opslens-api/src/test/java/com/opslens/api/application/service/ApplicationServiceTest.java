package com.opslens.api.application.service;

import com.opslens.api.application.dto.CreateApplicationRequest;
import com.opslens.api.application.entity.MonitoredApplication;
import com.opslens.api.application.repository.MonitoredApplicationRepository;
import com.opslens.api.auth.entity.User;
import com.opslens.api.common.exception.DuplicateResourceException;
import com.opslens.api.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock MonitoredApplicationRepository applicationRepository;
    @Mock CurrentUserService currentUserService;
    @InjectMocks ApplicationService applicationService;

    private User owner;
    private User otherUser;

    @BeforeEach
    void setUp() {
        owner = new User();
        owner.setId(1L);
        owner.setEmail("owner@opslens.ai");
        owner.setFullName("Owner");

        otherUser = new User();
        otherUser.setId(2L);
        otherUser.setEmail("other@opslens.ai");
        otherUser.setFullName("Other");
    }

    @Test
    void create_shouldSetOwnerAndReturnResponse() {
        when(currentUserService.getCurrentUser()).thenReturn(owner);
        when(applicationRepository.existsByOwnerIdAndName(1L, "E-commerce API"))
            .thenReturn(false);
        when(applicationRepository.save(any(MonitoredApplication.class)))
            .thenAnswer(inv -> {
                MonitoredApplication a = inv.getArgument(0);
                a.setId(10L);
                return a;
            });

        CreateApplicationRequest req = new CreateApplicationRequest(
            "E-commerce API", "https://api.shop.com/health", "desc");

        var response = applicationService.create(req);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.name()).isEqualTo("E-commerce API");
        assertThat(response.owner().id()).isEqualTo(1L);
        verify(applicationRepository).save(any(MonitoredApplication.class));
    }

    @Test
    void create_shouldThrowWhenNameAlreadyExists() {
        when(currentUserService.getCurrentUser()).thenReturn(owner);
        when(applicationRepository.existsByOwnerIdAndName(1L, "E-commerce API"))
            .thenReturn(true);

        CreateApplicationRequest req = new CreateApplicationRequest(
            "E-commerce API", "https://api.shop.com/health", null);

        assertThatThrownBy(() -> applicationService.create(req))
            .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void getById_shouldThrowWhenNotOwned() {
        MonitoredApplication app = new MonitoredApplication();
        app.setId(5L);
        app.setOwner(otherUser);

        when(applicationRepository.findById(5L)).thenReturn(Optional.of(app));
        when(currentUserService.isAdmin()).thenReturn(false);
        when(currentUserService.getCurrentUser()).thenReturn(owner);

        assertThatThrownBy(() -> applicationService.getById(5L))
            .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getById_shouldReturnWhenOwned() {
        MonitoredApplication app = new MonitoredApplication();
        app.setId(5L);
        app.setName("MyApp");
        app.setHealthUrl("https://x.com/h");
        app.setOwner(owner);

        when(applicationRepository.findById(5L)).thenReturn(Optional.of(app));
        when(currentUserService.isAdmin()).thenReturn(false);
        when(currentUserService.getCurrentUser()).thenReturn(owner);

        var response = applicationService.getById(5L);

        assertThat(response.id()).isEqualTo(5L);
    }

    @Test
    void delete_shouldThrowWhenNotOwned() {
        MonitoredApplication app = new MonitoredApplication();
        app.setId(5L);
        app.setOwner(otherUser);

        when(applicationRepository.findById(5L)).thenReturn(Optional.of(app));
        when(currentUserService.isAdmin()).thenReturn(false);
        when(currentUserService.getCurrentUser()).thenReturn(owner);

        assertThatThrownBy(() -> applicationService.delete(5L))
            .isInstanceOf(AccessDeniedException.class);
        verify(applicationRepository, never()).delete(any());
    }

    @Test
    void getById_shouldThrowWhenNotFound() {
        when(applicationRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> applicationService.getById(99L))
            .isInstanceOf(ResourceNotFoundException.class);
    }
}