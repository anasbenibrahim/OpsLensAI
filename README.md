# OpsLens AI

OpsLens AI est une plateforme de supervision d’applications web. Elle permet de déclarer des applications, de vérifier automatiquement leur disponibilité, de suivre leur historique de santé et de transformer les défaillances répétées en incidents exploitables. Un service IA séparé analyse des logs d’erreur et retourne un diagnostic, les causes probables et des recommandations.

## Fonctionnalités

- Authentification stateless avec JWT, inscription, connexion et rôles `USER` / `ADMIN`.
- Gestion CRUD des applications à surveiller (`name`, `description`, `healthUrl`, `active`).
- Isolation des données : un utilisateur voit ses applications ; un administrateur peut accéder à la vue globale.
- Health checks HTTP périodiques, statut `UP` / `DOWN`, durée de réponse et uptime sur 24 heures.
- Détection automatique des incidents après plusieurs échecs consécutifs, résolution automatique au retour à la normale et triage manuel (`OPEN`, `ACKNOWLEDGED`, `RESOLVED`).
- Dashboard React avec indicateurs, applications à risque, incidents récents et historique de santé.
- Service FastAPI d’analyse de logs basé sur des règles et un classifieur scikit-learn.

## Architecture

```text
React + Vite + TypeScript ── REST / JWT ──► Spring Boot 4 API ──► PostgreSQL 16
                                                     │
                                                     └─ monitoring, health checks, incidents

FastAPI AI service ── POST /analyze
```

Le backend écoute sur `http://localhost:8080`, le frontend Vite sur `http://localhost:5173` et le service IA sur `http://localhost:8000`.

## Prérequis

- Java 21+
- Docker et Docker Compose
- Node.js 20+ et npm
- Python 3.10+ (pour le service IA)

## Démarrage rapide

### PostgreSQL

```bash
docker compose -f docker/docker-compose.yml up -d postgres
```

Paramètres de développement : base `opslens`, utilisateur `opslens`, mot de passe `opslens`, port `5432`.

### API Spring Boot

```bash
cd backend/opslens-api
./mvnw spring-boot:run
```

L’API est disponible sur `http://localhost:8080`. Hibernate crée ou met à jour le schéma automatiquement en développement.

Compte administrateur créé au premier démarrage : `admin@opslens.ai` / `Admin@12345`.

Changez ce mot de passe et le secret JWT avant toute utilisation en production.

### Frontend

```bash
cd frontend
npm install
cp .env.example .env
npm run dev
```

Ouvrez `http://localhost:5173`. `VITE_API_BASE_URL` vaut par défaut `http://localhost:8080/api/v1`.

### Service IA

```bash
cd ai-service
python -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --reload --port 8000
```

Vérification : `GET http://localhost:8000/health`.

## API principale

Les routes métier nécessitent `Authorization: Bearer <token>`, sauf l’authentification et les endpoints de santé publics.

| Domaine | Routes |
|---|---|
| Authentification | `POST /api/v1/auth/register`, `POST /api/v1/auth/login` |
| Applications | `GET/POST /api/v1/applications`, `GET/PUT/DELETE /api/v1/applications/{id}` |
| Activation | `PATCH /api/v1/applications/{id}/toggle` |
| Santé | `GET /api/v1/applications/{id}/health`, `GET .../health/history`, `POST .../health/check` |
| Incidents | `GET /api/v1/incidents`, `GET /api/v1/incidents/{id}` |
| Triage | `PATCH /api/v1/incidents/{id}/acknowledge`, `PATCH /api/v1/incidents/{id}/resolve` |
| Santé API | `GET /api/v1/health`, `GET /actuator/health` |
| Analyse IA | `GET /health`, `POST /analyze` sur FastAPI |

L’API supporte pagination, filtrage et règles d’accès selon le propriétaire et le rôle.

### Exemple d’analyse de logs

```bash
curl -X POST http://localhost:8000/analyze \
  -H 'Content-Type: application/json' \
  -d '{"logs":"ERROR database connection timeout\nERROR service unavailable"}'
```

## Configuration

La configuration se trouve dans `backend/opslens-api/src/main/resources/application.properties` et `frontend/.env.example`.

Paramètres backend importants : `app.jwt.secret`, `app.jwt.expiration-ms`, `opslens.monitoring.interval-ms`, les timeouts monitoring et `opslens.incidents.failure-threshold`.

En production, externalisez les secrets, désactivez `spring.jpa.show-sql`, restreignez le CORS et limitez `allow_origins` du service IA.

## Tests et build

```bash
cd frontend && npm test && npm run build
cd ../backend/opslens-api && ./mvnw test && ./mvnw package
cd ../../ai-service && pytest
```

## Organisation du dépôt

```text
backend/opslens-api/   API Spring Boot, sécurité, monitoring et incidents
frontend/              Interface React/Vite/TypeScript
ai-service/            API FastAPI d’analyse des logs
docker/                Configuration Docker Compose PostgreSQL
documentation/         Documentation détaillée par phase
```

## Documentation complémentaire

- `documentation/README_OpsLens_AI_Phase02_Auth_JWT.md`
- `documentation/README_OpsLens_AI_Phase03_APPLICATIONS_CRUD.md`
- `documentation/README_OpsLens_AI_Phase04_MONITORING_M.md`
- `documentation/README_OpsLens_AI_PHASE_05_INCIDENTS.md`
