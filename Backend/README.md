# Backend

Ce dossier contient tous les microservices Spring Boot du projet.

La supervision des services est décrite dans [Observabilité avec Actuator](OBSERVABILITE.md).

Chaque microservice est un projet Maven indépendant. Il n'y a pas de `pom.xml` parent : cela évite les conflits entre les branches des six membres et permet de démarrer, compiler et déployer chaque service séparément.

## Conventions

- Package racine : `tn.esprit.skillmatch.<service>`
- Java 17 et Spring Boot 3.3.5 (Spring Cloud 2023.0.3)
- Sécurité OAuth2 Resource Server : validation des JWT RS256 émis par **Keycloak 26.4** (realm `skillmatch`) via JWKS (`KEYCLOAK_JWK_SET_URI` / `KEYCLOAK_ISSUER_URI`), mapping `realm_access.roles` vers `ROLE_*`
- Persistance polyglotte (1 conteneur Docker par moteur) : PostgreSQL (`offres_db`, `entreprises_db`, `alertes_db`, `keycloak_db`), MySQL (`commun_db`, `profils_db`), MongoDB (`commun_notifications`, `tests_db`, `messagerie_db`)
- Un `Dockerfile` multi-stage (Maven 3.9 + Temurin 17 → JRE 17) par microservice
- Erreurs HTTP au format `application/problem+json` (503 en cas d'indisponibilité d'un service aval)
- Routes publiques canoniques `/api/**` exposées exclusivement via `api-gateway` (`:8090`) ; `/internal/**` n'est jamais exposé publiquement
- Aucune clé étrangère, jointure ou requête entre deux bases
- Les services s'échangent uniquement des identifiants
- Les appels synchrones utilisent REST
- Les événements asynchrones utilisent RabbitMQ (`skillmatch.events`)
- La documentation des API est exposée avec springdoc-openapi et Swagger UI
- Les ports et les noms de bases sont fixés dans le tableau ci-dessous

## Contrats des microservices

| Microservice | Port | Base | Entités | Appels synchrones | Événements publiés | Événements consommés |
|---|---:|---|---|---|---|---|
| `offres-service` | 8081 | `offres_db` (PostgreSQL) | `Offre`, `Candidature` | Profils, Tests, Commun | `OfferPublished`, `StatusChanged`, `ApplicationSubmitted` | — |
| `profils-service` | 8082 | `profils_db` (MySQL) | `Profil`, `CV` | Commun | `ProfileUpdated` | `TestPassed` |
| `entreprises-service` | 8083 | `entreprises_db` (PostgreSQL) | `Entreprise`, `AvisEntreprise` | Commun (`/api/users/me`) | `AvisModere` | `ProfileUpdated` |
| `tests-service` | 8084 | `tests_db` (MongoDB) | `TestTechnique`, `ResultatTest` | Commun (`/api/users/me`) | `TestPassed` | — |
| `alertes-service` | 8085 | `alertes_db` (PostgreSQL) + `commun_notifications` (MongoDB) | `AlerteEmploi`, `OffreSauvegardee`, `Notification`, `ProcessedEvent` | Commun, Offres | `AlertMatched` | `OfferPublished`, `ApplicationSubmitted`, `StatusChanged`, `AlertMatched`, `TestPassed`, `MessageSent` |
| `messagerie-service` | 8086 | `messagerie_db` (MongoDB) | `Conversation`, `Message` | Commun | `MessageSent` | — |
| `commun-service` | 8087 | `commun_db` (MySQL) | `Utilisateur` | Keycloak JWKS + Admin API (provisioning inscription) | — | — |
| `api-gateway` | 8090 | — | — | Routage `lb://` `/api/**`, validation JWT Keycloak | — | — |
| `discovery-service` | 8761 | — | — | Serveur Eureka | — | — |

> Le tableau décrit le contrat cible. État courant sur `skander_entreprise+avis` : `entreprises-service` implémente le CRUD `Entreprise`, la publication d'avis avec unicité, la modération avec recalcul de moyenne, la sécurité JWT par rôle et les événements RabbitMQ `AvisModere` / `ProfileUpdated`.

## Détail par microservice

### Offres & Candidatures

- Entités : `Offre`, `Candidature`
- Le matching n'est pas un microservice séparé. `GET /offers/recommended` calcule un score pondéré dans le code à partir du profil récupéré auprès de `profils-service`.
- L'entretien est représenté par un statut et une date sur `Candidature`.
- Statuts de candidature : `RECUE`, `PRESELECTIONNEE`, `ENTRETIEN_PLANIFIE`, `ACCEPTEE`, `REFUSEE`, `RETIREE`.
- Appels synchrones : `profils-service` et `tests-service`.

### Profils & CV

- Entités : `Profil`, `CV`
- Les compétences, expériences et badges sont stockés en colonnes JSON.
- Le pourcentage de complétion du profil est calculé par le service.
- Consomme `TestPassed` pour ajouter un badge au profil.

### Entreprises & Avis

Implémentation actuelle (commits 1 à 5 sur `skander_entreprise+avis`) :

- Entités implémentées : `Entreprise` (`id`, `nom`, `secteur`, `ville`, `description`, `noteMoyenne`) et `AvisEntreprise` (`id`, `entreprise`, `utilisateurId`, `nomUtilisateur`, `note`, `commentaire`, `statut`, `dateCreation`).
- CRUD disponible via la gateway sur `http://localhost:8090/skillmatch/entreprises` : `POST`, `GET`, `GET /{id}`, `PUT /{id}` et `DELETE /{id}`.
- Avis disponibles sur `POST /skillmatch/entreprises/{id}/avis` et `GET /skillmatch/entreprises/{id}/avis`.
- Note comprise entre 1 et 5, statut initial `EN_ATTENTE`, unicité par paire entreprise/utilisateur et réponse `409` sur doublon.
- Modération disponible sur `PUT /skillmatch/avis/{id}/moderation` avec `APPROUVE` ou `REJETE`, et suppression sur `DELETE /skillmatch/avis/{id}`.
- `noteMoyenne` est recalculée à partir des seuls avis approuvés après chaque modération ou suppression, arrondie à deux décimales.
- Les `GET /skillmatch/entreprises/**` sont publics ; la création/modification/suppression d'entreprise et la modération/suppression d'avis exigent `ADMIN` ; la publication d'avis exige `CANDIDAT` ou `RECRUTEUR`.
- Le JWT est validé par `entreprises-service` via `GET /skillmatch/auth/me` sur `commun-service` : `401` sans token valide, `403` avec un rôle incorrect, `503` si `commun-service` est indisponible.
- Un `AvisModere` est publié après changement effectif de statut lors de la modération, sur l'exchange topic `skillmatch.events` avec la clé de routage `AvisModere`.
- Le consommateur `ProfileUpdated` met à jour le `nomUtilisateur` stocké dans les avis ; sa file `skillmatch.entreprises.ProfileUpdated` et son listener sont désactivés par défaut et activables avec `RABBITMQ_LISTENER_ENABLED=true`.
- Documentation Swagger UI : `http://localhost:8083/swagger-ui.html` ; spécification JSON : `http://localhost:8083/v3/api-docs`.
- Erreurs JSON au format `{"status":404,"message":"Entreprise introuvable"}`.
- Détails complets : [`entreprises-service/README.md`](entreprises-service/README.md).

Intégration frontend : le back office `ADMIN` gère les utilisateurs, le CRUD des entreprises et la modération des avis ; le site public affiche l'annuaire et les avis `APPROUVE`, et permet à un `CANDIDAT` ou `RECRUTEUR` connecté de publier un avis. Ces deux flux passent par les routes décrites ci-dessus via la gateway. Voir [`Frontend/README.md`](../Frontend/README.md) et le scénario de vérification complet ci-dessous.

### Tests & Compétences

- Entités : `TestTechnique`, `ResultatTest`
- Les questions d'un test sont stockées en colonne JSON.
- La correction est automatique.
- Un candidat dispose de trois tentatives maximum.
- Publie `TestPassed` lorsqu'un test est réussi.

### Alertes & Favoris

- Entités : `AlerteEmploi`, `OffreSauvegardee`
- Une alerte contient les critères de recherche sauvegardés par le candidat.
- Consomme `OfferPublished` et publie `AlertMatched` lorsqu'une offre correspond aux critères.

### Messagerie

- Entités : `Conversation`, `Message`
- Les identifiants des participants sont stockés en colonne JSON.
- Seuls les participants d'une conversation peuvent lire ses messages.
- Publie `MessageSent`.

### Service commun

- Entité implémentée : `Utilisateur` (MySQL `commun_db`).
- Rôles : `CANDIDAT`, `RECRUTEUR`, `ADMIN` (plus `SUPERUSER` de développement).
- Authentification **Keycloak 26.4** (realm `skillmatch`) : validation RS256 via JWKS et synchronisation automatique de l'utilisateur local à partir des claims (`sub`, `email`, `realm_access.roles`).
- Inscription publique (`CANDIDAT` / `RECRUTEUR` uniquement) : `KeycloakUserProvisioningService` crée le compte dans Keycloak via l'API Admin REST (`admin-cli`) et assigne son rôle de realm, avec rollback automatique si la sauvegarde MySQL échoue.
- Les notifications temps réel (SSE) et le flux d'événements admin RabbitMQ sont gérés par `alertes-service` (`/api/notifications/**`, `/api/admin/events/**`).

Endpoints canoniques (via `api-gateway` sur `http://localhost:8090`) :

| Méthode | Route | Description |
|---|---|---|
| `POST` | `/api/auth/register` | Créer un compte `CANDIDAT` ou `RECRUTEUR` dans Keycloak + MySQL (`201`, `409` doublon, `403` rôle non public) |
| `GET` | `/api/users/me` | Récupérer / synchroniser l'utilisateur courant à partir du JWT Keycloak |
| `GET` | `/api/users` | Lister les utilisateurs (`ADMIN`) |
| `GET` | `/api/users/{id}` | Récupérer un utilisateur (`ADMIN`) |
| `POST` | `/api/users` | Créer un utilisateur (`ADMIN`) |
| `PUT` | `/api/users/{id}` | Modifier un utilisateur (`ADMIN`) |
| `DELETE` | `/api/users/{id}` | Supprimer un utilisateur (`ADMIN`) |
| `GET` | `/api/annuaire/**` | Annuaire public/interne des utilisateurs |
| `POST` | `/api/dev/superuser/reset` | Purge des données de test `SUPERUSER` (dev uniquement) |

### API Gateway

- Point d'entrée public du frontend : `http://localhost:8090`.
- Valide les JWT Keycloak RS256 via `KeycloakJwtFilter` (`KEYCLOAK_JWK_SET_URI` / `KEYCLOAK_ISSUER_URI`), propage `X-Auth-Roles` via une copie mutable des en-têtes (`ServerHttpRequestDecorator`) et retourne `401 application/problem+json` uniquement sur `JwtException`/`IllegalArgumentException`.
- Bloque `/internal/**` via `InternalPathBlockingFilter` et expose Swagger UI unifié sur `/swagger-ui.html`.
- Route toutes les routes canoniques `/api/**` via Eureka (`lb://`).
- CORS autorisé pour `http://localhost:4200` avec l'en-tête `Authorization`.

### Eureka

`discovery-service` est maintenant disponible sur 8761. Offres et la Gateway
s'y inscrivent ; les routes Offres/Candidatures utilisent `lb://offres-service`.
Le service commun conserve ses routes HTTP directes. Voir le
[guide de lancement Eureka](discovery-service/README.md).

## Scénario de vérification complet (curl)

Le scénario couvre la connexion ADMIN, l'inscription/connexion candidat, la création d'entreprise, la publication d'avis, la modération et la moyenne recalculée. Il suppose `commun-service` (8087), `entreprises-service` (8083) et la gateway démarrés, avec MySQL accessible. Le compte ADMIN doit être provisionné dans la base avec un mot de passe BCrypt ; l'inscription publique ne permet pas de créer un ADMIN. Les emails candidats sont uniques grâce à un suffixe temporel.

```bash
GATEWAY="${GATEWAY:-http://localhost:8090}"
ADMIN_EMAIL="${ADMIN_EMAIL:?Renseigner le compte ADMIN provisionné}"
ADMIN_PASSWORD="${ADMIN_PASSWORD:?Renseigner le mot de passe ADMIN}"
SUFFIX="$(date +%s)"
CANDIDAT_EMAIL="candidat.verif.${SUFFIX}@example.com"

curl -sS -o /tmp/admin-login.json -w 'login ADMIN: %{http_code}\n' -X POST "$GATEWAY/skillmatch/auth/login" \
  -H 'Content-Type: application/json' -d "{\"email\":\"$ADMIN_EMAIL\",\"password\":\"$ADMIN_PASSWORD\"}"
ADMIN_TOKEN=$(python3 -c 'import json; print(json.load(open("/tmp/admin-login.json"))["token"])')

curl -sS -o /tmp/candidat-register.json -w 'register CANDIDAT: %{http_code}\n' -X POST "$GATEWAY/skillmatch/auth/register" \
  -H 'Content-Type: application/json' \
  -d "{\"nom\":\"Candidat Verification\",\"email\":\"$CANDIDAT_EMAIL\",\"password\":\"123456\",\"role\":\"CANDIDAT\"}"
curl -sS -o /tmp/candidat-login.json -w 'login CANDIDAT: %{http_code}\n' -X POST "$GATEWAY/skillmatch/auth/login" \
  -H 'Content-Type: application/json' -d "{\"email\":\"$CANDIDAT_EMAIL\",\"password\":\"123456\"}"
CANDIDAT_TOKEN=$(python3 -c 'import json; print(json.load(open("/tmp/candidat-login.json"))["token"])')

curl -sS -o /tmp/entreprise.json -w 'create entreprise: %{http_code}\n' -X POST "$GATEWAY/skillmatch/entreprises" \
  -H 'Content-Type: application/json' -H "Authorization: Bearer $ADMIN_TOKEN" \
  -d '{"nom":"Annuaire Verification","secteur":"Informatique","ville":"Tunis","description":"Entreprise de test curl"}'
ID_ENTREPRISE=$(python3 -c 'import json; print(json.load(open("/tmp/entreprise.json"))["id"])')

curl -sS -o /tmp/entreprises.json -w 'list entreprises (public): %{http_code}\n' "$GATEWAY/skillmatch/entreprises"
curl -sS -o /tmp/avis.json -w 'publish avis: %{http_code}\n' -X POST "$GATEWAY/skillmatch/entreprises/$ID_ENTREPRISE/avis" \
  -H 'Content-Type: application/json' -H "Authorization: Bearer $CANDIDAT_TOKEN" \
  -d '{"note":4,"commentaire":"Bonne equipe et entretien clair"}'
ID_AVIS=$(python3 -c 'import json; print(json.load(open("/tmp/avis.json"))["id"])')

curl -sS -o /tmp/entreprise-avant.json -w 'note avant moderation: %{http_code}\n' "$GATEWAY/skillmatch/entreprises/$ID_ENTREPRISE"
python3 -c 'import json; print("noteMoyenne avant:", json.load(open("/tmp/entreprise-avant.json"))["noteMoyenne"])'

curl -sS -o /tmp/moderation.json -w 'moderation APPROUVE: %{http_code}\n' -X PUT "$GATEWAY/skillmatch/avis/$ID_AVIS/moderation" \
  -H 'Content-Type: application/json' -H "Authorization: Bearer $ADMIN_TOKEN" -d '{"statut":"APPROUVE"}'
curl -sS -o /tmp/entreprise-apres.json -w 'note apres moderation: %{http_code}\n' "$GATEWAY/skillmatch/entreprises/$ID_ENTREPRISE"
python3 -c 'import json; print("noteMoyenne apres:", json.load(open("/tmp/entreprise-apres.json"))["noteMoyenne"])'
curl -sS -o /tmp/avis-list.json -w 'avis publics: %{http_code}\n' "$GATEWAY/skillmatch/entreprises/$ID_ENTREPRISE/avis"
python3 -c 'import json; print("statuts:", [a["statut"] for a in json.load(open("/tmp/avis-list.json"))])'
```

Résultat attendu : `200`, `201`, `200`, `201`, `200`, `201`, `200`, `200`, `200`, `200` ; `noteMoyenne` passe de `0.0` à `4.0` et l'avis est `APPROUVE`. Un second `POST` avec le même candidat répond `409`, un `POST` avec le JWT `ADMIN` répond `403` et un `POST` sans JWT répond `401`.

Le port canonique de la gateway est `8090`. Pour utiliser un autre port, démarrer la gateway avec `SERVER_PORT=<port> mvn spring-boot:run` puis lancer le scénario avec `GATEWAY=http://localhost:<port>`.

## Créer un microservice

Utiliser le template fourni :

```bash
cp -r Backend/_template-service Backend/<nom-service>
```

Puis adapter le package, l'`artifactId`, le nom de l'application, le port et la base de données selon le tableau ci-dessus.

Consulter [`_template-service/README.md`](_template-service/README.md) pour la procédure détaillée.

## Bases de données

Créer les bases suivantes dans phpMyAdmin sous XAMPP :

```text
offres_db
profils_db
entreprises_db
tests_db
alertes_db
messagerie_db
commun_db
```

Chaque service se connecte uniquement à sa propre base avec les variables d'environnement définies dans `.env.example`. La base est créée automatiquement au premier démarrage si l'utilisateur MySQL a le droit `CREATE` ; Hibernate crée et met à jour les tables avec `ddl-auto: update`.

Spring Boot ne charge pas automatiquement `.env` : exporter les variables (`set -a; . ./.env; set +a`) ou les définir dans l'IDE avant de lancer Maven.

## Événements

Les événements sont nommés de manière métier et publiés via RabbitMQ.

Offres publie désormais `OfferPublished`, `ApplicationSubmitted` et `StatusChanged`
après commit MySQL. L'exchange est `skillmatch.events` et les messages sont en JSON.
Voir le [guide RabbitMQ d'Offres](offres-service/RABBITMQ.md). Les consommateurs
Alertes/Notifications restent à développer dans les services concernés.

- `OfferPublished` : une offre est publiée.
- `ApplicationSubmitted` : une candidature est déposée.
- `StatusChanged` : le statut d'une candidature change.
- `ProfileUpdated` : le profil d'un candidat est mis à jour.
- `TestPassed` : un test technique est réussi.
- `AlertMatched` : une offre correspond à une alerte.
- `AvisModere` : un avis a été modéré par `entreprises-service`.
- `MessageSent` : un message est envoyé.

Prévu mais non implémenté : le service commun consommera `StatusChanged`, `AlertMatched`, `TestPassed` et `MessageSent` pour générer les notifications.
