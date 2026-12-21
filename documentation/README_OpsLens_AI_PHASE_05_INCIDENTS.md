# 📘 OpsLens AI — Phase 05 Documentation

## Incident Detection and Lifecycle Management

---

## 🎯 Objective of the phase

Turn raw health check failures into **actionable incidents** with a full lifecycle. The system must:

- **Detect** incidents automatically when an application crosses the failure threshold
- **Resolve** incidents automatically when the application recovers
- Support **manual triage**: acknowledge and resolve
- Classify incidents by **type** and **severity** for prioritization
- Preserve **ownership rules** (a `USER` only sees incidents of their own apps)
- Provide **filters** and **pagination** for dashboards

---

## 🗺️ Architecture overview

```text
                    HealthCheckPersister (@Transactional)
                           │
                           │ after updating app state
                           ▼
                    IncidentDetector (@Transactional)
                    ├─ DOWN & consecutiveFailures >= threshold
                    │   └─ no active incident? → CREATE OPEN incident
                    ├─ UP & active incident exists?
                    │   └─ → MARK RESOLVED (resolvedAt = now)
                    └─ otherwise → do nothing

                    IncidentService
                    ├─ list (pagination + filters)
                    ├─ getById
                    ├─ acknowledge (OPEN → ACKNOWLEDGED)
                    ├─ resolve     (→ RESOLVED)
                    └─ listByApplication

   GET    /api/v1/incidents?status=OPEN&severity=HIGH&applicationId=1
   GET    /api/v1/incidents/{id}
   PATCH  /api/v1/incidents/{id}/acknowledge
   PATCH  /api/v1/incidents/{id}/resolve
   GET    /api/v1/applications/{id}/incidents
```

### Business rules enforced

| Rule | Where |
|---|---|
| Incident created when `consecutiveFailures >= 3` and no active incident | `IncidentDetector.evaluateDown` |
| Incident auto-resolved when app becomes UP | `IncidentDetector.evaluateUp` |
| Severity determined by incident type + HTTP status | `IncidentDetector.determineSeverity` |
| A `USER` sees only incidents of **their own** apps | `IncidentService` (via `CurrentUserService`) |
| `ADMIN` sees all incidents | `IncidentService` |
| Cannot acknowledge a `RESOLVED` incident | `IncidentService.acknowledge` |
| Cannot resolve an already `RESOLVED` incident | `IncidentService.resolve` (idempotent) |
| Threshold configurable (default 3) | `IncidentProperties` |

### Lifecycle state machine

```text
                     ┌──────────────────────────────────────┐
                     │                                      │
                     ▼                                      │
   ┌──────────┐   PATCH /acknowledge   ┌──────────────┐    │
   │   OPEN   │ ──────────────────────► │ ACKNOWLEDGED │    │
   └──────────┘                         └──────────────┘    │
        │                                       │           │
        │                                       │           │
        │ PATCH /resolve                        │           │
        │ OR auto-resolve (app UP)              │           │
        │                                       │           │
        ▼                                       ▼           │
   ┌──────────┐                          PATCH /resolve     │
   │ RESOLVED │ ◄──────────────────────────────┘           │
   └──────────┘                                            │
        │                                                   │
        └─────────────(terminal, no outgoing)───────────────┘
```

- `OPEN → ACKNOWLEDGED → RESOLVED` : manual workflow
- `OPEN → RESOLVED` : direct resolve or auto-resolve on recovery
- `ACKNOWLEDGED → RESOLVED` : manual resolve or auto-resolve
- **`RESOLVED` is terminal** — no transition back

---

## 📁 Files created and modified

### Full tree of Phase 05

```text
src/main/java/com/opslens/api/incident/
├── entity/
│   ├── Incident.java                        (new)
│   ├── IncidentType.java                    (new — enum)
│   ├── IncidentSeverity.java                (new — enum)
│   └── IncidentStatus.java                  (new — enum)
├── repository/
│   └── IncidentRepository.java              (new)
├── config/
│   ├── IncidentProperties.java              (new — @ConfigurationProperties)
│   └── IncidentConfig.java                  (new — @EnableConfigurationProperties)
├── service/
│   ├── IncidentDetector.java                (new — auto detection/resolution)
│   └── IncidentService.java                 (new — CRUD + manual actions)
├── dto/
│   └── IncidentResponse.java                (new)
└── controller/
    ├── IncidentController.java              (new — /api/v1/incidents)
    └── ApplicationIncidentController.java   (new — /api/v1/applications/{id}/incidents)

src/main/java/com/opslens/api/monitoring/service/
└── HealthCheckPersister.java                (modified — call IncidentDetector)

src/main/java/com/opslens/api/common/exception/
└── GlobalExceptionHandler.java              (modified — +1 handler for IllegalStateException)

src/main/resources/application.properties     (modified — incident threshold)
src/test/resources/application-test.properties (no change — incidents enabled in tests)

src/test/java/com/opslens/api/incident/
├── service/
│   └── IncidentDetectorTest.java            (new — 6 Mockito unit tests)
└── controller/
    └── IncidentControllerIntegrationTest.java (new — 6 MockMvc + WireMock tests)
```

---

## 🧩 1. Enums

### `IncidentType`

```java
package com.opslens.api.incident.entity;

public enum IncidentType {
    DOWNTIME,        // connection refused, DNS failure
    TIMEOUT,         // read/connect timeout
    HTTP_ERROR,      // non-2xx response
    SLOW_RESPONSE    // response time above threshold (future)
}
```

### `IncidentSeverity`

```java
package com.opslens.api.incident.entity;

public enum IncidentSeverity {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL
}
```

### `IncidentStatus`

```java
package com.opslens.api.incident.entity;

public enum IncidentStatus {
    OPEN,
    ACKNOWLEDGED,
    RESOLVED
}
```

### Explanation

| Enum | Purpose |
|---|---|
| `IncidentType` | Classifies **what** went wrong (server unreachable vs HTTP 500 vs timeout) |
| `IncidentSeverity` | Business priority for triage |
| `IncidentStatus` | Lifecycle state machine |

> 💡 **Why enums and not strings?** Enums are **compile-time safe**, IDE-autocompletable, and prevent typos. Strings would let `"OPENN"` slip into the database.

---

## 🗃️ 2. Entity `Incident`

`src/main/java/com/opslens/api/incident/entity/Incident.java`

```java
package com.opslens.api.incident.entity;

import com.opslens.api.application.entity.MonitoredApplication;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
    name = "incidents",
    indexes = {
        @Index(name = "idx_incident_app_status", columnList = "application_id, status"),
        @Index(name = "idx_incident_detected", columnList = "detected_at")
    }
)
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private MonitoredApplication application;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private IncidentType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IncidentSeverity severity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IncidentStatus status = IncidentStatus.OPEN;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(name = "detected_at", nullable = false, updatable = false)
    private Instant detectedAt = Instant.now();

    @Column(name = "acknowledged_at")
    private Instant acknowledgedAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    // getters / setters
}
```

### Design decisions

| Decision | Reason |
|---|---|
| `@Enumerated(STRING)` on all 3 enums | Readable in DB, resilient to enum reordering (`ORDINAL` is a classic trap) |
| Composite index `(application_id, status)` | **The** most frequent query: "open incidents for app X" |
| Index `(detected_at)` | Listing incidents ordered by `detectedAt DESC` (default list sort) |
| `updatable = false` on `detectedAt` | Creation time is immutable |
| `message` limited to 1000 chars | Enough for a stack trace excerpt, not too big for an index |
| `acknowledgedAt` / `resolvedAt` nullable | Set only when the transition happens |
| `@ManyToOne(LAZY)` | The app is loaded only when `getApplication().getName()` is called |

> ⚠️ **The composite index is crucial.** Every "open incidents for this app" query hits `(application_id, status)`. Without it, PostgreSQL would scan the entire `incidents` table.

---

## 🔍 3. Repository

`src/main/java/com/opslens/api/incident/repository/IncidentRepository.java`

```java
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
```

### Explanation

- **`findByApplicationIdAndStatusNot(appId, RESOLVED)`** — returns all **active** incidents (`OPEN` + `ACKNOWLEDGED`). Used for detection & resolution.
- **`findAllFiltered` vs `findAllFilteredByOwner`** — two queries: one for `ADMIN` (no ownership filter), one for `USER` (filtered by `owner_id`). Same pattern as `ApplicationService`.
- **JPQL with optional filters** — `:param IS NULL OR ...` works fine here because we have no string manipulation with `LOWER(CONCAT(...))`. Those issues from Phase 03 (with `search`) do not apply to `Long` and enum parameters.
- **`countByStatus`** — for future admin stats.

---

## ⚙️ 4. Configuration `IncidentProperties`

`src/main/java/com/opslens/api/incident/config/IncidentProperties.java`

```java
@ConfigurationProperties(prefix = "opslens.incidents")
public class IncidentProperties {

    private int failureThreshold = 3;

    public int getFailureThreshold() { return failureThreshold; }
    public void setFailureThreshold(int failureThreshold) { this.failureThreshold = failureThreshold; }
}
```

### `IncidentConfig`

```java
@Configuration
@EnableConfigurationProperties(IncidentProperties.class)
public class IncidentConfig {
}
```

### `application.properties` addition

```properties
# ===== Incidents =====
opslens.incidents.failure-threshold=3
```

### Explanation

- **`@ConfigurationProperties`** binds `opslens.incidents.failure-threshold` → `failureThreshold` (type-safe, fails fast on typos)
- **`IncidentConfig`** activates the binding — without it, `IncidentProperties` is not a Spring bean and injection fails
- Threshold `3` = number of consecutive DOWN checks before an incident is created

> 💡 **Why configurable?** Different environments may want different thresholds. Staging might use `5` (more lenient, tolerant to transient hiccups), production `3`, and tests `1` or `3`. Config-driven avoids hardcoded magic numbers.

---

## 🧠 5. `IncidentDetector` — automatic detection

`src/main/java/com/opslens/api/incident/service/IncidentDetector.java`

```java
@Service
public class IncidentDetector {

    private static final Logger log = LoggerFactory.getLogger(IncidentDetector.class);

    private final IncidentRepository incidentRepository;
    private final IncidentProperties properties;

    public IncidentDetector(IncidentRepository incidentRepository,
                            IncidentProperties properties) {
        this.incidentRepository = incidentRepository;
        this.properties = properties;
    }

    @Transactional
    public void evaluate(MonitoredApplication app, HttpCheckOutcome outcome) {
        if (outcome.status() == HealthStatus.DOWN) {
            evaluateDown(app, outcome);
        } else if (outcome.status() == HealthStatus.UP) {
            evaluateUp(app);
        }
    }

    private void evaluateDown(MonitoredApplication app, HttpCheckOutcome outcome) {
        if (app.getConsecutiveFailures() < properties.getFailureThreshold()) {
            return;
        }

        List<Incident> active = incidentRepository
            .findByApplicationIdAndStatusNot(app.getId(), IncidentStatus.RESOLVED);

        if (!active.isEmpty()) {
            return; // already tracked
        }

        IncidentType type = determineType(outcome);
        IncidentSeverity severity = determineSeverity(outcome, type);

        Incident incident = new Incident();
        incident.setApplication(app);
        incident.setType(type);
        incident.setSeverity(severity);
        incident.setStatus(IncidentStatus.OPEN);
        incident.setMessage(buildMessage(outcome));

        incidentRepository.save(incident);

        log.info("Incident created: appId={} name='{}' type={} severity={}",
            app.getId(), app.getName(), type, severity);
    }

    private void evaluateUp(MonitoredApplication app) {
        List<Incident> active = incidentRepository
            .findByApplicationIdAndStatusNot(app.getId(), IncidentStatus.RESOLVED);

        if (active.isEmpty()) {
            return;
        }

        Instant now = Instant.now();
        for (Incident incident : active) {
            incident.setStatus(IncidentStatus.RESOLVED);
            incident.setResolvedAt(now);
            incidentRepository.save(incident);
        }

        log.info("Resolved {} incident(s) for appId={} name='{}'",
            active.size(), app.getId(), app.getName());
    }

    private IncidentType determineType(HttpCheckOutcome outcome) {
        if (outcome.httpStatus() == null) {
            String err = outcome.errorMessage() == null
                ? "" : outcome.errorMessage().toLowerCase();
            if (err.contains("timed out") || err.contains("timeout")) {
                return IncidentType.TIMEOUT;
            }
            return IncidentType.DOWNTIME;
        }
        return IncidentType.HTTP_ERROR;
    }

    private IncidentSeverity determineSeverity(HttpCheckOutcome outcome, IncidentType type) {
        return switch (type) {
            case TIMEOUT -> IncidentSeverity.HIGH;
            case DOWNTIME -> IncidentSeverity.HIGH;
            case HTTP_ERROR -> outcome.httpStatus() != null && outcome.httpStatus() >= 500
                ? IncidentSeverity.HIGH
                : IncidentSeverity.MEDIUM;
            case SLOW_RESPONSE -> IncidentSeverity.LOW;
        };
    }

    private String buildMessage(HttpCheckOutcome outcome) {
        if (outcome.errorMessage() != null && !outcome.errorMessage().isBlank()) {
            return truncate(outcome.errorMessage());
        }
        if (outcome.httpStatus() != null) {
            return "HTTP " + outcome.httpStatus() + " returned";
        }
        return "Application is unreachable";
    }

    private String truncate(String msg) {
        return msg.length() > 1000 ? msg.substring(0, 1000) : msg;
    }
}
```

### Flow table

| Situation | Action |
|---|---|
| `DOWN` & `consecutiveFailures < threshold` | Do nothing (below threshold) |
| `DOWN` & `consecutiveFailures >= threshold` & no active incident | Create `OPEN` incident |
| `DOWN` & `consecutiveFailures >= threshold` & active incident exists | Do nothing (already tracked) |
| `UP` & active incident exists | Mark all active as `RESOLVED` with `resolvedAt = now` |
| `UP` & no active incident | Do nothing |

### Severity mapping

| Type | Condition | Severity |
|---|---|---|
| `TIMEOUT` | Read/connect timeout | `HIGH` |
| `DOWNTIME` | Connection refused, DNS error | `HIGH` |
| `HTTP_ERROR` | 5xx | `HIGH` |
| `HTTP_ERROR` | 4xx | `MEDIUM` |
| `SLOW_RESPONSE` | (future) | `LOW` |

### Design notes

| Decision | Reason |
|---|---|
| **Threshold** prevents false positives | A single failed check can be a transient network hiccup. 3 consecutive = real issue. |
| **No duplicate incident** | If an `OPEN` incident already exists, don't create another. Check with `findByApplicationIdAndStatusNot(RESOLVED)` before creating. |
| **Auto-resolve on UP** | When the app recovers, resolve **all** active incidents (the app might have both an `OPEN` and an `ACKNOWLEDGED` incident). |
| **`buildMessage` fallback** | If `errorMessage` is null, fall back to `"HTTP 500 returned"` or `"Application is unreachable"`. |
| **`determineType` by error string** | When `httpStatus == null` (no response), inspect the error message for `"timeout"` to distinguish `TIMEOUT` from `DOWNTIME`. |

> 💡 **Why no `CRITICAL`?** We could escalate to `CRITICAL` if `consecutiveFailures >= 10`. That's a nice future enhancement. For now `HIGH` is the ceiling.

---

## 🔗 6. Modification of `HealthCheckPersister`

The health check persister now calls `IncidentDetector.evaluate` **after** updating the app state:

```java
@Service
public class HealthCheckPersister {

    private static final Logger log = LoggerFactory.getLogger(HealthCheckPersister.class);

    private final MonitoredApplicationRepository applicationRepository;
    private final HealthCheckResultRepository resultRepository;
    private final IncidentDetector incidentDetector;

    // constructor...

    @Transactional
    public HealthCheckResult persist(Long applicationId, HttpCheckOutcome outcome) {
        // ... update app, save result ...

        // Incident detection — wrapped so a detection failure doesn't lose the check
        try {
            incidentDetector.evaluate(app, outcome);
        } catch (Exception e) {
            log.warn("Incident detection failed for appId={}: {}",
                app.getId(), e.getMessage());
        }

        return result;
    }
}
```

### Design decisions

| Decision | Reason |
|---|---|
| **Call AFTER `app.setConsecutiveFailures(...)`** | `evaluate` reads `app.getConsecutiveFailures()` to decide. Must be updated first. |
| **Try/catch around `evaluate`** | If detection throws (bug, DB error), the health check **still commits**. Without try/catch, the whole transaction rolls back and the check is lost. |
| **Same `@Transactional`** | `evaluate` joins the persister's transaction. If both succeed, both commit. If `evaluate` is rolled back, the outer transaction commits only the check. |
| **`log.warn` (not `log.error`)** | Detection failure is a **secondary** problem — the primary check succeeded. `WARN` conveys "should look at it" without failing the request. |

> ⚠️ **Why not `@Transactional(REQUIRES_NEW)` on `evaluate`?** Because we want **atomicity**: the check and the incident should commit together. A `REQUIRES_NEW` would let the incident commit even if the outer check rolls back — inconsistent state.

---

## 📦 7. `IncidentService` — CRUD + manual actions

`src/main/java/com/opslens/api/incident/service/IncidentService.java`

```java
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
```

### Design decisions

| Decision | Reason |
|---|---|
| **`findAccessibleIncident`** centralizes ownership check | DRY across `getById`, `acknowledge`, `resolve` |
| **Idempotent `acknowledge` / `resolve`** | Calling them twice is a **no-op**, not an error. **Better UX** for retried UI calls. |
| **`IllegalStateException` on invalid transition** | Mapped to **409 Conflict** by the new exception handler |
| **`listByApplication` filters by `applicationId`** even for ADMIN | Correct behavior: "list incidents of this app" |

### New handler in `GlobalExceptionHandler`

```java
@ExceptionHandler(IllegalStateException.class)
@ResponseStatus(HttpStatus.CONFLICT)
public ApiError handleIllegalState(IllegalStateException ex) {
    return new ApiError("INVALID_STATE", ex.getMessage(), Instant.now());
}
```

> 💡 **Why 409 and not 400?** `409 Conflict` signals "the request is valid but conflicts with the current state of the resource". Acknowledge on a RESOLVED incident is not a malformed request — it's a state conflict. `400` would mean malformed input.

---

## 📦 8. DTO `IncidentResponse`

```java
public record IncidentResponse(
    Long id,
    Long applicationId,
    String applicationName,
    IncidentType type,
    IncidentSeverity severity,
    IncidentStatus status,
    String message,
    Instant detectedAt,
    Instant acknowledgedAt,
    Instant resolvedAt
) {}
```

**Design**: exposes `applicationId` and `applicationName` (denormalized for readability), but **not** the full `MonitoredApplication` object. The frontend gets what it needs without extra requests.

---

## 🎯 9. Controllers

### `IncidentController`

`src/main/java/com/opslens/api/incident/controller/IncidentController.java`

```java
@RestController
@RequestMapping("/api/v1/incidents")
public class IncidentController {

    private final IncidentService incidentService;

    public IncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @GetMapping
    public PageResponse<IncidentResponse> list(
            @PageableDefault(size = 20, sort = "detectedAt", direction = Sort.Direction.DESC)
            Pageable pageable,
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) IncidentSeverity severity,
            @RequestParam(required = false) Long applicationId) {
        return incidentService.list(pageable, status, severity, applicationId);
    }

    @GetMapping("/{id}")
    public IncidentResponse getById(@PathVariable Long id) {
        return incidentService.getById(id);
    }

    @PatchMapping("/{id}/acknowledge")
    public IncidentResponse acknowledge(@PathVariable Long id) {
        return incidentService.acknowledge(id);
    }

    @PatchMapping("/{id}/resolve")
    public IncidentResponse resolve(@PathVariable Long id) {
        return incidentService.resolve(id);
    }
}
```

### `ApplicationIncidentController`

```java
@RestController
@RequestMapping("/api/v1/applications/{id}/incidents")
public class ApplicationIncidentController {

    private final IncidentService incidentService;

    public ApplicationIncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @GetMapping
    public PageResponse<IncidentResponse> list(
            @PathVariable Long id,
            @PageableDefault(size = 20, sort = "detectedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return incidentService.listByApplication(id, pageable);
    }
}
```

### Endpoints

| Method | URL | Auth | Role | Success | Body in | Body out |
|---|---|---|---|---|---|---|
| `GET` | `/api/v1/incidents` | ✅ | USER (own) or ADMIN (all) | 200 | — | `PageResponse<IncidentResponse>` |
| `GET` | `/api/v1/incidents/{id}` | ✅ | owner or ADMIN | 200 | — | `IncidentResponse` |
| `PATCH` | `/api/v1/incidents/{id}/acknowledge` | ✅ | owner or ADMIN | 200 | — | `IncidentResponse` |
| `PATCH` | `/api/v1/incidents/{id}/resolve` | ✅ | owner or ADMIN | 200 | — | `IncidentResponse` |
| `GET` | `/api/v1/applications/{id}/incidents` | ✅ | owner or ADMIN | 200 | — | `PageResponse<IncidentResponse>` |

### Query parameters (list)

| Param | Type | Default | Example |
|---|---|---|---|
| `page` | int | 0 | `?page=0` |
| `size` | int | 20 | `?size=50` |
| `sort` | string | `detectedAt,DESC` | `?sort=severity,asc` |
| `status` | `IncidentStatus` | — | `?status=OPEN` |
| `severity` | `IncidentSeverity` | — | `?severity=HIGH` |
| `applicationId` | Long | — | `?applicationId=1` |

### 📥 Example — Create an incident (via health checks)

```bash
# Create app pointing to failing URL
BAD_ID=$(curl -s -X POST http://localhost:8080/api/v1/applications \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"Incident Test API","healthUrl":"https://httpstat.us/500"}' \
  | jq -r '.id')

# Trigger 3 DOWN checks
for i in 1 2 3; do
  curl -s -X POST -H "Authorization: Bearer $TOKEN" \
    http://localhost:8080/api/v1/applications/$BAD_ID/health/check > /dev/null
done
```

### 📥 Example — List incidents

```bash
curl -s -H "Authorization: Bearer $TOKEN" \
  "http://localhost:8080/api/v1/incidents?applicationId=$BAD_ID" | jq
```

**Response `200 OK`**:

```json
{
  "content": [
    {
      "id": 1,
      "applicationId": 1,
      "applicationName": "Incident Test API",
      "type": "HTTP_ERROR",
      "severity": "HIGH",
      "status": "OPEN",
      "message": "Server Error",
      "detectedAt": "2026-12-21T21:30:00Z",
      "acknowledgedAt": null,
      "resolvedAt": null
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

### 📥 Example — Acknowledge

```bash
curl -X PATCH -H "Authorization: Bearer $TOKEN" \
  http://localhost:8080/api/v1/incidents/1/acknowledge | jq
```

**Response `200 OK`**:

```json
{
  "id": 1,
  "status": "ACKNOWLEDGED",
  "acknowledgedAt": "2026-12-21T21:35:00Z"
}
```

### 📥 Example — Conflict on invalid transition

```bash
curl -i -X PATCH -H "Authorization: Bearer $TOKEN" \
  http://localhost:8080/api/v1/incidents/1/acknowledge
```

**Response `409 Conflict`** (when incident is RESOLVED):

```json
{
  "code": "INVALID_STATE",
  "message": "Cannot acknowledge a RESOLVED incident",
  "timestamp": "..."
}
```

---

## 🧪 10. Tests

### 10.1 Unit test — `IncidentDetectorTest` (6 tests)

`src/test/java/com/opslens/api/incident/service/IncidentDetectorTest.java`

Tests cover the detector logic in isolation with Mockito:

- `evaluate_down_belowThreshold_doesNothing`
- `evaluate_down_atThresholdNoExistingIncident_createsOpenIncident`
- `evaluate_down_atThresholdWithActiveIncident_doesNotCreateAnother`
- `evaluate_down_timeout_createsTimeoutIncident`
- `evaluate_up_resolvesActiveIncident`
- `evaluate_up_noActiveIncident_doesNothing`

### 10.2 Integration test — `IncidentControllerIntegrationTest` (6 tests)

`src/test/java/com/opslens/api/incident/controller/IncidentControllerIntegrationTest.java`

Tests the full flow with `@SpringBootTest`, `MockMvc`, and `WireMock`:

- `threeConsecutiveFailures_createsIncident`
- `recovery_resolvesOpenIncident`
- `acknowledge_transitionsOpenToAcknowledged`
- `resolve_transitionsAcknowledgedToResolved`
- `acknowledgeResolvedIncident_returns409`
- `listByApplication_returnsOnlyThatAppsIncidents`

### 10.3 Running tests

```bash
cd ~/Projects/OpsLensAI/backend/opslens-api
./mvnw clean test
```

### Expected

```text
Tests run: 30, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

### Breakdown

| Test class | Tests | Status |
|---|---|---|
| `OpslensApiApplicationTests` | 1 | ✅ |
| `ApplicationServiceTest` | 6 | ✅ |
| `ApplicationControllerIntegrationTest` | 4 | ✅ |
| `HealthCheckServiceTest` | 1 | ✅ |
| `HealthControllerIntegrationTest` | 6 | ✅ |
| `IncidentDetectorTest` | 6 | ✅ (new) |
| `IncidentControllerIntegrationTest` | 6 | ✅ (new) |
| **Total** | **30** | **✅** |

---

## 🐛 11. Bugs fixed during Phase 05

### Bug 1 — `log cannot be resolved` in `HealthCheckPersister`

**Symptom**: compilation error `log cannot be resolved`.

**Cause**: `log.warn(...)` was used in the `catch` block but no `Logger` field was declared.

**Fix**: Added the standard SLF4J logger:

```java
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

private static final Logger log = LoggerFactory.getLogger(HealthCheckPersister.class);
```

**Lesson**: Always declare a `Logger` in classes that log. `System.out.println` is never acceptable in production code — it lacks levels, timestamps, and MDC context.

---

### Bug 2 — `UnnecessaryStubbingException` in `IncidentDetectorTest`

**Symptom**: two UP tests fail with:

```text
UnnecessaryStubbingException:
  1. -> at IncidentDetectorTest.setUp(IncidentDetectorTest.java:39)
```

**Cause**: `setUp()` stubbed `properties.getFailureThreshold()` for **all** tests. But the UP tests (`evaluate_up_*`) never call `evaluateDown()`, so they never invoke `properties.getFailureThreshold()`. Mockito's strict mode flags this.

**Fix**: moved the stub into the four DOWN tests only.

```java
// Before: in setUp(), applied to all tests
@BeforeEach
void setUp() {
    ...
    when(properties.getFailureThreshold()).thenReturn(3);   // ← causes failure in UP tests
}

// After: in setUp() no stub
@BeforeEach
void setUp() { ... }

// In each DOWN test:
@Test
void evaluate_down_belowThreshold_doesNothing() {
    when(properties.getFailureThreshold()).thenReturn(3);
    ...
}
```

**Lesson**: Mockito's `STRICT_STUBS` mode (default in `MockitoExtension`) fails on unused stubs to catch **dead test code**. Stubs belong in the test that uses them, not in `setUp()` unless every test needs them.

**Alternative**: use `lenient().when(...)` — disables strictness for that stub. Not recommended as a habit; moving the stub is cleaner.

---

## 📚 12. Concepts to remember (interview)

| Concept | Where |
|---|---|
| **State machine** (OPEN → ACKNOWLEDGED → RESOLVED) | §1, §7 |
| **Idempotent** acknowledge/resolve | §7 |
| **Auto-detection** based on threshold | §5 |
| **Auto-resolution** on recovery | §5 |
| **Threshold as `@ConfigurationProperties`** | §4 |
| **Transactional** health check + detection | §6 |
| **Try/catch** around detection (don't lose check) | §6 |
| **Composite index** `(application_id, status)` | §2 |
| **Enum severity mapping** based on type | §5 |
| **Ownership** inherited from app | §7 |
| **JPQL optional filters** with Long/Enum (safe) | §3 |
| **`@ExceptionHandler(IllegalStateException)`** → 409 | §7 |
| **List endpoint** with `Pageable` + sort | §9 |
| **PATCH** for state transitions | §9 |
| **SLF4J logger** (`LoggerFactory.getLogger`) | §11 Bug 1 |
| **Mockito strict mode** (`UnnecessaryStubbingException`) | §11 Bug 2 |
| **Stub per test** vs stub in `setUp()` | §11 Bug 2 |

---

## ✅ 13. End-of-phase checklist

- [ ] `./mvnw spring-boot:run` starts without error
- [ ] Table `incidents` created with 2 indexes
- [ ] `IncidentProperties` bound (`opslens.incidents.failure-threshold=3`)
- [ ] 3 DOWN checks → 1 incident `OPEN` created
- [ ] Check UP after incident → incident `RESOLVED` with `resolvedAt`
- [ ] `PATCH /incidents/{id}/acknowledge` → `ACKNOWLEDGED` + `acknowledgedAt`
- [ ] `PATCH /incidents/{id}/resolve` → `RESOLVED` + `resolvedAt`
- [ ] Acknowledge on RESOLVED → 409 `INVALID_STATE`
- [ ] `GET /incidents?status=OPEN` filters correctly
- [ ] `GET /incidents?severity=HIGH` filters correctly
- [ ] `GET /incidents?applicationId=X` filters correctly
- [ ] `GET /applications/{id}/incidents` → only this app
- [ ] USER cannot see incidents of other users → 403
- [ ] ADMIN sees all incidents
- [ ] No duplicate incident when app stays DOWN
- [ ] `./mvnw clean test` → **30 tests** pass
- [ ] Commit: `feat(phase-05): incident detection and lifecycle management`

---

## 🎯 14. Results

### Manual HTTP tests

| # | Test | Status |
|---|---|---|
| 1 | 3 DOWN checks → incident created | ✅ |
| 2 | Acknowledge → ACKNOWLEDGED | ✅ |
| 3 | Resolve → RESOLVED | ✅ |
| 4 | Auto-resolve on UP | ✅ |
| 5 | Acknowledge RESOLVED → 409 | ✅ |
| 6 | Filters (status, severity, applicationId) | ✅ |
| 7 | `/applications/{id}/incidents` | ✅ |
| 8 | Ownership 403 | ✅ |
| 9 | No duplicate incident | ✅ |

### Maven tests

```text
Tests run: 30, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

---

## 🚀 15. What comes next — Phase 06

**Frontend React + TypeScript**:

1. Setup Vite + React + TS + Tailwind
2. Auth pages (Login, Register) + JWT context + axios interceptor
3. Protected routes
4. Dashboard with KPIs (apps monitored, UP/DOWN, open incidents, avg uptime)
5. Applications page (CRUD + toggle active)
6. Application detail page (health + history + "check now" button + incidents)
7. Incidents page (list + filters + acknowledge/resolve buttons)
8. Reusable components (Button, Card, Table, Modal, Badge, Spinner)

---

## 📋 16. Useful commands

### Start the backend

```bash
cd ~/Projects/OpsLensAI/backend/opslens-api
./mvnw spring-boot:run
```

### Run tests

```bash
./mvnw clean test
```

### Kill a process on port 8080

```bash
sudo lsof -i :8080
kill <PID>
# or
sudo fuser -k 8080/tcp
```

### Verify the DB

```bash
docker exec -it opslens-postgres psql -U opslens -d opslens

\dt
SELECT id, application_id, type, severity, status,
       detected_at, acknowledged_at, resolved_at
FROM incidents
ORDER BY detected_at DESC;

SELECT application_id, status, COUNT(*)
FROM incidents
GROUP BY application_id, status;
```

