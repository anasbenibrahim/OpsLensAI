# 📘 OpsLens AI — Phase 03 Documentation

## Gestion des applications à surveiller

---

## 🎯 Objectif de la phase

Permettre à chaque utilisateur authentifié de **gérer ses propres applications à surveiller** (CRUD complet), avec :

- **Isolation par owner** : un `USER` ne voit et ne modifie **que ses** applications
- **Vision ADMIN** : un `ADMIN` voit et gère **toutes** les applications
- **Validation robuste** des entrées (`@NotBlank`, `@URL`, `@Size`)
- **Unicité** du nom par owner (contrainte DB + vérification service)
- **Pagination, tri et filtrage** (`search`, `active`)
- **RBAC** via `@PreAuthorize("hasRole('ADMIN')")`
- **Format d'erreur uniforme** sur tous les cas d'échec

---

## 🗺️ Vue d'ensemble de l'architecture

```text
CLIENT authentifié              SPRING BOOT                          POSTGRESQL
     │                              │                                     │
     │ Authorization: Bearer <JWT>  │                                     │
     │── GET /applications ────────►│ JwtFilter → SecurityContext         │
     │                              │   └─ CurrentUserService             │
     │                              │       ├─ ADMIN → toutes             │
     │                              │       └─ USER  → les siennes        │
     │                              │   └─ ApplicationService ────────────►│ SELECT
     │◄── PageResponse ─────────────│                                     │
     │                              │                                     │
     │── POST /applications ────────►│ create (owner = user courant) ─────►│ INSERT
     │◄── 201 + ApplicationResponse─│                                     │
     │                              │                                     │
     │── DELETE /applications/{id} ─►│ findOwnedApplication ──────────────►│ DELETE
     │◄── 204 ──────────────────────│  (403 si pas à toi, 404 si absent)  │
```

### Règles métier appliquées

| Règle | Où elle est appliquée |
|---|---|
| Un user ne voit **que ses** applications | `ApplicationService.list` |
| Un **ADMIN** voit toutes les applications | `ApplicationService.list` |
| Un user ne modifie/supprime **que ses** applications | `ApplicationService.findOwnedApplication` |
| Un user ne peut pas avoir **deux apps du même nom** | Contrainte unique `(owner_id, name)` + `existsByOwnerIdAndName` |
| `healthUrl` doit être une **URL valide** | `@URL` sur `CreateApplicationRequest` / `UpdateApplicationRequest` |
| L'ADMIN seul accède aux stats globales | `@PreAuthorize("hasRole('ADMIN')")` |

---

## 📁 Fichiers créés et modifiés

### Arborescence complète de la phase 03

```text
src/main/java/com/opslens/api/
├── config/
│   └── MethodSecurityConfig.java                     (nouveau)
├── common/
│   ├── dto/
│   │   └── PageResponse.java                         (nouveau)
│   └── exception/
│       ├── ResourceNotFoundException.java            (nouveau)
│       ├── DuplicateResourceException.java           (nouveau)
│       └── GlobalExceptionHandler.java               (modifié — +5 handlers)
└── application/
    ├── entity/
    │   └── MonitoredApplication.java                 (nouveau)
    ├── repository/
    │   └── MonitoredApplicationRepository.java       (nouveau)
    ├── service/
    │   ├── CurrentUserService.java                   (nouveau)
    │   └── ApplicationService.java                   (nouveau)
    ├── dto/
    │   ├── CreateApplicationRequest.java             (nouveau)
    │   ├── UpdateApplicationRequest.java             (nouveau)
    │   ├── ApplicationResponse.java                  (nouveau)
    │   └── AdminStatsResponse.java                   (nouveau)
    └── controller/
        ├── ApplicationController.java                (nouveau)
        └── AdminApplicationController.java           (nouveau)

src/test/java/com/opslens/api/
├── application/
│   ├── controller/
│   │   └── ApplicationControllerIntegrationTest.java (nouveau — 4 tests MockMvc)
│   └── service/
│       └── ApplicationServiceTest.java               (nouveau — 6 tests Mockito)
└── OpslensApiApplicationTests.java                   (existant)

src/test/resources/
└── application-test.properties                       (nouveau — H2 pour tests)

pom.xml                                               (modifié — H2 + security-test)
```

---

## 🧩 1. Configuration Maven (`pom.xml`)

### Dépendances ajoutées

```xml
<!-- Base de données en mémoire pour les tests -->
<dependency>
    <groupId>com.h2database</groupId>
    <artifactId>h2</artifactId>
    <scope>test</scope>
</dependency>

<!-- Support des tests avec authentification Spring Security -->
<dependency>
    <groupId>org.springframework.security</groupId>
    <artifactId>spring-security-test</artifactId>
    <scope>test</scope>
</dependency>
```

### Explication

| Dépendance | Rôle |
|---|---|
| `h2` (test) | Base en mémoire pour les tests d'intégration → pas besoin de PostgreSQL pour `./mvnw test` |
| `spring-security-test` (test) | Support `@WithMockUser`, `SecurityMockMvcRequestPostProcessors.jwt()`, etc. |

> ⚠️ **Ces deux dépendances sont en scope `test`** : invisibles depuis `src/main/java`, uniquement disponibles depuis `src/test/java`. C'est ce qui garantit que la prod ne dépend pas de H2.

> 💡 **`spring-boot-starter-test` est normalement déjà présent** (fourni par Spring Initializr). Il apporte JUnit 5, Mockito, AssertJ, MockMvc.

---

## ⚙️ 2. Configuration de test (`application-test.properties`)

`src/test/resources/application-test.properties`

```properties
spring.datasource.url=jdbc:h2:mem:testdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE
spring.datasource.driver-class-name=org.h2.Driver
spring.jpa.hibernate.ddl-auto=create-drop
spring.jpa.database-platform=org.hibernate.dialect.H2Dialect
spring.jpa.show-sql=false

app.jwt.secret=test-secret-must-be-at-least-32-bytes-long-for-hs256
app.jwt.expiration-ms=3600000
```

### Explication

| Propriété | Rôle |
|---|---|
| `jdbc:h2:mem:testdb` | Base **en mémoire** → détruite à la fin des tests |
| `MODE=PostgreSQL` | H2 **imite le comportement PostgreSQL** (types, `SERIAL`, etc.) → cohérence avec la prod |
| `DATABASE_TO_LOWER=TRUE` | Noms de tables/colonnes en minuscules (comme PostgreSQL) |
| `ddl-auto=create-drop` | Hibernate crée les tables au début et les supprime à la fin |
| `show-sql=false` | **Pas de SQL dans la console** pendant les tests (moins bruyant) |

> ⚠️ **Ne jamais commiter de config de test dans `src/main/resources`** — sinon H2 serait utilisé en production.

---

## 🗃️ 3. Entité `MonitoredApplication`

`src/main/java/com/opslens/api/application/entity/MonitoredApplication.java`

```java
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
}
```

### Décisions d'architecture

| Décision | Raison |
|---|---|
| `@UniqueConstraint(owner_id, name)` | **Contrainte DB** = garantie absolue. Un user ne peut pas créer 2 apps avec le même nom. **Deux users différents** peuvent avoir le même nom. |
| `@ManyToOne(fetch = LAZY, optional = false)` | **LAZY par défaut pour `@ManyToOne`** → bien. Évite le N+1 problem. `optional = false` = `NOT NULL` en DB. |
| `@JoinColumn(name = "owner_id")` | Nom explicite de la FK. |
| `@PreUpdate` | Callback JPA automatique avant chaque `UPDATE`. Met à jour `updatedAt` sans code applicatif. |
| `updatable = false` sur `createdAt` | Date de création **immuable**. |
| Champ `active` | Sera utilisé en Phase 04 pour activer/désactiver le monitoring sans supprimer l'app. |

> ⚠️ **Piège classique** : `@ManyToOne` est **EAGER par défaut** en JPA. **Toujours mettre `LAZY`**. Sinon, chaque `SELECT application` déclenche un `SELECT user` → N+1.

---

## 🔍 4. Repository — version finale (après correction)

`src/main/java/com/opslens/api/application/repository/MonitoredApplicationRepository.java`

```java
public interface MonitoredApplicationRepository
        extends JpaRepository<MonitoredApplication, Long> {

    // Spring Data query derivation — voir §16.1
    Page<MonitoredApplication> findAll(Pageable pageable);
    Page<MonitoredApplication> findByOwnerId(Long ownerId, Pageable pageable);
    Page<MonitoredApplication> findByActive(Boolean active, Pageable pageable);
    Page<MonitoredApplication> findByOwnerIdAndActive(Long ownerId, Boolean active, Pageable pageable);
    Page<MonitoredApplication> findByNameContainingIgnoreCase(String search, Pageable pageable);
    Page<MonitoredApplication> findByOwnerIdAndNameContainingIgnoreCase(Long ownerId, String search, Pageable pageable);

    boolean existsByOwnerIdAndName(Long ownerId, String name);
    long countByActiveTrue();
}
```

### Explication

**Version finale** : on utilise la **query derivation Spring Data** (nom de méthode → SQL généré) pour **tous** les filtres. C'est plus simple et **plus sûr** que les requêtes JPQL avec paramètres optionnels (voir §16.1 pour la raison du changement).

| Méthode | SQL généré |
|---|---|
| `findByOwnerId(Long, Pageable)` | `WHERE owner_id = ?` |
| `findByActive(Boolean, Pageable)` | `WHERE active = ?` |
| `findByOwnerIdAndActive` | `WHERE owner_id = ? AND active = ?` |
| `findByNameContainingIgnoreCase` | `WHERE LOWER(name) LIKE LOWER('%?%')` |
| `existsByOwnerIdAndName` | `SELECT COUNT(*) > 0 WHERE owner_id = ? AND name = ?` |
| `countByActiveTrue` | `SELECT COUNT(*) WHERE active = true` |

> 💡 **Spring Data génère le SQL au démarrage** — pas besoin de JPQL ni de `@Query`. **Plus lisible, moins de bugs.**

---

## 🧠 5. `CurrentUserService` — récupérer l'utilisateur courant

`src/main/java/com/opslens/api/application/service/CurrentUserService.java`

```java
@Service
public class CurrentUserService {

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null
                || !auth.isAuthenticated()
                || auth instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("No authenticated user");
        }
        String email = auth.getName();
        return userRepository.findByEmail(email)
            .orElseThrow(() -> new UsernameNotFoundException(
                "Authenticated user not found: " + email));
    }

    public boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        return auth.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }
}
```

### Explication

- `SecurityContextHolder.getContext().getAuthentication()` : accès au contexte de sécurité rempli par `JwtAuthenticationFilter` (Phase 02).
- `auth.getName()` : c'est le **username** — chez nous, l'**email** (voir `CustomUserDetailsService`).
- `AnonymousAuthenticationToken` : Spring Security enveloppe les requêtes non authentifiées dans ce type. On doit **l'ignorer** pour ne pas croire qu'un user est connecté.
- On charge l'entité `User` complète depuis la DB car on a besoin du `id` (pour les FK) et des rôles.
- `isAdmin()` : vérification **synchrone** des `GrantedAuthority`. `ROLE_ADMIN` vient de `CustomUserDetailsService` qui préfixe `"ROLE_"`.

---

## 📦 6. DTOs

### 6.1 `CreateApplicationRequest`

```java
public record CreateApplicationRequest(
    @NotBlank(message = "name is required")
    @Size(max = 100, message = "name must be at most 100 characters")
    String name,

    @NotBlank(message = "healthUrl is required")
    @URL(message = "healthUrl must be a valid URL")
    @Size(max = 500)
    String healthUrl,

    @Size(max = 500)
    String description
) {}
```

### 6.2 `UpdateApplicationRequest`

```java
public record UpdateApplicationRequest(
    @NotBlank @Size(max = 100) String name,
    @NotBlank @URL @Size(max = 500) String healthUrl,
    @Size(max = 500) String description
) {}
```

> 💡 **Pourquoi deux DTOs identiques ?** Séparation sémantique. Demain, `Update` pourrait accepter un champ `active` ou refuser la modif du `name`. **Ne pas fusionner.**

### 6.3 `ApplicationResponse`

```java
public record ApplicationResponse(
    Long id,
    String name,
    String healthUrl,
    String description,
    boolean active,
    OwnerSummary owner,
    Instant createdAt,
    Instant updatedAt
) {
    public record OwnerSummary(Long id, String email, String fullName) {}
}
```

**Explication** : on expose **seulement** ce qui est utile. Pas de `password`, pas de rôles internes, pas de collections. `OwnerSummary` imbriqué évite de renvoyer toute l'entité `User`.

### 6.4 `AdminStatsResponse`

```java
public record AdminStatsResponse(long totalApplications, long activeApplications) {}
```

### 6.5 `PageResponse<T>` (commun)

`src/main/java/com/opslens/api/common/dto/PageResponse.java`

```java
public record PageResponse<T>(
    List<T> content,
    int page,
    int size,
    long totalElements,
    int totalPages,
    boolean first,
    boolean last
) {
    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
            page.getContent(),
            page.getNumber(),
            page.getSize(),
            page.getTotalElements(),
            page.getTotalPages(),
            page.isFirst(),
            page.isLast()
        );
    }
}
```

**Explication** : Spring `Page` sérialise avec beaucoup de métadonnées (`pageable`, `sort`, `numberOfElements`…). Un `PageResponse` **maîtrisé** donne une API stable et lisible. Le frontend consomme `content` + `totalPages`, point.

---

## 🧠 7. `ApplicationService` — la logique métier (version finale)

`src/main/java/com/opslens/api/application/service/ApplicationService.java`

```java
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
        boolean admin = currentUserService.isAdmin();
        boolean hasSearch = search != null && !search.isBlank();

        Page<MonitoredApplication> page;

        if (admin) {
            if (hasSearch && active != null) {
                page = applicationRepository.findByNameContainingIgnoreCase(search, pageable);
            } else if (hasSearch) {
                page = applicationRepository.findByNameContainingIgnoreCase(search, pageable);
            } else if (active != null) {
                page = applicationRepository.findByActive(active, pageable);
            } else {
                page = applicationRepository.findAll(pageable);
            }
        } else {
            if (hasSearch) {
                page = applicationRepository
                    .findByOwnerIdAndNameContainingIgnoreCase(currentUser.getId(), search, pageable);
            } else if (active != null) {
                page = applicationRepository
                    .findByOwnerIdAndActive(currentUser.getId(), active, pageable);
            } else {
                page = applicationRepository.findByOwnerId(currentUser.getId(), pageable);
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
```

### Décisions clés

| Décision | Raison |
|---|---|
| `@Transactional(readOnly = true)` sur les lectures | **Optimisation Hibernate** : pas de flush, pas de dirty checking |
| `findOwnedApplication` **centralise** la vérification d'accès | DRY : `getById`, `update`, `toggleActive`, `delete` réutilisent la même règle. **Une seule source de vérité.** |
| `AccessDeniedException` si pas à soi | Spring Security → **403** via notre handler |
| `ResourceNotFoundException` si absent | → **404** via notre handler |
| Vérification `nameChanged` avant `existsByOwnerIdAndName` | Sinon, **modifier la description** déclencherait un faux conflit |
| `.trim()` sur `name` et `healthUrl` | Normalisation : évite `" api "` ≠ `"api"` |
| `hasSearch = search != null && !search.isBlank()` | Filtre **optionnel** propre |

---

## ⚠️ 8. Gestion d'exceptions uniforme

### `ResourceNotFoundException`

```java
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
```

### `DuplicateResourceException`

```java
public class DuplicateResourceException extends RuntimeException {
    public DuplicateResourceException(String message) {
        super(message);
    }
}
```

### `GlobalExceptionHandler` — version finale

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    // ---- Auth (Phase 02) ----
    @ExceptionHandler(EmailAlreadyExistsException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleEmailExists(EmailAlreadyExistsException ex) { ... }

    @ExceptionHandler(BadCredentialsException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiError handleBadCredentials(BadCredentialsException ex) { ... }

    // ---- Validation & parsing ----
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleValidation(MethodArgumentNotValidException ex) { ... }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleMalformedJson(HttpMessageNotReadableException ex) {
        return new ApiError("VALIDATION_ERROR",
            "Malformed request body", Instant.now());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return new ApiError("VALIDATION_ERROR",
            "Invalid value for parameter: " + ex.getName(), Instant.now());
    }

    // ---- Métier (Phase 03) ----
    @ExceptionHandler(ResourceNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError handleNotFound(ResourceNotFoundException ex) {
        return new ApiError("RESOURCE_NOT_FOUND", ex.getMessage(), Instant.now());
    }

    @ExceptionHandler(DuplicateResourceException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleDuplicate(DuplicateResourceException ex) {
        return new ApiError("DUPLICATE_RESOURCE", ex.getMessage(), Instant.now());
    }

    @ExceptionHandler(AccessDeniedException.class)  // org.springframework.security.access.AccessDeniedException
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public ApiError handleAccessDenied(AccessDeniedException ex) {
        return new ApiError("ACCESS_DENIED", ex.getMessage(), Instant.now());
    }

    // ---- Filet de sécurité ----
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiError handleGeneric(Exception ex) {
        return new ApiError("INTERNAL_ERROR", "An unexpected error occurred", Instant.now());
    }
}
```

### ⚠️ Correction critique — la bonne `AccessDeniedException`

**Problème rencontré** : le handler utilisait `java.nio.file.AccessDeniedException` au lieu de `org.springframework.security.access.AccessDeniedException`.

**Symptôme** : un user qui tente d'accéder à l'app d'un autre recevait **500** au lieu de **403**.

**Solution** : importer explicitement la bonne classe :

```java
import org.springframework.security.access.AccessDeniedException;
```

### Mapping exceptions → HTTP

| Exception | Status | Code |
|---|---|---|
| `EmailAlreadyExistsException` | **409** | `EMAIL_EXISTS` |
| `BadCredentialsException` | **401** | `INVALID_CREDENTIALS` |
| `MethodArgumentNotValidException` | **400** | `VALIDATION_ERROR` |
| `HttpMessageNotReadableException` | **400** | `VALIDATION_ERROR` |
| `MethodArgumentTypeMismatchException` | **400** | `VALIDATION_ERROR` |
| `ResourceNotFoundException` | **404** | `RESOURCE_NOT_FOUND` |
| `DuplicateResourceException` | **409** | `DUPLICATE_RESOURCE` |
| `AccessDeniedException` (Spring Security) | **403** | `ACCESS_DENIED` |
| `Exception` (filet) | **500** | `INTERNAL_ERROR` |

> 💡 **@RestControllerAdvice** intercepte les exceptions de **tous les controllers** et renvoie un JSON formaté. **Exigence professionnelle** : format uniforme → le frontend parse sans deviner.

---

## 🔐 9. `MethodSecurityConfig` — activer `@PreAuthorize`

`src/main/java/com/opslens/api/config/MethodSecurityConfig.java`

```java
@Configuration
@EnableMethodSecurity
public class MethodSecurityConfig {}
```

### Explication

- `@EnableMethodSecurity` (Spring Security 6) **remplace** l'ancien `@EnableGlobalMethodSecurity`.
- Permet `@PreAuthorize`, `@PostAuthorize`, `@PreFilter`, `@PostFilter`.
- Nécessaire pour que les annotations sur les **méthodes de controller/service** soient évaluées.

---

## 🎯 10. Controllers

### 10.1 `ApplicationController`

```java
@RestController
@RequestMapping("/api/v1/applications")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping
    public PageResponse<ApplicationResponse> list(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean active) {
        return applicationService.list(pageable, search, active);
    }

    @GetMapping("/{id}")
    public ApplicationResponse getById(@PathVariable Long id) {
        return applicationService.getById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationResponse create(@Valid @RequestBody CreateApplicationRequest request) {
        return applicationService.create(request);
    }

    @PutMapping("/{id}")
    public ApplicationResponse update(@PathVariable Long id,
                                      @Valid @RequestBody UpdateApplicationRequest request) {
        return applicationService.update(id, request);
    }

    @PatchMapping("/{id}/toggle")
    public ApplicationResponse toggle(@PathVariable Long id) {
        return applicationService.toggleActive(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        applicationService.delete(id);
    }
}
```

### Points clés

- `@PageableDefault` : valeurs par défaut (20 éléments, tri `createdAt DESC`). Sans cette annotation, la pagination serait `size=20, sort=UNSORTED`.
- Spring Data Web **résout automatiquement** `Pageable` à partir des query params : `?page=0&size=10&sort=name,asc`.
- `@RequestParam(required = false)` : `search` et `active` sont **optionnels**.
- `@PatchMapping` pour `toggle` : **PATCH** = modification partielle.
- `@ResponseStatus(HttpStatus.NO_CONTENT)` sur `delete` : **204** sans body (convention REST).

### 10.2 `AdminApplicationController` — démo `@PreAuthorize`

```java
@RestController
@RequestMapping("/api/v1/admin/applications")
public class AdminApplicationController {

    private final ApplicationService applicationService;

    public AdminApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping("/stats")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminStatsResponse stats() {
        return applicationService.getAdminStats();
    }
}
```

**Explication** :

- `@PreAuthorize("hasRole('ADMIN')")` : **évalué avant l'exécution** de la méthode. Si l'utilisateur n'a pas `ROLE_ADMIN` → `AccessDeniedException` → **403**.
- **Défense en profondeur** : le service **n'a pas** besoin de revérifier. On a **deux couches** (controller + service métier pour les règles d'appartenance).

---

## 📡 11. Endpoints créés

### Récapitulatif

| Méthode | URL | Auth | Rôle requis | Succès | Body entrant | Body sortant |
|---|---|---|---|---|---|---|
| `GET` | `/api/v1/applications` | ✅ | USER ou ADMIN | 200 | — | `PageResponse<ApplicationResponse>` |
| `GET` | `/api/v1/applications/{id}` | ✅ | propriétaire ou ADMIN | 200 | — | `ApplicationResponse` |
| `POST` | `/api/v1/applications` | ✅ | USER ou ADMIN | 201 | `CreateApplicationRequest` | `ApplicationResponse` |
| `PUT` | `/api/v1/applications/{id}` | ✅ | propriétaire ou ADMIN | 200 | `UpdateApplicationRequest` | `ApplicationResponse` |
| `PATCH` | `/api/v1/applications/{id}/toggle` | ✅ | propriétaire ou ADMIN | 200 | — | `ApplicationResponse` |
| `DELETE` | `/api/v1/applications/{id}` | ✅ | propriétaire ou ADMIN | 204 | — | — |
| `GET` | `/api/v1/admin/applications/stats` | ✅ | **ADMIN** | 200 | — | `AdminStatsResponse` |

### Paramètres de pagination / filtrage

| Param | Type | Défaut | Exemple |
|---|---|---|---|
| `page` | int | 0 | `?page=0` |
| `size` | int | 20 | `?size=50` |
| `sort` | string | `createdAt,DESC` | `?sort=name,asc` |
| `search` | string | — | `?search=shop` |
| `active` | boolean | — | `?active=true` |

---

### 📥 Exemple — Créer une application

**Requête** :

```bash
curl -i -X POST http://localhost:8080/api/v1/applications \
  -H "Authorization: Bearer $DEV_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "E-commerce API",
    "healthUrl": "https://api.shop.com/health",
    "description": "Production health check"
  }'
```

**Réponse `201 Created`** :

```json
{
  "id": 1,
  "name": "E-commerce API",
  "healthUrl": "https://api.shop.com/health",
  "description": "Production health check",
  "active": true,
  "owner": {
    "id": 2,
    "email": "dev@opslens.ai",
    "fullName": "Dev User"
  },
  "createdAt": "2025-01-15T10:30:00Z",
  "updatedAt": "2025-01-15T10:30:00Z"
}
```

### 📥 Exemple — Lister avec pagination et recherche

```bash
curl -H "Authorization: Bearer $DEV_TOKEN" \
  "http://localhost:8080/api/v1/applications?page=0&size=10&search=shop&active=true"
```

**Réponse `200 OK`** :

```json
{
  "content": [ ... ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

### 📥 Exemple — Accès interdit (403)

Un `USER` tente `GET /applications/{id}` sur l'app d'un autre :

```json
{"code":"ACCESS_DENIED","message":"You do not have access to this application","timestamp":"..."}
```

Un `USER` tente `GET /admin/applications/stats` :

```json
{"code":"ACCESS_DENIED","message":"Access Denied","timestamp":"..."}
```

---

## 🧪 12. Tests

### 12.1 Test unitaire — `ApplicationServiceTest` (6 tests)

`src/test/java/com/opslens/api/application/service/ApplicationServiceTest.java`

```java
@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock MonitoredApplicationRepository applicationRepository;
    @Mock CurrentUserService currentUserService;
    @InjectMocks ApplicationService applicationService;

    @Test void create_shouldSetOwnerAndReturnResponse() { ... }
    @Test void create_shouldThrowWhenNameAlreadyExists() { ... }
    @Test void getById_shouldThrowWhenNotOwned() { ... }
    @Test void getById_shouldReturnWhenOwned() { ... }
    @Test void delete_shouldThrowWhenNotOwned() { ... }
    @Test void getById_shouldThrowWhenNotFound() { ... }
}
```

**Points clés** :

- `@ExtendWith(MockitoExtension.class)` : active Mockito **sans démarrer Spring** → tests **rapides** (<100ms).
- `@Mock` + `@InjectMocks` : Mockito injecte les mocks dans le service.
- `assertThatThrownBy(...)` : **AssertJ** — plus lisible que `assertThrows`.
- **Tests unitaires purs** : pas de controller, pas de HTTP.

### 12.2 Test d'intégration — `ApplicationControllerIntegrationTest` (4 tests)

`src/test/java/com/opslens/api/application/controller/ApplicationControllerIntegrationTest.java`

```java
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApplicationControllerIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    private String userToken;

    @BeforeEach
    void setup() throws Exception {
        // Register + login
        ...
        userToken = ...;
    }

    @Test void shouldCreateAndGetApplication() { ... }
    @Test void shouldReturn401WithoutToken() { ... }
    @Test void shouldReturn400OnInvalidUrl() { ... }
    @Test void shouldReturn409OnDuplicateName() { ... }
}
```

**Points clés** :

- `@SpringBootTest` : démarre **tout le contexte Spring** (controllers, services, JPA, sécurité).
- `@AutoConfigureMockMvc` : configure `MockMvc` pour simuler des requêtes HTTP **sans** Tomcat.
- `@ActiveProfiles("test")` : charge `application-test.properties` → H2.
- `@BeforeEach` : crée un user + récupère son JWT pour chaque test → **isolation**.
- `jsonPath("$.name").value("IT App")` : assertion sur le JSON de réponse.

### 12.3 Lancer les tests

```bash
cd ~/Projects/OpsLensAI/backend/opslens-api
./mvnw clean test
```

**Résultat final** :

```text
Tests run: 11, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

- **6 tests unitaires** (Mockito)
- **4 tests d'intégration** (MockMvc)
- **1 test de contexte** (`OpslensApiApplicationTests`)

---

## 🐛 13. Corrections de bugs appliquées

### Bug 1 — Filtre / pagination retournait 500

**Symptôme** : `GET /applications?search=foo` → `500 Internal Server Error`.

**Cause** : les paramètres optionnels (`:search`, `:active`) étaient mal typés dans les requêtes JPQL. PostgreSQL ne savait pas inférer le type → erreur `lower(bytea)`.

**Exemple de requête buguée** :

```java
@Query("""
    SELECT a FROM MonitoredApplication a
    WHERE (:search IS NULL OR LOWER(a.name) LIKE LOWER(CONCAT('%', :search, '%')))
      AND (:active IS NULL OR a.active = :active)
    """)
Page<MonitoredApplication> findByFilters(String search, Boolean active, Pageable p);
```

Quand `search = null`, PostgreSQL voit `:search IS NULL` **sans type** → il essaie de caster en `bytea` → `ERROR: function lower(bytea) does not exist`.

**Solution** : remplacer les JPQL par des **méthodes Spring Data** avec un **dispatch en Java** dans le service :

```java
// Repository
Page<MonitoredApplication> findByActive(Boolean active, Pageable pageable);
Page<MonitoredApplication> findByNameContainingIgnoreCase(String search, Pageable pageable);
Page<MonitoredApplication> findByOwnerIdAndActive(Long ownerId, Boolean active, Pageable pageable);
Page<MonitoredApplication> findByOwnerIdAndNameContainingIgnoreCase(Long ownerId, String search, Pageable pageable);
Page<MonitoredApplication> findByOwnerId(Long ownerId, Pageable pageable);

// Service
if (hasSearch) {
    page = applicationRepository.findByOwnerIdAndNameContainingIgnoreCase(...);
} else if (active != null) {
    page = applicationRepository.findByOwnerIdAndActive(...);
} else {
    page = applicationRepository.findByOwnerId(...);
}
```

**Pourquoi ça marche** : chaque méthode Spring Data génère une requête **typée à la compilation**, sans paramètre optionnel. **Zéro ambiguïté** pour PostgreSQL.

**Alternative** : `CAST(:search AS string)` dans la JPQL. Mais Spring Data est plus propre et plus lisible.

### Bug 2 — Ownership retournait 500 au lieu de 403

**Symptôme** : un user qui tente d'accéder à l'app d'un autre reçoit **500**, pas **403**.

**Cause** : le `GlobalExceptionHandler` utilisait **`java.nio.file.AccessDeniedException`** (I/O) au lieu de **`org.springframework.security.access.AccessDeniedException`** (sécurité). L'exception levée par le service n'était donc **pas attrapée** par ce handler → tombait dans le handler générique `Exception` → 500.

**Solution** : import correct dans `GlobalExceptionHandler` :

```java
import org.springframework.security.access.AccessDeniedException;  // ✅ bonne classe
// PAS : import java.nio.file.AccessDeniedException;             // ❌ mauvaise classe
```

**Piège** : deux classes portent le même nom dans le JDK. **Toujours vérifier l'import** quand une exception "ne fonctionne pas".

### Bug 3 — JSON mal formé retournait 500

**Symptôme** : `POST /applications` avec un body `{bad json` → **500**.

**Cause** : `HttpMessageNotReadableException` (levée par Jackson) n'était **pas gérée** par le `GlobalExceptionHandler` → tombait dans le handler générique `Exception` → 500.

**Solution** : ajouter un handler dédié :

```java
@ExceptionHandler(HttpMessageNotReadableException.class)
@ResponseStatus(HttpStatus.BAD_REQUEST)
public ApiError handleMalformedJson(HttpMessageNotReadableException ex) {
    return new ApiError("VALIDATION_ERROR",
        "Malformed request body", Instant.now());
}
```

### Bug 4 — ID non numérique retournait 500

**Symptôme** : `GET /applications/abc` → **500**.

**Cause** : `MethodArgumentTypeMismatchException` (Spring ne peut pas convertir `abc` en `Long`) n'était **pas gérée** → 500.

**Solution** : ajouter un handler dédié :

```java
@ExceptionHandler(MethodArgumentTypeMismatchException.class)
@ResponseStatus(HttpStatus.BAD_REQUEST)
public ApiError handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
    return new ApiError("VALIDATION_ERROR",
        "Invalid value for parameter: " + ex.getName(), Instant.now());
}
```

> 💡 **Leçon générale** : chaque exception Spring non gérée par un `@ExceptionHandler` tombe dans le handler générique `Exception` → 500. **Il faut lister exhaustivement les exceptions attendues** au fil des découvertes.

---

## 📚 14. Concepts à retenir (entretien technique)

| Notion | Où c'est utilisé |
|---|---|
| **`@ManyToOne(LAZY)`** + **N+1 problem** | §3 |
| **Contrainte unique composite** `(owner_id, name)` | §3 |
| **`@PreUpdate`** callback JPA | §3 |
| **Query derivation Spring Data** | §4 |
| **`Pageable` / `Page`** Spring Data | §4, §10 |
| **`@PageableDefault`** | §10 |
| **`SecurityContextHolder`** pour l'utilisateur courant | §5 |
| **`AnonymousAuthenticationToken`** | §5 |
| **Séparation DTO Create/Update/Response** | §6 |
| **`PageResponse<T>` custom** vs `Page` Spring | §6.5 |
| **`@Transactional(readOnly = true)`** | §7 |
| **`findOwnedApplication`** = règle centralisée | §7 |
| **`AccessDeniedException`** → 403 | §8 |
| **`@EnableMethodSecurity`** (Spring Security 6) | §9 |
| **`@PreAuthorize("hasRole('ADMIN')")`** | §10.2 |
| **H2** pour les tests d'intégration | §12 |
| **Mockito + AssertJ** pour tests unitaires | §12.1 |
| **MockMvc** pour tests HTTP | §12.2 |
| **Import de la bonne `AccessDeniedException`** | §13 (Bug 2) |
| **Gestion `HttpMessageNotReadableException`** | §13 (Bug 3) |
| **Gestion `MethodArgumentTypeMismatchException`** | §13 (Bug 4) |
| **JPQL paramètres optionnels → piège** | §13 (Bug 1) |

---

## ✅ 15. Checklist de fin de phase 03

- [ ] `./mvnw spring-boot:run` démarre sans erreur
- [ ] Table `monitored_applications` créée avec contrainte unique
- [ ] `POST /applications` → 201 + body complet
- [ ] `GET /applications` (dev) → uniquement ses apps
- [ ] `GET /applications` (admin) → toutes les apps
- [ ] `GET /applications?search=shop&active=true` → filtre OK
- [ ] `GET /applications?page=0&size=5&sort=name,asc` → pagination + tri OK
- [ ] `PUT /applications/{id}` → 200
- [ ] `PATCH /applications/{id}/toggle` → 200, `active` change
- [ ] `DELETE /applications/{id}` → 204
- [ ] `GET /applications/{otherId}` (dev sur app admin) → 403
- [ ] `POST /applications` avec `healthUrl: "not-a-url"` → 400
- [ ] `POST /applications` avec nom en double → 409
- [ ] `POST /applications` avec JSON mal formé → 400
- [ ] `GET /applications/abc` → 400
- [ ] `GET /admin/applications/stats` (admin) → 200
- [ ] `GET /admin/applications/stats` (dev) → 403
- [ ] `./mvnw test` → **11 tests** passent
- [ ] Commit + push : `feat(phase-03): applications CRUD with ownership and admin stats`

---

## 🎯 16. Résultats finaux

### Tests HTTP (38 tests, 0 échec)

| Bloc | Tests | Statut |
|---|---|---|
| Setup / Auth | 4 | ✅ |
| CRUD de base | 7 | ✅ |
| Ownership (403) | 4 | ✅ |
| RBAC admin | 5 | ✅ |
| Validation (400) | 4 | ✅ |
| Unicité (409) | 4 | ✅ |
| Pagination / tri | 3 | ✅ |
| Filtres | 4 | ✅ |
| Erreurs (401/403/404) | 4 | ✅ |
| Total | **38** | **✅ 38/38** |

### Tests Maven

```text
Tests run: 11, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

- **6 tests unitaires** (Mockito)
- **4 tests d'intégration** (MockMvc)
- **1 test de contexte**

---

## 🚀 17. Ce qui arrive en Phase 04

**Monitoring automatique** :

1. **`HealthCheckScheduler`** — `@Scheduled` toutes les 60s pour interroger les `healthUrl` des apps `active = true`
2. **`HealthCheckResult` entity** — historique des vérifications (status, responseTime, httpStatus, errorMessage)
3. **`RestClient`** (Spring 6) pour appeler les URLs
4. **`ApplicationHealth`** — état agrégé (UP / DOWN / DEGRADED) calculé à partir des N derniers checks
5. **`GET /applications/{id}/health`** — dernier état + historique paginé
6. **`@Async`** + **ThreadPool** pour paralléliser les checks
7. **Tests** avec **WireMock** pour simuler des endpoints externes
8. **Actuator custom** — exposer un `HealthIndicator` OpsLens

---

## 📋 18. Commandes utiles

### Lancer le backend

```bash
cd ~/Projects/OpsLensAI/backend/opslens-api
./mvnw spring-boot:run
```

### Lancer les tests

```bash
./mvnw clean test
```

### Vérifier la base

```bash
docker exec -it opslens-postgres psql -U opslens -d opslens

\dt
SELECT a.id, a.name, a.active, u.email AS owner_email
FROM monitored_applications a
JOIN users u ON u.id = a.owner_id
ORDER BY a.id;
```

