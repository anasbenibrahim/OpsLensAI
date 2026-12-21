package com.opslens.api.incident.repository;

import com.opslens.api.incident.entity.Incident;
import com.opslens.api.incident.entity.IncidentSeverity;
import com.opslens.api.incident.entity.IncidentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    /**
     * Active incidents for an app (OPEN or ACKNOWLEDGED).
     */
    List<Incident> findByApplicationIdAndStatusNot(Long applicationId, IncidentStatus status);

    /**
     * Filter for ADMIN: no ownership filter.
     */
    @Query("""
        SELECT i FROM Incident i
        WHERE (:status   IS NULL OR i.status   = :status)
          AND (:severity IS NULL OR i.severity = :severity)
          AND (:applicationId IS NULL OR i.application.id = :applicationId)
        """)
    Page<Incident> findAllFiltered(
        @Param("status") IncidentStatus status,
        @Param("severity") IncidentSeverity severity,
        @Param("applicationId") Long applicationId,
        Pageable pageable);

    /**
     * Filter for USER: only incidents of apps they own.
     */
    @Query("""
        SELECT i FROM Incident i
        WHERE i.application.owner.id = :ownerId
          AND (:status   IS NULL OR i.status   = :status)
          AND (:severity IS NULL OR i.severity = :severity)
          AND (:applicationId IS NULL OR i.application.id = :applicationId)
        """)
    Page<Incident> findAllFilteredByOwner(
        @Param("ownerId") Long ownerId,
        @Param("status") IncidentStatus status,
        @Param("severity") IncidentSeverity severity,
        @Param("applicationId") Long applicationId,
        Pageable pageable);

    long countByStatus(IncidentStatus status);

    long countByApplicationOwnerIdAndStatus(Long ownerId, IncidentStatus status);
}