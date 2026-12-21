package com.opslens.api.monitoring.repository;

import com.opslens.api.monitoring.entity.HealthCheckResult;
import com.opslens.api.monitoring.entity.HealthStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface HealthCheckResultRepository
        extends JpaRepository<HealthCheckResult, Long> {

    Page<HealthCheckResult> findByApplicationIdOrderByCheckedAtDesc(
        Long applicationId, Pageable pageable);

    long countByApplicationIdAndCheckedAtAfter(Long applicationId, Instant since);

    long countByApplicationIdAndStatusAndCheckedAtAfter(
        Long applicationId, HealthStatus status, Instant since);

    long countByApplicationIdAndStatus(Long applicationId, HealthStatus status);
}