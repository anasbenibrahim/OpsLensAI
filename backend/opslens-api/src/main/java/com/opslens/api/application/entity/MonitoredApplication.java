package com.opslens.api.application.entity;

import com.opslens.api.auth.entity.User;
import com.opslens.api.monitoring.entity.HealthStatus;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "monitored_applications",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_monitored_app_owner_name",
        columnNames = {"owner_id", "name"}
    )
)
public class MonitoredApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 500)
    private String healthUrl;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "last_status", length = 20, nullable = false)
    private HealthStatus lastStatus = HealthStatus.UNKNOWN;

    @Column(name = "last_check_at")
    private Instant lastCheckAt;

    @Column(name = "consecutive_failures", nullable = false)
    private int consecutiveFailures = 0;

    // Getters / Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getHealthUrl() { return healthUrl; }
    public void setHealthUrl(String healthUrl) { this.healthUrl = healthUrl; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public User getOwner() { return owner; }
    public void setOwner(User owner) { this.owner = owner; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public HealthStatus getLastStatus() { return lastStatus; }
    public void setLastStatus(HealthStatus lastStatus) { this.lastStatus = lastStatus; }
    public Instant getLastCheckAt() { return lastCheckAt; }
    public void setLastCheckAt(Instant lastCheckAt) { this.lastCheckAt = lastCheckAt; }
    public int getConsecutiveFailures() { return consecutiveFailures; }
    public void setConsecutiveFailures(int consecutiveFailures) { this.consecutiveFailures = consecutiveFailures; }
}