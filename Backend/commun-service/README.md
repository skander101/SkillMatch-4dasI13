# commun-service

Microservice Spring Boot commun de SkillMatch : annuaire des utilisateurs, synchronisation avec **Keycloak 26.4**, provisionnement des comptes à l'inscription publique et outils `SUPERUSER` de développement.

> Les notifications temps réel (SSE) et le flux d'événements admin RabbitMQ sont gérés par `alertes-service` (`/api/notifications/**`, `/api/admin/events/**`).

## Responsabilités

- Table `utilisateurs` dans la base MySQL `commun_db`.
- Inscription publique (`POST /api/auth/register`) réservée aux rôles `CANDIDAT` et `RECRUTEUR` :
  - `KeycloakUserProvisioningService` crée le compte dans Keycloak via l'API Admin REST (`admin-cli`) et assigne le rôle de realm correspondant ;
  - en cas d'échec lors de la sauvegarde MySQL, l'utilisateur Keycloak nouvellement créé est supprimé (rollback) ;
  - en cas d'email déjà présent : `409 Conflict` ; en cas d'indisponibilité Keycloak : `503 Service Unavailable`.
- Validation des JWT Keycloak RS256 via JWKS et synchronisation automatique de l'utilisateur local (`sub`, `email`, `given_name`, `realm_access.roles`).
- CRUD `/api/users/**` réservé au rôle `ADMIN` et annuaire `/api/annuaire/**`.
- Outil dev `POST /api/dev/superuser/reset` pour purger les données de test du compte `SUPERUSER` (désactivé en production).

## Port et configuration

- Port : `8087`
- Base : `commun_db` (MySQL 8.0)
- Nom Spring : `commun-service`
- Configuration : `src/main/resources/application.yml`

Variables d'environnement principales :

- `SERVER_PORT`
- `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_DATABASE`, `MYSQL_USER`, `MYSQL_PASSWORD`
- `KEYCLOAK_JWK_SET_URI` (défaut `http://localhost:8091/realms/skillmatch/protocol/openid-connect/certs`)
- `KEYCLOAK_ISSUER_URI` (défaut `http://localhost:8091/realms/skillmatch`)
- `KEYCLOAK_ADMIN_ENABLED` (défaut `true`)
- `KEYCLOAK_ADMIN_SERVER_URL` (défaut `http://localhost:8091`, `http://keycloak:8080` dans Docker Compose)
- `KEYCLOAK_REALM` (défaut `skillmatch`)
- `KEYCLOAK_ADMIN_USER` (défaut `admin`)
- `KEYCLOAK_ADMIN_PASSWORD` (défaut `dev-only`)
- `KEYCLOAK_ADMIN_CLIENT_ID` (défaut `admin-cli`)
- `INTERNAL_TOKEN`
- `EUREKA_URL`, `EUREKA_REGISTER`, `EUREKA_FETCH`
- `SWAGGER_TESTER_ENABLED`, `SWAGGER_TESTER_ID`, `SWAGGER_TESTER_EMAIL`, `SWAGGER_TESTER_NOM`, `SWAGGER_TESTER_PASSWORD`

La base `commun_db` est créée automatiquement si l'utilisateur MySQL a le droit `CREATE`, puis Hibernate crée/met à jour la table `utilisateurs` avec `ddl-auto: update`.

## Endpoints canoniques (via API Gateway `http://localhost:8090`)

| Méthode | Route | Description |
|---|---|---|
| `POST` | `/api/auth/register` | Créer un compte `CANDIDAT` ou `RECRUTEUR` (Keycloak + MySQL) |
| `GET` | `/api/users/me` | Récupérer et synchroniser l'utilisateur courant depuis le JWT Keycloak |
| `GET` | `/api/users` | Lister les utilisateurs (`ADMIN`) |
| `GET` | `/api/users/{id}` | Récupérer un utilisateur (`ADMIN`) |
| `POST` | `/api/users` | Créer un utilisateur (`ADMIN`) |
| `PUT` | `/api/users/{id}` | Modifier un utilisateur (`ADMIN`) |
| `DELETE` | `/api/users/{id}` | Supprimer un utilisateur (`ADMIN`) |
| `GET` | `/api/annuaire/**` | Consulter l'annuaire utilisateurs |
| `POST` | `/api/dev/superuser/reset` | Purger les données du compte `SUPERUSER` (dev uniquement) |

La connexion (obtention du JWT) passe directement par Keycloak :

```bash
curl -s -X POST http://localhost:8091/realms/skillmatch/protocol/openid-connect/token \
  -d "grant_type=password" \
  -d "client_id=skillmatch-frontend" \
  -d "username=candidat" \
  -d "password=dev-only" \
  -d "scope=openid profile email"
```

Exemple d'inscription (crée l'utilisateur dans Keycloak et MySQL) :

```bash
curl -i -X POST http://localhost:8090/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"nom":"Compte de test","email":"test@example.invalid","password":"mot-de-passe-local","role":"CANDIDAT"}'
```

## Démarrage et tests

```bash
# Depuis la racine (recommandé : stack Docker complète)
./scripts/linux/docker-up.sh
# ou sous Windows :
powershell -ExecutionPolicy Bypass -File .\scripts\windows\docker-up.ps1

# Tests unitaires
mvn -q -f Backend/commun-service/pom.xml test
```

Le service doit être appelé par le frontend via l'API Gateway sur `http://localhost:8090`, pas directement sur `8087`.
