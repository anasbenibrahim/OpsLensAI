# 📘 OpsLens AI — Phase 04 Documentation

## Automatic Health Monitoring

---

## 🎯 Objective of the phase

Automatically poll the `healthUrl` of active applications, record a **history of checks**, compute an **aggregated status** (UP / DOWN + 24h uptime), and expose endpoints to inspect the current health in real time.

The system must:

- Run periodically without blocking the request threads
- Never hold a DB connection during an HTTP call
- Handle timeouts, DNS failures, and non-2xx responses gracefully
- Preserve ownership rules (a `USER` only sees the health of their own apps)
- Provide a clear, paginated history for a dashboard

---

## 🗺️ Architecture overview

```text
                 ┌──────────────────────────────────┐
                 │   HealthCheckScheduler           │
                 │   @Scheduled(fixedDelay = 60s)   │
                 └──────────────┬───────────────────┘
                                │ for each active app
                                ▼
                     ┌──────────────────────┐
                     │   TaskExecutor       │
                     │   healthCheckExecutor│
                     └──────────┬───────────┘
                                │
                                ▼
                     ┌──────────────────────┐
                     │  HealthCheckService  │
                     │  ─ HTTP GET healthUrl│
                     │  ─ measure duration  │
                     │  ─ classify UP/DOWN  │
                     └──────────┬───────────┘
                                │
                                ▼
                     ┌──────────────────────┐
                     │ HealthCheckPersister │  @Transactional
                     │  ─ INSERT result     │
                     │  ─ UPDATE app state  │
                     └──────────┬───────────┘
                                │
                                ▼
                              DB
                     ┌──────────────────────┐
                     │ health_check_results │
                     │ monitored_applications│
                     └──────────────────────┘

   GET  /applications/{id}/health          ──► ApplicationHealthResponse
   GET  /applications/{id}/health/history  ──► PageResponse<HealthCheckResultResponse>
   POST /applications/{id}/health/check    ──► HealthCheckResultResponse (sync)
```

### Business rules enforced

| Rule | Where |
|---|---|
| Only `active = true` applications are monitored | `HealthCheckScheduler` |
| Each check = one row in `health_check_results` | `HealthCheckPersister` |
| `MonitoredApplication.lastStatus` / `lastCheckAt` updated | `HealthCheckPersister` |
| `consecutiveFailures` incremented on DOWN, **reset to 0 on UP** | `HealthCheckPersister` |
| 24h uptime = `upChecks / totalChecks × 100` | `ApplicationHealthService` |
| A `USER` only sees health of **their own** apps | `ApplicationHealthService.findOwnedApplication` |
| HTTP timeout bounded by `connect-timeout-ms` / `read-timeout-ms` | `RestClientConfig` |

---

## 📁 Files created and modified

### Full tree of Phase 04

```text
src/main/java/com/opslens/api/monitoring/
├── entity/
│   ├── HealthStatus.java                       (new)
│   └── HealthCheckResult.java                  (new)
├── repository/
│   └── HealthCheckResultRepository.java        (new)
├── service/
│   ├── HealthCheckService.java                 (new)
│   ├── HealthCheckPersister.java               (new)
│   ├── ApplicationHealthService.java           (new)
│   └── HttpHealthChecker.java                  (new)
├── config/
│   ├── RestClientConfig.java                   (new)
│   ├── AsyncConfig.java                        (new)
│   ├── MonitoringConfig.java                   (new)
│   └── MonitoringProperties.java               (new)
├── scheduler/
│   └── HealthCheckScheduler.java               (new)
├── dto/
│   ├── ApplicationHealthResponse.java          (new)
│   ├── HealthCheckResultResponse.java          (new)
│   └── HttpCheckOutcome.java                   (new)
└── controller/
    └── ApplicationHealthController.java        (new — renamed from HealthController)

src/main/java/com/opslens/api/application/
├── entity/MonitoredApplication.java            (modified — 3 fields added)
└── repository/MonitoredApplicationRepository.java (modified — 3 methods added)

src/main/java/com/opslens/api/config/
├── MonitoringHealthIndicator.java              (new — Actuator)
└── SchedulingConfig.java                       (new — @EnableScheduling)

src/test/java/com/opslens/api/monitoring/
├── service/
│   └── HealthCheckServiceTest.java             (new — Mockito)
└── controller/
    └── HealthControllerIntegrationTest.java    (new — WireMock + MockMvc)

src/test/resources/
└── application-test.properties                 (modified — monitoring disabled)

pom.xml                                         (modified — restclient + wiremock)
```

---

## 🧩 1. Maven configuration (`pom.xml`)

### Dependencies added

```xml
<!-- Auto-configures RestClient.Builder (Spring Boot 4 modularization) -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-restclient</artifactId>
</dependency>

<!-- HTTP mock server for tests -->
<dependency>
    <groupId>org.wiremock</groupId>
    <artifactId>wiremock-standalone</artifactId>
    <version>3.9.1</version>
    <scope>test</scope>
</dependency>
```

### Why

| Dependency | Role |
|---|---|
| `spring-boot-starter-restclient` | Brings `RestClientAutoConfiguration` which registers `RestClient.Builder`. **Required** in Spring Boot 4 — `spring-boot-starter-webmvc` alone does **not** provide this bean. |
| `wiremock-standalone` | In-memory HTTP server to simulate external endpoints in tests (200, 500, timeouts) |

> ⚠️ **Spring Boot 4 change**: `RestClient.Builder` was moved out of the web starter into `spring-boot-starter-restclient`. Without it, `RestClientConfig.healthRestClient(RestClient.Builder, ...)` fails at startup with `No qualifying bean of type RestClient$Builder`.

---

## ⚙️ 2. Application configuration

### `src/main/resources/application.properties`

```properties
# ===== Monitoring =====
opslens.monitoring.enabled=true
opslens.monitoring.interval-ms=60000
opslens.monitoring.connect-timeout-ms=3000
opslens.monitoring.read-timeout-ms=5000
```

### `src/test/resources/application-test.properties` (additions)

```properties
opslens.monitoring.enabled=false
```

### Property reference

| Property | Role |
|---|---|
| `enabled` | Kill switch. `false` in tests to avoid real HTTP calls during context startup |
| `interval-ms` | Scheduler frequency (`fixedDelay`) |
| `connect-timeout-ms` | Max time to establish the TCP connection |
| `read-timeout-ms` | Max time to read the response after connection |

> ⚠️ **Never leave `enabled=true` in tests** — the scheduler would fire real HTTP calls every context load, flooding logs and potentially failing on unreachable URLs.

---

## 🗃️ 3. Entities

### 3.1 `HealthStatus`

```java
public enum HealthStatus {
    UP,
    DOWN,
    UNKNOWN
}
```

- `UP` — last check returned 2xx
- `DOWN` — last check failed (timeout, 4xx, 5xx, connection refused, DNS error)
- `UNKNOWN` — no check performed yet (fresh app)

> 💡 **Why three states instead of two?** A freshly created app has never been checked. `UNKNOWN` avoids lying with `UP` by default. Prometheus dashboards use the same convention.

### 3.2 `HealthCheckResult`

```java
@Entity
@Table(
    name = "health_check_results",
    indexes = {
        @Index(name = "idx_hcr_app_checked", columnList = "application_id, checked_at")
    }
)
public class HealthCheckResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private MonitoredApplication application;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private HealthStatus status;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "response_time_ms")
    private Long responseTimeMs;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "checked_at", nullable = false, updatable = false)
    private Instant checkedAt = Instant.now();
}
```

### Design decisions

| Decision | Reason |
|---|---|
| `@Enumerated(EnumType.STRING)` | Stores `UP`/`DOWN` as text. **Readable in DB**, resilient to enum reordering. `ORDINAL` is a classic trap. |
| Composite index `(application_id, checked_at)` | Uptime queries filter by `application_id` and `checked_at >= since`. **One index scan** instead of two. |
| `updatable = false` on `checkedAt` | A check result is never modified after insert |
| `errorMessage` limited to 1000 chars | Enough for a stack trace message, not too much for an index |
| `@ManyToOne(LAZY)` | The app is not loaded for each result read |

### 3.3 `MonitoredApplication` additions

Three fields added to the existing entity:

```java
@Enumerated(EnumType.STRING)
@Column(name = "last_status", length = 20, nullable = false)
private HealthStatus lastStatus = HealthStatus.UNKNOWN;

@Column(name = "last_check_at")
private Instant lastCheckAt;

@Column(name = "consecutive_failures", nullable = false)
private int consecutiveFailures = 0;
```

### Why denormalize

| Field | Usage |
|---|---|
| `lastStatus` | Fast reads on dashboards without `SELECT MAX(checked_at)` |
| `lastCheckAt` | "Last seen" indicator in UI |
| `consecutiveFailures` | Alert threshold (future Phase 09). `>= 3` = confirmed DOWN, avoids false positives on transient errors |

**Pattern**: write-heavy (checks) → append-only `health_check_results`. Read-heavy (dashboards) → direct read of `lastStatus`. **Deliberate denormalization**.

---

## 🔍 4. Repositories

### `HealthCheckResultRepository`

```java
public interface HealthCheckResultRepository
        extends JpaRepository<HealthCheckResult, Long> {

    Page<HealthCheckResult> findByApplicationIdOrderByCheckedAtDesc(
        Long applicationId, Pageable pageable);

    long countByApplicationIdAndCheckedAtAfter(Long applicationId, Instant since);

    long countByApplicationIdAndStatusAndCheckedAtAfter(
        Long applicationId, HealthStatus status, Instant since);

    long countByApplicationIdAndStatus(Long applicationId, HealthStatus status);
}
```

### `MonitoredApplicationRepository` additions

```java
List<MonitoredApplication> findByActiveTrue();

long countByLastStatus(HealthStatus status);

long countByActiveTrueAndLastStatus(HealthStatus status);
```

### Explanation

- `findByApplicationIdOrderByCheckedAtDesc` — paginated history, **most recent first**
- `countByApplicationIdAndCheckedAtAfter` — 24h uptime denominator
- `countByApplicationIdAndStatusAndCheckedAtAfter` — uptime numerator (`status = UP`)
- `findByActiveTrue` — the scheduler iterates only active apps
- `countByLastStatus` / `countByActiveTrueAndLastStatus` — used by the Actuator indicator

All methods are **Spring Data query derivation** — no JPQL needed. The generated SQL is typed at compile time.

---

## ⚙️ 5. `MonitoringProperties` — typed configuration

```java
@ConfigurationProperties(prefix = "opslens.monitoring")
public class MonitoringProperties {

    private boolean enabled = true;
    private long intervalMs = 60000;
    private long connectTimeoutMs = 3000;
    private long readTimeoutMs = 5000;

    // getters / setters
}
```

### `MonitoringConfig`

```java
@Configuration
@EnableConfigurationProperties(MonitoringProperties.class)
public class MonitoringConfig {
}
```

### Explanation

- `@ConfigurationProperties` binds properties automatically to fields — **type-safe**, fails fast on typos
- `MonitoringConfig` **activates** the binding. Without it, `MonitoringProperties` is a plain POJO and cannot be injected
- Alternative: add `@ConfigurationPropertiesScan` on `OpslensApiApplication` (does the same job)

> ⚠️ If you forget `MonitoringConfig` (and have no `@ConfigurationPropertiesScan`), Spring will fail with `No qualifying bean of type MonitoringProperties` when wiring `RestClientConfig`.

---

## 🌐 6. `RestClientConfig` — HTTP client

```java
@Configuration
public class RestClientConfig {

    @Bean
    public RestClient healthRestClient(RestClient.Builder builder,
                                       MonitoringProperties props) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(props.getConnectTimeoutMs()));
        factory.setReadTimeout(Duration.ofMillis(props.getReadTimeoutMs()));

        return builder
            .requestFactory(factory)
            .build();
    }
}
```

### Explanation

- **`RestClient`** — modern Spring 6.1+ API (replaces `RestTemplate`), fluent and immutable
- **`SimpleClientHttpRequestFactory`** — default implementation on `HttpURLConnection`, sufficient for simple GETs
- **Timeouts** — without them, a hanging endpoint blocks a thread of the pool indefinitely. **Pitfall #1 in monitoring.**
- `RestClient.Builder` is **injected** by Spring Boot (auto-configured), and we derive a custom client with our timeouts

| | `RestTemplate` | `RestClient` | `WebClient` |
|---|---|---|---|
| Status | Legacy | Modern, blocking | Reactive (WebFlux) |
| Our choice | — | ✅ | — |

---

## 🧵 7. `AsyncConfig` — dedicated thread pool

```java
@Configuration
@EnableAsync
public class AsyncConfig {

    @Bean(name = "healthCheckExecutor")
    public TaskExecutor healthCheckExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("health-check-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
```

### Parameter rationale

| Parameter | Value | Reason |
|---|---|---|
| `corePoolSize` | 4 | Minimum 4 parallel checks |
| `maxPoolSize` | 8 | Burst up to 8 |
| `queueCapacity` | 100 | Max 100 pending checks → **fail-fast** if saturated |
| `threadNamePrefix` | `health-check-` | Readable logs (`[health-check-3]`) |
| `waitForTasksToCompleteOnShutdown` | true | Clean shutdown — does not cut in-flight checks |
| `awaitTerminationSeconds` | 30 | Max wait at shutdown |

> ⚠️ Without this pool, `@Async` would use the default `SimpleAsyncTaskExecutor` which creates **one thread per task** — memory explosion with many apps.

---

## 📦 8. `HttpCheckOutcome` — intermediate result

```java
public record HttpCheckOutcome(
    HealthStatus status,
    Integer httpStatus,
    long responseTimeMs,
    String errorMessage
) {}
```

**Design**: separates *performing the HTTP call* from *persisting the result*. Makes code testable and transactional cleanly.

---

## 🧠 9. `HttpHealthChecker` — wraps the HTTP call

```java
@Component
public class HttpHealthChecker {

    private final RestClient restClient;

    public HttpHealthChecker(RestClient healthRestClient) {
        this.restClient = healthRestClient;
    }

    public HttpCheckOutcome check(String url) {
        long start = System.currentTimeMillis();
        try {
            var response = restClient.get()
                .uri(url)
                .retrieve()
                .toBodilessEntity();

            long duration = System.currentTimeMillis() - start;
            boolean ok = response.getStatusCode().is2xxSuccessful();

            return new HttpCheckOutcome(
                ok ? HealthStatus.UP : HealthStatus.DOWN,
                response.getStatusCode().value(),
                duration,
                ok ? null : "Unexpected status " + response.getStatusCode().value()
            );
        } catch (RestClientResponseException e) {
            long duration = System.currentTimeMillis() - start;
            return new HttpCheckOutcome(
                HealthStatus.DOWN, e.getStatusCode().value(), duration, e.getStatusText());
        } catch (ResourceAccessException e) {
            long duration = System.currentTimeMillis() - start;
            return new HttpCheckOutcome(
                HealthStatus.DOWN, null, duration, e.getMessage());
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - start;
            return new HttpCheckOutcome(
                HealthStatus.DOWN, null, duration,
                e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }
}
```

### Exception mapping

| Exception | Cause | Resulting status |
|---|---|---|
| `RestClientResponseException` | 4xx / 5xx (server responded) | `DOWN` with `httpStatus` |
| `ResourceAccessException` | Timeout, DNS, connection refused | `DOWN` with `httpStatus = null` |
| `Exception` (catch-all) | Unexpected | `DOWN` with message |

> ⚠️ `.retrieve()` raises `HttpClientErrorException` (subclass of `RestClientResponseException`) on 4xx/5xx. We catch it so a failing app never crashes the scheduler.

---

## 💾 10. `HealthCheckPersister` — transactional persistence

```java
@Service
public class HealthCheckPersister {

    @Transactional
    public HealthCheckResult persist(Long applicationId, HttpCheckOutcome outcome) {
        MonitoredApplication app = applicationRepository.findById(applicationId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Application not found: " + applicationId));

        Instant now = Instant.now();

        app.setLastStatus(outcome.status());
        app.setLastCheckAt(now);
        if (outcome.status() == HealthStatus.UP) {
            app.setConsecutiveFailures(0);
        } else {
            app.setConsecutiveFailures(app.getConsecutiveFailures() + 1);
        }
        applicationRepository.save(app);

        HealthCheckResult result = new HealthCheckResult();
        result.setApplication(app);
        result.setStatus(outcome.status());
        result.setHttpStatus(outcome.httpStatus());
        result.setResponseTimeMs(outcome.responseTimeMs());
        result.setErrorMessage(truncate(outcome.errorMessage()));
        result.setCheckedAt(now);

        return resultRepository.save(result);
    }
}
```

### Why a separate service?

- **Short transaction**: `persist` is `@Transactional` and contains **only** DB operations. The HTTP call happened **before**, in `HealthCheckService`. The connection is held for milliseconds, not 5 seconds.
- If `@Transactional` were on a method that also performed the HTTP call, the DB connection would be **held for 5s** on each check → pool exhaustion with 20 apps.

---

## 🧭 11. `HealthCheckService` — orchestration

```java
@Service
public class HealthCheckService {

    public HealthCheckResult check(Long applicationId) {
        MonitoredApplication app = applicationRepository.findById(applicationId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Application not found: " + applicationId));

        HttpCheckOutcome outcome = httpChecker.check(app.getHealthUrl());

        return persister.persist(applicationId, outcome);
    }
}
```

### Design notes

- **No `@Async`** here — the scheduler handles async (see §12). Otherwise two async mechanisms would collide.
- **No `@Transactional`** here — see §10.
- **Easy to test**: mock `HttpHealthChecker` and `HealthCheckPersister`.

---

## ⏰ 12. `HealthCheckScheduler` — the trigger

```java
@Component
@ConditionalOnProperty(
    name = "opslens.monitoring.enabled",
    havingValue = "true",
    matchIfMissing = true)
public class HealthCheckScheduler {

    private static final Logger log = LoggerFactory.getLogger(HealthCheckScheduler.class);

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
```

### Explanation

| Element | Role |
|---|---|
| `@Scheduled(fixedDelayString = "${...}")` | **`fixedDelay`** = waits for completion before re-running → **no overlap**. `fixedRate` would start a new cycle every 60s even if the previous is still running. |
| `@ConditionalOnProperty` | Disables the bean if the property is `false` → useful in tests |
| `healthCheckExecutor.execute(...)` | **Non-blocking**: each check runs in a thread from the pool |
| `try/catch` **per app** | A crashing check **does not** affect the others |
| `log.warn` | Visibility in production (forwarded to ELK/Loki later) |

> ⚠️ **`fixedDelay` vs `fixedRate`**: `fixedDelay` = 60s **between end of one cycle and start of the next**; `fixedRate` = 60s **between cycle starts** (can overlap). **Always `fixedDelay` for monitoring** — a slow cycle of 70s would pile up executions otherwise.

> ⚠️ **`@Scheduled` + `@Async` on the same method does NOT work.** `@Scheduled` invokes through a proxy that is not async. Here we explicitly use `TaskExecutor.execute(...)` to parallelize. **This is the correct pattern** when running multiple tasks from a scheduler.

---

## 📦 13. Response DTOs

### `HealthCheckResultResponse`

```java
public record HealthCheckResultResponse(
    Long id,
    HealthStatus status,
    Integer httpStatus,
    Long responseTimeMs,
    String errorMessage,
    Instant checkedAt
) {}
```

### `ApplicationHealthResponse`

```java
public record ApplicationHealthResponse(
    Long applicationId,
    String applicationName,
    HealthStatus currentStatus,
    Instant lastCheckAt,
    Long lastResponseTimeMs,
    int consecutiveFailures,
    double uptime24h,
    long totalChecks24h,
    long upChecks24h
) {}
```

**Note**: `uptime24h` is a `double` percentage (`0.0` to `100.0`). If no checks in 24h → `0.0` and `totalChecks24h = 0` (frontend can display "N/A").

---

## 📊 14. `ApplicationHealthService` — aggregation

```java
@Service
public class ApplicationHealthService {

    @Transactional(readOnly = true)
    public ApplicationHealthResponse getHealth(Long applicationId) {
        MonitoredApplication app = findOwnedApplication(applicationId);

        Instant since = Instant.now().minus(24, ChronoUnit.HOURS);
        long total = resultRepository.countByApplicationIdAndCheckedAtAfter(applicationId, since);
        long up = resultRepository.countByApplicationIdAndStatusAndCheckedAtAfter(
            applicationId, HealthStatus.UP, since);
        double uptime = total == 0 ? 0.0 : (up * 100.0) / total;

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
            Math.round(uptime * 100.0) / 100.0,  // 2-decimal rounding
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
}
```

### Notes

- **`findOwnedApplication` reuses the ownership rule** — a `USER` cannot see the health of another user's app. **Defense in depth**: the rule applies to **all** endpoints.
- **24h window**: `Instant.now().minus(24, ChronoUnit.HOURS)`. Trivial to change to 1h, 7d, etc.
- **`Math.round(uptime * 100.0) / 100.0`**: rounds to 2 decimals (`99.53` instead of `99.5321543`).
- **`Pageable.ofSize(1)`**: fetches **only** the last check for `responseTime` — avoids loading the full history.

---

## 🎯 15. `ApplicationHealthController` — endpoints

```java
@RestController
@RequestMapping("/api/v1/applications/{id}/health")
public class ApplicationHealthController {

    private final ApplicationHealthService healthService;
    private final HealthCheckService checkService;

    @GetMapping
    public ApplicationHealthResponse getHealth(@PathVariable Long id) {
        return healthService.getHealth(id);
    }

    @GetMapping("/history")
    public PageResponse<HealthCheckResultResponse> getHistory(
            @PathVariable Long id,
            @PageableDefault(size = 50, sort = "checkedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return healthService.getHistory(id, pageable);
    }

    @PostMapping("/check")
    public ResponseEntity<HealthCheckResultResponse> manualCheck(@PathVariable Long id) {
        HealthCheckResult result = checkService.check(id);
        return ResponseEntity.ok(new HealthCheckResultResponse(
            result.getId(), result.getStatus(), result.getHttpStatus(),
            result.getResponseTimeMs(), result.getErrorMessage(), result.getCheckedAt()
        ));
    }
}
```

### Endpoints

| Method | URL | Auth | Role | Success | Body in | Body out |
|---|---|---|---|---|---|---|
| `GET` | `/api/v1/applications/{id}/health` | ✅ | owner or ADMIN | 200 | — | `ApplicationHealthResponse` |
| `GET` | `/api/v1/applications/{id}/health/history` | ✅ | owner or ADMIN | 200 | — | `PageResponse<HealthCheckResultResponse>` |
| `POST` | `/api/v1/applications/{id}/health/check` | ✅ | owner or ADMIN | 200 | — | `HealthCheckResultResponse` |

### Query parameters (history)

| Param | Type | Default | Example |
|---|---|---|---|
| `page` | int | 0 | `?page=0` |
| `size` | int | 50 | `?size=10` |
| `sort` | string | `checkedAt,DESC` | `?sort=checkedAt,asc` |

> ⚠️ **Rename note**: this controller was originally `HealthController` — renamed to `ApplicationHealthController` to avoid a **bean name conflict** with `com.opslens.api.health.HealthController` (Phase 01). The URL did not change.

---

## 📈 16. `MonitoringHealthIndicator` — Actuator custom

```java
@Component("opslensMonitoring")
public class MonitoringHealthIndicator implements HealthIndicator {

    private static final Status DEGRADED = new Status("DEGRADED");

    private final MonitoredApplicationRepository applicationRepository;

    public MonitoringHealthIndicator(MonitoredApplicationRepository applicationRepository) {
        this.applicationRepository = applicationRepository;
    }

    @Override
    public Health health() {
        long total = applicationRepository.count();
        long down = applicationRepository.countByActiveTrueAndLastStatus(HealthStatus.DOWN);

        Health.Builder builder = down == 0
            ? Health.up()
            : Health.status(DEGRADED);

        return builder
            .withDetail("totalApplications", total)
            .withDetail("downApplications", down)
            .build();
    }
}
```

### Explanation

- Exposed at `/actuator/health` → `components.opslensMonitoring`
- **UP** if 0 apps DOWN, **DEGRADED** otherwise
- Lets **Kubernetes / load balancer / Prometheus** know if the platform is globally healthy

> ⚠️ **Spring Boot 4 change**: `Health.degraded()` does not exist. Use `Health.status(new Status("DEGRADED"))`. The `Health` / `HealthIndicator` / `Status` classes live in `org.springframework.boot.health.contributor` (not `actuate.health` as in Boot 3).

---

## 🧪 17. Tests

### 17.1 Unit test — `HealthCheckServiceTest`

```java
@ExtendWith(MockitoExtension.class)
class HealthCheckServiceTest {

    @Mock MonitoredApplicationRepository applicationRepository;
    @Mock HttpHealthChecker httpChecker;
    @Mock HealthCheckPersister persister;

    @InjectMocks HealthCheckService healthCheckService;

    @Test
    void check_shouldCallHttpAndPersist() {
        MonitoredApplication app = new MonitoredApplication();
        app.setId(1L);
        app.setHealthUrl("https://api.shop.com/health");

        when(applicationRepository.findById(1L)).thenReturn(Optional.of(app));

        HttpCheckOutcome outcome = new HttpCheckOutcome(
            HealthStatus.UP, 200, 120L, null);
        when(httpChecker.check("https://api.shop.com/health")).thenReturn(outcome);

        HealthCheckResult saved = new HealthCheckResult();
        saved.setId(99L);
        saved.setStatus(HealthStatus.UP);
        when(persister.persist(eq(1L), any(HttpCheckOutcome.class))).thenReturn(saved);

        HealthCheckResult result = healthCheckService.check(1L);

        assertThat(result.getId()).isEqualTo(99L);
        verify(httpChecker).check("https://api.shop.com/health");
        verify(persister).persist(eq(1L), eq(outcome));
    }
}
```

### 17.2 Integration test — `HealthControllerIntegrationTest`

```java
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HealthControllerIntegrationTest {

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
        .options(wireMockConfig().dynamicPort())
        .build();

    @Autowired MockMvc mockMvc;
    @Autowired JsonMapper objectMapper;

    private String userToken;
    private long appId;

    @BeforeEach
    void setup(TestInfo testInfo) throws Exception {
        // Register + login user
        // Create app pointing to wireMock.baseUrl() + "/health"
        // App name = "Monitored App " + unique method name
    }

    @Test void manualCheck_againstHealthyEndpoint_returnsUp() { ... }
    @Test void manualCheck_againstFailingEndpoint_returnsDown() { ... }
    @Test void manualCheck_againstTimeout_returnsDown() { ... }
    @Test void getHealth_afterSuccessfulCheck_returnsUptime100() { ... }
    @Test void getHealth_neverChecked_returnsUnknown() { ... }
    @Test void getHistory_returnsPaginatedResults() { ... }
}
```

### 17.3 Running tests

```bash
cd ~/Projects/OpsLensAI/backend/opslens-api
./mvnw clean test
```

### Expected

```text
Tests run: 18, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

- **6** unit tests (`ApplicationServiceTest` — Phase 03)
- **4** integration tests (`ApplicationControllerIntegrationTest` — Phase 03)
- **1** context test (`OpslensApiApplicationTests`)
- **1** unit test (`HealthCheckServiceTest` — Phase 04)
- **6** integration tests (`HealthControllerIntegrationTest` — Phase 04)

---

## 🐛 18. Bugs fixed during Phase 04

### Bug 1 — `ConflictingBeanDefinitionException` for `healthController`

**Symptom**: `ApplicationContext` fails to load with:

```text
Annotation-specified bean name 'healthController' for bean class
[com.opslens.api.monitoring.controller.HealthController]
conflicts with existing bean definition of same name
[com.opslens.api.health.HealthController]
```

**Cause**: Two classes named `HealthController` in different packages. Spring derives bean names from the simple class name — both map to `healthController`.

**Fix**: Renamed the monitoring one to `ApplicationHealthController`. The URL stayed unchanged.

> **Lesson**: Spring uses the **simple class name**, not the fully qualified name, for bean names. Two classes with the same simple name in different packages will conflict unless given explicit bean names.

---

### Bug 2 — `No qualifying bean of type RestClient.Builder`

**Cause**: Spring Boot 4 moved `RestClient.Builder` auto-configuration out of `spring-boot-starter-webmvc` into `spring-boot-starter-restclient`.

**Fix**: Added the dependency in `pom.xml`:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-restclient</artifactId>
</dependency>
```

---

### Bug 3 — `No qualifying bean of type ObjectMapper`

**Cause**: Spring Boot 4 ships **Jackson 3** by default (`tools.jackson.databind.json.JsonMapper`). The **Jackson 2** `com.fasterxml.jackson.databind.ObjectMapper` bean is not auto-configured.

**Fix** (for tests): Migrated `HealthControllerIntegrationTest` from `ObjectMapper` (Jackson 2) to `JsonMapper` (Jackson 3):

```java
// Before
import com.fasterxml.jackson.databind.ObjectMapper;
@Autowired ObjectMapper objectMapper;
// ...
.get("accessToken").asText();  // deprecated

// After
import tools.jackson.databind.json.JsonMapper;
@Autowired JsonMapper objectMapper;
// ...
.get("accessToken").asString();
```

**Alternative** (for gradual migration): add `spring-boot-jackson2` dependency to re-enable Jackson 2 auto-configuration.

---

### Bug 4 — `WireMock` methods `contentType(...)` / `header(...)` undefined on `MappingBuilder`

**Cause**: `import static com.github.tomakehurst.wiremock.client.WireMock.*;` brings `WireMock.post(String)` (non-varargs) which **wins over** `MockMvcRequestBuilders.post(String, Object...)` (varargs) during overload resolution. So `post("/api/...")` returns a `MappingBuilder` instead of a `MockHttpServletRequestBuilder`.

**Fix** (two changes):

1. **Remove** the wildcard static import:
   ```java
   // Remove
   // import static com.github.tomakehurst.wiremock.client.WireMock.*;
   ```
2. **Add** the class import and **qualify** every WireMock call:
   ```java
   import com.github.tomakehurst.wiremock.client.WireMock;
   // ...
   wireMock.stubFor(WireMock.get(WireMock.urlEqualTo("/health"))
       .willReturn(WireMock.aResponse().withStatus(200)));
   ```

> **Lesson**: Never mix `import static WireMock.*` with `import static MockMvcRequestBuilders.*` — Java's overload rules pick the non-varargs `WireMock.post` even when you meant `MockMvcRequestBuilders.post`.

---

### Bug 5 — Tests failing on `DuplicateResourceException` (409)

**Symptom**: 5 of 6 tests in `HealthControllerIntegrationTest` fail in `@BeforeEach` with `Status expected:<201> but was:<409>`.

**Cause**: All tests in the class **share the same H2 database**. Each `@BeforeEach` creates an app named `"Monitored App"` for the same user. The `(owner_id, name)` unique constraint fires on the 2nd test → 409.

**Fix**: Make the app name **unique per test** using JUnit's `TestInfo`:

```java
@BeforeEach
void setup(TestInfo testInfo) throws Exception {
    // ...
    String methodName = testInfo.getTestMethod()
        .map(java.lang.reflect.Method::getName)
        .orElse("unknown");
    String appName = "Monitored App " + methodName;
    // ...
}
```

> **Lesson**: Integration tests sharing an `ApplicationContext` also share the database. Either give each test unique data, use `@DirtiesContext`, or clean up in `@AfterEach`.

---

### Bug 6 — `TestInfo.getMethodName()` undefined (JUnit 6)

**Cause**: JUnit 6 **removed** `TestInfo.getMethodName()`. The replacement is `getTestMethod()` (returns `Optional<Method>`) or `getDisplayName()`.

**Fix**:

```java
String methodName = testInfo.getTestMethod()
    .map(java.lang.reflect.Method::getName)
    .orElse("unknown");
```

---

## 📚 19. Concepts to remember (interview)

| Concept | Where |
|---|---|
| `@Scheduled(fixedDelay)` vs `fixedRate` | §12 |
| `@ConditionalOnProperty` for kill switch | §12 |
| `TaskExecutor.execute(...)` vs `@Async` on `@Scheduled` | §12 |
| `RestClient` (Spring 6.1+) vs `RestTemplate` / `WebClient` | §6 |
| **Mandatory HTTP timeouts** (connect + read) | §6 |
| **Short transaction** — HTTP outside DB | §10, §11 |
| `@ConfigurationProperties` type-safe binding | §5 |
| Composite index `(application_id, checked_at)` | §3 |
| `@Enumerated(STRING)` vs `ORDINAL` | §3 |
| **Denormalization** — cached fields on parent | §3.3 |
| `ResourceAccessException` vs `RestClientResponseException` | §9 |
| `consecutiveFailures` for anti-false-positives | §3.3 |
| Uptime = up/total × 100 over sliding window | §14 |
| Custom `HealthIndicator` for Actuator | §16 |
| `WireMock` for testing external endpoints | §17 |
| `WireMockExtension.newInstance().options(wireMockConfig().dynamicPort())` | §17 |
| Reusing `findOwnedApplication` for defense in depth | §14 |
| Spring bean names derived from **simple class name** | §18 Bug 1 |
| Spring Boot 4 `RestClient.Builder` starter | §18 Bug 2 |
| Spring Boot 4 Jackson 3 (`JsonMapper`, `asString()`) | §18 Bug 3 |
| Wildcard import conflict — non-varargs beats varargs | §18 Bug 4 |
| Shared `ApplicationContext` = shared test DB | §18 Bug 5 |
| JUnit 6 `TestInfo` API changes | §18 Bug 6 |

---

## ✅ 20. End-of-phase checklist

- [ ] `./mvnw spring-boot:run` starts without error
- [ ] Table `health_check_results` created (verify via psql)
- [ ] `monitored_applications` has the 3 new fields
- [ ] Scheduler logs `Scheduling N health checks` every 60s
- [ ] `POST /applications/{id}/health/check` → 200 + `status: UP` on healthy URL
- [ ] `POST /applications/{id}/health/check` → `DOWN` on 500
- [ ] `POST /applications/{id}/health/check` → `DOWN` on timeout
- [ ] `GET /applications/{id}/health` → `uptime24h: 100.0` after 1 UP check
- [ ] `GET /applications/{id}/health` → `UNKNOWN` before any check
- [ ] `GET /applications/{id}/health/history` → paginated, most recent first
- [ ] `consecutiveFailures` increments on DOWN, resets to 0 on UP
- [ ] `/actuator/health` exposes `opslensMonitoring` with `totalApplications` + `downApplications`
- [ ] `./mvnw clean test` → **18 tests** pass
- [ ] Commit pushed: `feat(phase-04): automatic health monitoring with scheduler`

---

## 🎯 21. Results

### Manual HTTP tests (13 checks)

| Block | Checks | Status |
|---|---|---|
| Setup (login) | 1 | ✅ |
| Create app + health init | 2 | ✅ |
| Manual check on 200 | 1 | ✅ |
| Health after UP | 1 | ✅ |
| Manual checks on 500 | 2 | ✅ |
| Consecutive failures reset | 1 | ✅ |
| Timeout handling | 1 | ✅ |
| History pagination | 1 | ✅ |
| Ownership (403) | 1 | ✅ |
| Actuator indicator | 1 | ✅ |
| Scheduler runs automatically | 1 | ✅ |
| **Total** | **13** | **✅ 13/13** |

### Maven tests

```text
Tests run: 18, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

- **1** context test
- **6** unit tests (`ApplicationServiceTest`)
- **4** integration tests (`ApplicationControllerIntegrationTest`)
- **1** unit test (`HealthCheckServiceTest`)
- **6** integration tests (`HealthControllerIntegrationTest`)

---

## 🚀 22. What comes next — Phase 05

**Incident detection and management**:

1. **`Incident` entity** (`incidentId`, `application`, `type`, `severity`, `status`, `message`, `detectedAt`, `resolvedAt`)
2. **`IncidentType` enum** (`DOWNTIME`, `SLOW_RESPONSE`, `HTTP_ERROR`, `TIMEOUT`)
3. **`IncidentSeverity` enum** (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`)
4. **`IncidentStatus` enum** (`OPEN`, `ACKNOWLEDGED`, `RESOLVED`)
5. **Automatic detection**: in `HealthCheckPersister`, if `consecutiveFailures >= 3` → create an `OPEN` incident (do not duplicate if one is already open)
6. **Automatic resolution**: if `status = UP` after an `OPEN` incident → mark `RESOLVED` with `resolvedAt`
7. **Endpoints**: `GET /incidents`, `GET /incidents/{id}`, `PATCH /incidents/{id}/acknowledge`, `PATCH /incidents/{id}/resolve`
8. **Filters**: by `status`, `severity`, `application`
9. **Tests**: simulate 3 consecutive DOWNs → verify an incident is created
10. **Notification** (bonus): logger + webhook placeholder

---

## 📋 23. Useful commands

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
SELECT id, name, last_status, last_check_at, consecutive_failures
FROM monitored_applications;

SELECT id, application_id, status, http_status, response_time_ms, checked_at
FROM health_check_results
ORDER BY checked_at DESC
LIMIT 20;
```

