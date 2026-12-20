# OpsLens AI — Backend API

> Documentation technique de la phase 02 : mise en place de l'authentification JWT, de la gestion des utilisateurs et des rôles avec Spring Boot et PostgreSQL.

## Présentation

OpsLens AI est développé comme une application backend Java/Spring Boot. Cette phase met en place une authentification **stateless** fondée sur les JSON Web Tokens (JWT), ainsi que la gestion des utilisateurs et des rôles `USER` et `ADMIN`.

### Fonctionnalités couvertes

- Inscription et connexion via l'API REST.
- Hashage des mots de passe avec BCrypt.
- Génération et validation des JWT.
- Protection des routes avec Spring Security.
- Gestion des rôles et des autorisations.
- Validation des données entrantes.
- Format d'erreur API uniforme.
- Initialisation automatique des rôles et d'un compte administrateur de développement.
- Configuration CORS pour préparer l'intégration avec le frontend React.

## Technologies

| Technologie | Utilisation |
|---|---|
| Java | Langage backend |
| Spring Boot | Framework applicatif |
| Spring Security | Authentification et sécurisation HTTP |
| Spring Data JPA / Hibernate | Persistance des données |
| PostgreSQL | Base de données relationnelle |
| JJWT 0.12.6 | Création et validation des JWT |
| Maven | Gestion des dépendances et build |
| BCrypt | Hashage des mots de passe |

## Prérequis

- JDK compatible avec la version Spring Boot du projet.
- Maven ou le Maven Wrapper (`./mvnw`).
- PostgreSQL accessible avec une base `opslens`.
- Docker si PostgreSQL est lancé dans un conteneur.

## Démarrage rapide

1. Vérifier la configuration PostgreSQL dans `src/main/resources/application.properties`.
2. Vérifier les paramètres JWT et remplacer le secret de développement par une variable d'environnement en production.
3. Démarrer PostgreSQL.
4. Depuis le dossier du backend, lancer :

```bash
./mvnw spring-boot:run
```

L'API est ensuite accessible sur `http://localhost:8080`.

> **Sécurité :** les identifiants et le secret JWT présents dans la configuration de développement ne doivent pas être réutilisés en production. Le compte administrateur seedé est réservé au développement et son mot de passe doit être changé.

---



## Sommaire

- [Objectif de la phase](#-objectif-de-la-phase)
- [Vue d'ensemble de l'architecture](#️-vue-densemble-de-larchitecture)
- [Fichiers créés et modifiés](#-fichiers-créés-et-modifiés)
- [Configuration Maven](#️-1-configuration-maven-pomxml)
- [Configuration applicative](#️-2-configuration-applicative-applicationproperties)
- [Entités JPA et repositories](#️-3-entités-jpa)
- [Services et JWT](#-5-service-utilisateur--customuserdetailsservice)
- [Filtre JWT et Spring Security](#-7-jwtauthenticationfilter)
- [DTOs et gestion des exceptions](#-9-dtos-records-java)
- [Endpoints et exemples](#-15-endpoints-créés)
- [Guide de test](#-16-guide-de-test-complet)

---

## 🎯 Objectif de la phase

Mettre en place un système d'authentification professionnel, **stateless**, basé sur **JWT**, avec :
- Gestion des utilisateurs et des rôles (`USER`, `ADMIN`)
- Inscription (`POST /auth/register`) et connexion (`POST /auth/login`)
- Protection des endpoints via un **filtre JWT** personnalisé
- Format d'erreur **uniforme** sur toute l'API
- Seed automatique des rôles et d'un compte admin

---

## 🗺️ Vue d'ensemble de l'architecture

```text
CLIENT                 SPRING SECURITY FILTER CHAIN                  POSTGRESQL
  │                          │                                          │
  │  POST /auth/register ────►│  (permitAll)                            │
  │                          │──► AuthController ──► AuthService ──────►│ INSERT users
  │◄─── 201 + JWT ───────────│                                          │
  │                          │                                          │
  │  POST /auth/login ───────►│  (permitAll)                            │
  │                          │──► AuthController ──► AuthService ──────►│ SELECT users
  │                          │   AuthenticationManager                  │
  │                          │   DaoAuthenticationProvider              │
  │◄─── 200 + JWT ───────────│                                          │
  │                          │                                          │
  │  GET /api/v1/xxx ────────►│  JwtAuthenticationFilter                │
  │  Authorization: Bearer   │   ├─ parse JWT                          │
  │                          │   ├─ load UserDetails                   │
  │                          │   └─ SecurityContext ← authenticated    │
  │                          │──► (route protégée)                     │
  │◄─── 200 ─────────────────│                                          │
```

---

## 📁 Fichiers créés et modifiés

### Arborescence complète de la phase 02

```text
src/main/java/com/opslens/api/
├── config/
│   └── CorsConfig.java                    (nouveau)
├── common/
│   └── exception/
│       ├── ApiError.java                  (nouveau)
│       ├── EmailAlreadyExistsException.java (nouveau)
│       └── GlobalExceptionHandler.java    (nouveau)
└── auth/
    ├── config/
    │   ├── SecurityConfig.java            (nouveau)
    │   ├── JwtAuthenticationFilter.java   (nouveau)
    │   └── DataSeeder.java                (nouveau)
    ├── entity/
    │   ├── User.java                      (nouveau)
    │   └── Role.java                      (nouveau)
    ├── repository/
    │   ├── UserRepository.java            (nouveau)
    │   └── RoleRepository.java            (nouveau)
    ├── service/
    │   ├── CustomUserDetailsService.java  (nouveau)
    │   ├── JwtService.java                (nouveau)
    │   └── AuthService.java               (nouveau)
    ├── dto/
    │   ├── RegisterRequest.java           (nouveau)
    │   ├── LoginRequest.java              (nouveau)
    │   ├── UserSummary.java               (nouveau)
    │   └── AuthResponse.java              (nouveau)
    └── controller/
        └── AuthController.java            (nouveau)

src/main/resources/
└── application.properties                 (modifié)

pom.xml                                    (modifié)
```

---

## 🧩 1. Configuration Maven (`pom.xml`)

### Dépendances ajoutées

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>0.12.6</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
```

### Explication

| Dépendance | Rôle |
|---|---|
| `spring-boot-starter-security` | Filtres HTTP, `SecurityFilterChain`, `PasswordEncoder`, `AuthenticationManager` |
| `jjwt-api` | API de génération/parsing des JWT (compile) |
| `jjwt-impl` | Implémentation interne (runtime) |
| `jjwt-jackson` | Sérialisation JSON des claims (runtime) |

> ⚠️ **jjwt 0.12.x est éclaté en 3 modules** : `api` + `impl` + `jackson`. C'est la structure recommandée depuis la 0.12.

---

## ⚙️ 2. Configuration applicative (`application.properties`)

```properties
# ===== DataSource PostgreSQL =====
spring.datasource.url=jdbc:postgresql://localhost:5432/opslens
spring.datasource.username=opslens
spring.datasource.password=opslens

# ===== JPA / Hibernate =====
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect

# ===== JWT =====
app.jwt.secret=opslens-ai-dev-secret-key-change-me-in-production-must-be-32-bytes-min
app.jwt.expiration-ms=86400000
```

> 💡 **Ce qui a changé par rapport à la phase 01** :
> - On a **retiré** `spring.autoconfigure.exclude=...` qui excluait `DataSourceAutoConfiguration`. Spring Boot utilise maintenant PostgreSQL.
> - Ajout de la config JWT (`secret`, `expiration-ms`).

---

## 🗃️ 3. Entités JPA

### 3.1 `Role.java`

```java
@Entity
@Table(name = "roles")
public class Role {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    @ManyToMany(mappedBy = "roles")
    private Set<User> users = new HashSet<>();
}
```

**Points clés** :

- `@Entity` → table `roles`
- `@Id` + `@GeneratedValue(IDENTITY)` → clé auto-incrémentée (`bigserial` PostgreSQL)
- `@ManyToMany(mappedBy = "roles")` → la **relation est portée par `User.roles`**. Sans `mappedBy`, Hibernate créerait une **double table de jointure**.

### 3.2 `User.java`

```java
@Entity
@Table(name = "users")   // "user" est un mot réservé PostgreSQL !
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 180)
    private String email;

    @Column(nullable = false, length = 100)
    private String password;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "user_roles",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private Set<Role> roles = new HashSet<>();
}
```

**Décisions d'architecture** :

| Décision | Raison |
|---|---|
| `@Table(name = "users")` | `user` est **réservé** en PostgreSQL → erreur SQL sinon |
| `fetch = FetchType.EAGER` sur `roles` | Les rôles sont nécessaires à **chaque requête authentifiée** pour construire les `GrantedAuthority`. Évite le `LazyInitializationException`. |
| `@JoinTable(name = "user_roles")` | Schéma explicite et maîtrisé |
| `Instant` (pas `Date`) | Immuable, timezone-safe, précis |
| `updatable = false` sur `createdAt` | Une date de création ne doit **jamais** changer |

---

## 🔍 4. Repositories Spring Data JPA

### `UserRepository.java`

```java
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
}
```

### `RoleRepository.java`

```java
public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByName(String name);
}
```

**Explication** :

- `JpaRepository` fournit `save`, `findById`, `findAll`, `delete` — **gratuitement**.
- `findByEmail` : **query derivation** — Spring Data génère le SQL à partir du nom de méthode (`SELECT * FROM users WHERE email = ?`).
- `existsByEmail` : plus rapide que `findByEmail().isPresent()` (ne charge pas l'entité).

---

## 🧠 5. Service utilisateur : `CustomUserDetailsService`

```java
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));

        List<SimpleGrantedAuthority> authorities = user.getRoles().stream()
            .map(role -> new SimpleGrantedAuthority("ROLE_" + role.getName()))
            .toList();

        return org.springframework.security.core.userdetails.User
            .withUsername(user.getEmail())
            .password(user.getPassword())
            .disabled(!user.isEnabled())
            .authorities(authorities)
            .build();
    }
}
```

**Rôle** : **pont** entre notre entité `User` et l'interface `UserDetails` attendue par Spring Security.

**Points clés** :

- `"ROLE_" + role.getName()` → **convention Spring Security** : `hasRole("ADMIN")` cherche `ROLE_ADMIN`.
- Builder `User.withUsername(...)` → ne pas confondre avec notre entité (utiliser le **nom pleinement qualifié**).

---

## 🔐 6. `JwtService` — Génération et validation

```java
@Service
public class JwtService {

    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.expiration-ms}")
    private long expirationMs;

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(UserDetails userDetails) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("roles", userDetails.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .toList());

        return Jwts.builder()
            .claims(claims)
            .subject(userDetails.getUsername())
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + expirationMs))
            .signWith(getSigningKey())
            .compact();
    }

    public String extractUsername(String token) { ... }
    public <T> T extractClaim(String token, Function<Claims, T> resolver) { ... }
    public boolean isTokenValid(String token, UserDetails userDetails) { ... }
    private boolean isTokenExpired(String token) { ... }
}
```

### Anatomie d'un JWT

Un JWT = **3 parties séparées par des points** : `header.payload.signature`

| Partie | Contenu |
|---|---|
| **Header** | `{"alg":"HS256","typ":"JWT"}` |
| **Payload** | `{"sub":"user@mail.com","roles":["ROLE_USER"],"iat":...,"exp":...}` |
| **Signature** | `HMAC-SHA256(header + "." + payload, secret)` |

> ⚠️ **Le payload n'est PAS chiffré** — tout le monde peut le lire (base64). **Ne jamais y mettre de données sensibles**. La signature garantit uniquement l'**intégrité**.

### HS256 vs RS256

| | HS256 | RS256 |
|---|---|---|
| Clé | **Secret partagé** | Clé privée / publique |
| Usage | Monolithe | Microservices (un émetteur, plusieurs vérificateurs) |
| Notre choix | ✅ | — |

> ⚠️ **HS256 exige une clé ≥ 256 bits (32 octets)** → c'est pour cela que `app.jwt.secret` doit être long.

---

## 🚦 7. `JwtAuthenticationFilter`

```java
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = header.substring(7);
        try {
            String username = jwtService.extractUsername(token);

            if (username != null
                    && SecurityContextHolder.getContext().getAuthentication() == null) {

                UserDetails userDetails = userDetailsService.loadUserByUsername(username);

                if (jwtService.isTokenValid(token, userDetails)) {
                    UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                            userDetails, null, userDetails.getAuthorities());
                    authentication.setDetails(
                        new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        } catch (JwtException ex) {
            // Token invalide / expiré → on continue sans authentifier
        }

        filterChain.doFilter(request, response);
    }
}
```

**Points clés** :

| Élément | Explication |
|---|---|
| `OncePerRequestFilter` | Garantit **1 seule exécution par requête** |
| `Bearer ` + `substring(7)` | Schéma RFC 6750 → on retire `"Bearer "` (7 chars) |
| `getAuthentication() == null` | Si un autre filtre a déjà authentifié → on ne réécrase pas |
| `UsernamePasswordAuthenticationToken(user, null, authorities)` | Le **constructeur à 3 args** marque le token comme authentifié (celui à 2 args **non**) |
| **Pas d'exception levée si token invalide** | On laisse passer sans authentification → 401 sur routes protégées, OK sur routes publiques. **Comportement standard.** |

---

## 🛡️ 8. `SecurityConfig`

```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthFilter;
    private final CustomUserDetailsService userDetailsService;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/auth/**").permitAll()
                .requestMatchers("/api/v1/health").permitAll()
                .requestMatchers("/actuator/**").permitAll()
                .anyRequest().authenticated()
            )
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
            throws Exception {
        return config.getAuthenticationManager();
    }
}
```

### Décisions d'architecture

| Décision | Pourquoi |
|---|---|
| `csrf.disable()` | API **stateless** sans cookies → pas de CSRF possible. Le CSRF protège les sessions cookie. |
| `SessionCreationPolicy.STATELESS` | **Aucune `HttpSession`** créée. Le serveur ne stocke rien → scalable horizontalement. |
| `permitAll` sur `/auth/**` | `register` et `login` doivent être accessibles sans être authentifié (sinon impossible de s'inscrire !) |
| `permitAll` sur `/health` et `/actuator/**` | Health check public (k8s, LB, Prometheus). **En prod : restreindre `/actuator`**. |
| `.anyRequest().authenticated()` | **Défaut sûr** : tout le reste exige un JWT valide |
| `BCryptPasswordEncoder` | Hash lent + **salt aléatoire intégré**. Recommandé par OWASP. |
| `new DaoAuthenticationProvider(userDetailsService)` | **API Spring Security 6.5** : `UserDetailsService` passé au constructeur (l'ancien `setUserDetailsService` est déprécié). |
| `addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)` | Notre filtre JWT doit passer **avant** le filtre username/password standard. |

> ⚠️ **Erreur courante rencontrée** : en Spring Security 6.5, `new DaoAuthenticationProvider()` sans argument **ne compile plus**. Solution : `new DaoAuthenticationProvider(userDetailsService)` + `setPasswordEncoder(...)`.

---

## 📦 9. DTOs (records Java)

### Les 4 records

```java
// RegisterRequest.java
public record RegisterRequest(
    @NotBlank @Email String email,
    @NotBlank @Size(min = 8, max = 100) String password,
    @NotBlank @Size(max = 100) String fullName
) {}

// LoginRequest.java
public record LoginRequest(
    @NotBlank @Email String email,
    @NotBlank String password
) {}

// UserSummary.java (vue publique — jamais l'entité User directement !)
public record UserSummary(
    Long id,
    String email,
    String fullName,
    Set<String> roles
) {}

// AuthResponse.java
public record AuthResponse(
    String accessToken,
    String tokenType,
    long expiresIn,
    UserSummary user
) {}
```

### Pourquoi des records ?

| Avantage | Explication |
|---|---|
| **Immutabilité** | Champs `final` par défaut |
| **Concis** | Constructeur, `equals`, `hashCode`, `toString` générés |
| **Accesseurs** | `request.email()` (pas `getEmail()`) |
| **Validation** | Annotations `@Email`, `@NotBlank`, `@Size` validées avec `@Valid` |

> ⚠️ **On ne renvoie JAMAIS l'entité `User` directement** → elle contient le hash du mot de passe. `UserSummary` est la vue publique.

---

## ⚠️ 10. Gestion d'exceptions uniforme

### `ApiError.java`

```java
public record ApiError(String code, String message, Instant timestamp) {}
```

### `EmailAlreadyExistsException.java`

```java
public class EmailAlreadyExistsException extends RuntimeException {
    public EmailAlreadyExistsException(String email) {
        super("Email already registered: " + email);
    }
}
```

### `GlobalExceptionHandler.java`

```java
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(EmailAlreadyExistsException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleEmailExists(EmailAlreadyExistsException ex) { ... }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleValidation(MethodArgumentNotValidException ex) { ... }

    @ExceptionHandler(BadCredentialsException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiError handleBadCredentials(BadCredentialsException ex) { ... }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiError handleGeneric(Exception ex) { ... }
}
```

### Mapping exceptions → HTTP

| Exception | Status | Code |
|---|---|---|
| `EmailAlreadyExistsException` | **409 Conflict** | `EMAIL_EXISTS` |
| `MethodArgumentNotValidException` | **400 Bad Request** | `VALIDATION_ERROR` |
| `BadCredentialsException` | **401 Unauthorized** | `INVALID_CREDENTIALS` |
| `Exception` (filet de sécurité) | **500 Internal Server Error** | `INTERNAL_ERROR` |

> 💡 **@RestControllerAdvice** intercepte les exceptions de **tous les controllers** et renvoie un JSON formaté. C'est une **exigence professionnelle** : format d'erreur uniforme → le frontend peut parser sans deviner.

---

## 🧠 11. `AuthService` — la logique métier

```java
@Service
public class AuthService {

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().toLowerCase().trim();

        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException(email);
        }

        Role userRole = roleRepository.findByName("USER")
            .orElseThrow(() -> new IllegalStateException("Role USER is not seeded"));

        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        user.setEnabled(true);
        user.setRoles(Set.of(userRole));
        userRepository.save(user);

        UserDetails userDetails = userDetailsService.loadUserByUsername(email);
        String token = jwtService.generateToken(userDetails);

        return buildResponse(token, user);
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                request.email().toLowerCase().trim(),
                request.password()
            )
        );

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        String token = jwtService.generateToken(userDetails);

        User user = userRepository.findByEmail(userDetails.getUsername())
            .orElseThrow(() -> new IllegalStateException("Authenticated user not found"));

        return buildResponse(token, user);
    }
}
```

### Décisions clés

| Décision | Raison |
|---|---|
| `@Transactional` sur `register` | Opération d'écriture → rollback en cas d'échec |
| `email.toLowerCase().trim()` | Normalisation : `User@Mail.com` == `user@mail.com` |
| `existsByEmail` avant `save` | Évite une `DataIntegrityViolationException` → 409 propre |
| `passwordEncoder.encode(...)` | **Jamais** de mot de passe en clair. BCrypt génère un **salt aléatoire** à chaque appel. |
| `authenticationManager.authenticate(...)` | Délègue la vérification à Spring Security → lève `BadCredentialsException` si pwd faux → 401 |
| `expirationMs / 1000` | Convention OAuth2 : exposer les secondes, pas les ms |

---

## 🎯 12. `AuthController`

```java
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
```

### Points clés

- `@Valid` **déclenche la validation** des annotations du record (`@Email`, `@NotBlank`, `@Size`). Sans lui → **pas de validation**.
- `@RequestBody` : désérialise le JSON entrant vers le record (Jackson utilise le constructeur canonique).
- `@ResponseStatus(HttpStatus.CREATED)` : `register` → **201**. `login` → **200**.
- **Le controller ne fait rien** : il valide et délègue. → **Règle d'or** du controller propre.

---

## 🌱 13. `DataSeeder` — rôles et admin par défaut

```java
@Component
public class DataSeeder implements CommandLineRunner {

    @Override
    public void run(String... args) {
        seedRole("USER");
        seedRole("ADMIN");

        if (!userRepository.existsByEmail("admin@opslens.ai")) {
            Role adminRole = roleRepository.findByName("ADMIN").orElseThrow();
            Role userRole = roleRepository.findByName("USER").orElseThrow();

            User admin = new User();
            admin.setEmail("admin@opslens.ai");
            admin.setPassword(passwordEncoder.encode("Admin@12345"));
            admin.setFullName("OpsLens Admin");
            admin.setEnabled(true);
            admin.setRoles(Set.of(adminRole, userRole));
            userRepository.save(admin);
        }
    }
}
```

### Explication

| Élément | Rôle |
|---|---|
| `CommandLineRunner` | `run(...)` exécutée **après** le démarrage du contexte Spring → tables déjà créées |
| `orElseGet(...)` | Idempotent : au 2ᵉ démarrage, les rôles existent déjà, rien n'est recréé |
| Admin en dur | **Dev uniquement** ! En prod : générer depuis une variable d'env + forcer changement au 1er login |

---

## 🌐 14. CORS — Préparer le frontend

```java
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
            .allowedOrigins("http://localhost:5173", "http://localhost:3000")
            .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            .allowedHeaders("*")
            .allowCredentials(true)
            .maxAge(3600);
    }
}
```

**Explication** :

- Frontend React sur un **port différent** → requêtes **cross-origin** → le navigateur bloque sans CORS.
- On autorise les **origines de dev** (Vite `:5173`, CRA `:3000`). En prod → domaine réel.
- `allowCredentials(true)` : nécessaire si cookies plus tard (pas notre cas avec JWT dans `Authorization`).
- `maxAge(3600)` : cache du preflight `OPTIONS` pendant 1h.

---

## 📡 15. Endpoints créés

### Récapitulatif

| Méthode | URL | Auth requise | Statut succès | Body entrant | Body sortant |
|---|---|---|---|---|---|
| `POST` | `/api/v1/auth/register` | ❌ Non | **201 Created** | `RegisterRequest` | `AuthResponse` |
| `POST` | `/api/v1/auth/login` | ❌ Non | **200 OK** | `LoginRequest` | `AuthResponse` |
| `GET` | `/api/v1/health` | ❌ Non | **200 OK** | — | `{application, status, ...}` |
| `GET` | `/api/v1/xxx` (autre) | ✅ Oui | **200 OK** | — | Variable |
| `GET` | `/actuator/**` | ❌ Non | **200 OK** | — | Métriques |

---

### 📥 Exemple — `POST /api/v1/auth/register`

**Requête** :

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "email": "dev@opslens.ai",
    "password": "DevPass@123",
    "fullName": "Dev User"
  }'
```

**Réponse `201 Created`** :

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresIn": 86400,
  "user": {
    "id": 2,
    "email": "dev@opslens.ai",
    "fullName": "Dev User",
    "roles": ["USER"]
  }
}
```

**Erreur `409 Conflict`** (email déjà utilisé) :

```json
{
  "code": "EMAIL_EXISTS",
  "message": "Email already registered: dev@opslens.ai",
  "timestamp": "2025-01-15T10:23:45.123Z"
}
```

**Erreur `400 Bad Request`** (payload invalide) :

```json
{
  "code": "VALIDATION_ERROR",
  "message": "email: email format is invalid; password: password must be between 8 and 100 characters; fullName: fullName is required",
  "timestamp": "2025-01-15T10:23:45.123Z"
}
```

---

### 📥 Exemple — `POST /api/v1/auth/login`

**Requête** :

```bash
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email": "dev@opslens.ai", "password": "DevPass@123"}'
```

**Réponse `200 OK`** : identique à `register` (même format `AuthResponse`).

**Erreur `401 Unauthorized`** (mauvais mot de passe) :

```json
{
  "code": "INVALID_CREDENTIALS",
  "message": "Invalid email or password",
  "timestamp": "2025-01-15T10:23:45.123Z"
}
```

---

### 🔐 Utiliser le JWT sur un endpoint protégé

```bash
# 1) Récupérer le token
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@opslens.ai","password":"Admin@12345"}' \
  | grep -o '"accessToken":"[^"]*' | cut -d'"' -f4)

# 2) Appeler un endpoint protégé
curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/whatever
```

**Résultat attendu** :

- **Sans token** → `401 Unauthorized`
- **Avec token valide** → `404 Not Found` (route inexistante, mais **on est passé par le filtre** → authentification validée ✅)

---

## 🧪 16. Guide de test complet

### Prérequis

```bash
# PostgreSQL doit tourner
docker ps | grep opslens-postgres

# Backend doit tourner
cd ~/Projects/OpsLensAI/backend/opslens-api
./mvnw spring-boot:run
```

### Scénario de test (dans l'ordre)

| # | Action | Résultat attendu |
|---|---|---|
| 1 | `POST /register` avec `dev@opslens.ai` | 201 + JWT |
| 2 | `POST /register` avec **même email** | 409 `EMAIL_EXISTS` |
| 3 | `POST /register` avec email invalide | 400 `VALIDATION_ERROR` |
| 4 | `POST /register` avec pwd trop court | 400 `VALIDATION_ERROR` |
| 5 | `POST /login` avec bons identifiants | 200 + JWT |
| 6 | `POST /login` avec mauvais pwd | 401 `INVALID_CREDENTIALS` |
| 7 | `POST /login` avec email inconnu | 401 `INVALID_CREDENTIALS` |
| 8 | `GET /api/v1/whatever` sans token | 401 |
| 9 | `GET /api/v1/whatever` avec token | 404 (auth OK) |
| 10 | `GET /api/v1/whatever` avec token **expiré** | 401 |
| 11 | `GET /api/v1/whatever` avec token **corrompu** | 401 |

### Vérifier la base

```bash
docker exec -it opslens-postgres psql -U opslens -d opslens
```

```sql
\dt                    -- tables : users, roles, user_roles
SELECT id, email, full_name, enabled FROM users;
SELECT * FROM roles;
SELECT u.email, r.name FROM users u
  JOIN user_roles ur ON ur.user_id = u.id
  JOIN roles r ON r.id = ur.role_id;
```

