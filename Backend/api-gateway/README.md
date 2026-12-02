# api-gateway

Passerelle Spring Cloud Gateway de SkillMatch.

## Rôle

- Le frontend utilise `http://localhost:8080`.
- L’authentification et les utilisateurs sont routés vers `commun-service` sur `http://localhost:8087`.
- Le catalogue, les soumissions et les résultats passent par `lb://tests-service`. Eureka fournit l’adresse des instances.
- Autorise les requêtes CORS en développement ; à restreindre en production.

## Routes actuelles

| Route | Destination |
|---|---|
| `/skillmatch/auth/**` | `commun-service` |
| `/skillmatch/utilisateurs/**` | `commun-service` |
| `/api/tests`, `/api/tests/**`, `/api/results/me`, `/api/results/check` | `tests-service` |
| `/v3/api-docs/tests-service` | Description OpenAPI de `tests-service` |
| `/swagger-ui.html` | Swagger UI de la passerelle |

## Configuration

- Port : `8080`
- Nom Spring : `api-gateway`
- Fichier : `src/main/resources/application.yml`

Variables possibles :

- `SERVER_PORT`
- `COMMUN_SERVICE_URL`
- `TESTS_SERVICE_URL` vaut `lb://tests-service` par défaut. Pour un essai sans registre, le définir à `http://localhost:8084`.
- `EUREKA_URL` vaut `http://localhost:8761/eureka/` par défaut. La passerelle s’enregistre et consulte le registre avec `EUREKA_REGISTER` et `EUREKA_FETCH`, toutes deux à `true` par défaut.

## Démarrage

Démarrer d’abord [Eureka](../discovery-service/README.md), puis `commun-service` et `tests-service`.

```bash
cd Backend/api-gateway
mvn spring-boot:run
```

Si le port `8080` est déjà occupé, l'arrêter ou lancer la passerelle avec :

```bash
SERVER_PORT=8090 mvn spring-boot:run
```

Puis adapter `Frontend/src/environments/environment.development.ts`.

Le service commun valide les JWT via `/skillmatch/auth/me`. Le service Tests utilise ce point d’accès pour identifier l’utilisateur puis vérifie les rôles requis pour chaque opération.

Ouvrir [Swagger UI](http://localhost:8080/swagger-ui.html) et sélectionner **Tests & Compétences**. Pour essayer une route métier, utiliser **Authorize** avec le JWT d’un compte ayant le rôle requis. Les requêtes de Swagger passent par la passerelle.
