package com.opslens.api.application.repository;

import com.opslens.api.application.entity.MonitoredApplication;
import com.opslens.api.monitoring.entity.HealthStatus;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonitoredApplicationRepository
        extends JpaRepository<MonitoredApplication, Long> {

    Page<MonitoredApplication> findByNameContainingIgnoreCase(
        String name, Pageable pageable);

    Page<MonitoredApplication> findByNameContainingIgnoreCaseAndActive(
        String name, boolean active, Pageable pageable);

    Page<MonitoredApplication> findByActive(boolean active, Pageable pageable);

    Page<MonitoredApplication> findByOwnerIdAndNameContainingIgnoreCase(
        Long ownerId, String name, Pageable pageable);

    Page<MonitoredApplication> findByOwnerIdAndNameContainingIgnoreCaseAndActive(
        Long ownerId, String name, boolean active, Pageable pageable);

    Page<MonitoredApplication> findByOwnerIdAndActive(
        Long ownerId, boolean active, Pageable pageable);

    Page<MonitoredApplication> findByOwnerId(
        Long ownerId, Pageable pageable);

    boolean existsByOwnerIdAndName(Long ownerId, String name);

    long countByActiveTrue();

    List<MonitoredApplication> findByActiveTrue();

    long countByLastStatus(HealthStatus status);

    long countByActiveTrueAndLastStatus(HealthStatus status);
}