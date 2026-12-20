# SkillMatch Integration Notes

Safety tag: `backup/pre-integration`
Integration target: `main`
Source branches: `chahd_Offre_Candidature`, `sarra_profil+cv`, `Koussay_Test+Competences`, `skander_entreprise+avis`, `amir_alert+favoris`, `attia_meriem_messagerie`

## Decisions

- 2026-12-01: Gateway dev port is 8090. Do not use 10080: browsers block it (restricted port list), requests fail with status 0 even though curl works.
- 2026-11-30: Enabled `net.bytebuddy.experimental=true` in `.mvn/maven.config`. The local JDK is Java 25 and Mockito 5.11/Byte Buddy 1.14 otherwise cannot mock service classes used by the offres and commun tests. This keeps plain `mvn -q test` working in every backend module.
- 2026-11-30: Kept the Koussay tests-service Mockito resources (`mock-maker-subclass`, `member-accessor-reflection`) alongside the repo-wide Byte Buddy flag.
- 2026-11-30: Kept public registration limited to `CANDIDAT` and `RECRUTEUR`; admin accounts must be provisioned in the database. Removed the Koussay README curl example that claimed public `ADMIN` registration.
- 2026-11-30: Kept the existing `/skillmatch` routes and added the tests routes `/api/tests`, `/api/results/me`, and `/api/results/check`. Their normalization to the canonical `/api` layout is deferred to the API unification phase.
- 2026-11-30: Merged the entreprises/avis frontend as an addition rather than a replacement: the app shell keeps offres, candidatures, profils/CV, tests, authentication, and navigation, and adds the public company directory plus avis modals. The back office keeps users, offres, candidatures, profils/CV, and tests, and adds company CRUD plus avis moderation.
- 2026-11-30: Kept the local RabbitMQ container settings (`5673`, `skillmatch` user) and added the entreprises exchange/queue/listener variables (`RABBITMQ_EXCHANGE=skillmatch.events`, `RABBITMQ_LISTENER_ENABLED=false`).
- 2026-11-30: Adapted the entreprises curl scenario to use a pre-provisioned ADMIN account instead of public ADMIN registration; the gateway README now documents all existing routes plus entreprises/avis and preserves the Springdoc section.
- 2026-11-30: Added `/skillmatch/entreprises/**` and `/skillmatch/avis/**` gateway routes without changing the existing `/skillmatch` convention. Canonical `/api` normalization remains deferred.
- 2026-11-30: Integrated alertes/favoris against the real Offres component: the ♡ button now lives on each connected offer card, and the app root loads offer summaries for the « Mes favoris » and back-office tables. The branch's fake `Job` list was not reintroduced.
- 2026-11-30: Did not restore the branch's public `ADMIN` registration option; the existing frontend still offers only `CANDIDAT` and `RECRUTEUR`. Kept the back-office `deconnexion` output alongside the new `offres` input.
- 2026-11-30: Added `/skillmatch/alerts/**` and `/skillmatch/favorites/**` gateway routes and their env vars. Canonical `/api` normalization now also covers alerts/favorites.
- 2026-11-30: Reconciled the duplicate Docker Compose files into `compose.yaml`: kept the existing local RabbitMQ ports/credentials and added Amir's MySQL/phpMyAdmin profile and database initialization script. `docker-compose.yml` was removed to avoid two competing compose projects.
- 2026-11-30: Kept the new CI workflow (backend Maven matrix + Angular build) with Java 17 matching the Maven poms.
- 2026-12-01: Merged the messagerie frontend into the existing app shell instead of replacing it: offres, candidatures, profils/CV, tests, alertes/favoris, entreprises/avis, authentication, and back office are preserved, and the `messagerie` module is available in both the front office and back office. The branch's fake `Job` list was not reintroduced.
- 2026-12-01: Kept the back-office side-foot user name and `(deconnexion)` action alongside the messagerie admin section; did not restore public `ADMIN` registration.
- 2026-12-01: Added `/skillmatch/annuaire/**` gateway route for the new `commun-service` annuaire API while keeping all existing `/skillmatch` routes, springdoc, Eureka, and management settings.
- 2026-12-01: Kept messagerie calling `messagerie-service` directly at `http://localhost:8086` as designed in the branch; routing it through the gateway remains deferred to the API unification phase.
- 2026-12-01: Kept the messagerie backup SQL ignore rule and the local SQLite/backup artifacts out of version control.
- 2026-12-03: Added a DB-provisioned `SUPERUSER` role. It passes every role gate and ownership gate; candidate-only actions use its own user id unless an endpoint explicitly accepts another user id. Public registration remains limited to `CANDIDAT`/`RECRUTEUR`. A `SUPERUSER` cannot change its own role or deactivate itself, and an `ADMIN` cannot create, grant, remove, deactivate, or delete a `SUPERUSER`. The gateway has no dedicated auth filter: each downstream service still validates the JWT and accepts the new role claim.
- 2026-12-04: Added the dev-only `POST /api/dev/superuser/reset?confirm=true&dryRun=false` endpoint in `commun-service`, orchestrated through load-balanced `DELETE /internal/users/{userId}/data` calls protected by `X-Internal-Token`; the gateway returns 404 for `/internal/**`. The purge targets `swagger.tester.id` by default (`66` / `tester@swagger.tn` / `Tester`) and accepts an optional `userId`; no password is part of the request. The purge keeps the `utilisateurs` row (login stays usable) and deletes, per service: profile + CV files, all offers owned by the user **and all applications to those offers** (no orphan applications), the owned company + its reviews, user-authored reviews (surviving companies have `noteMoyenne` recomputed from `PUBLIE` reviews only), only the user's `ResultatTest` attempts (catalogue tests are kept because they have no author field), alerts/favorites, direct conversations + groups created by the user (the user is removed from other groups), the user's messages plus related signalements/audit logs/suspensions, and notifications. `TestPassedConsumer` now ignores a 404 when the profile was already purged.

## SUPERUSER implementation checklist (temporary)

- [x] Backend role/ownership inventory
- [ ] Frontend role/ownership inventory
- [x] `commun-service` role, guards, self-protection, tests
- [x] `offres-service` role and ownership bypasses
- [x] `profils-service` role and ownership bypasses
- [x] `entreprises-service` role gates
- [x] `tests-service` role gates
- [x] `alertes-service` admin/candidate gates
- [x] `messagerie-service` admin-equivalent bypasses
- [ ] Frontend type, guards, menus, back-office role handling
- [ ] Full module tests, frontend build, gateway verification, README note

## SUPERUSER audit

- `commun-service`: DONE (`Role.SUPERUSER` present, `@Enumerated(EnumType.STRING)`, public `register` rejects non-CANDIDAT/RECRUTEUR, `AdminInterceptor` and `UtilisateurService` allow `SUPERUSER`, `ADMIN` cannot grant/remove/disable/delete `SUPERUSER`).
- `offres-service`: DONE (`JwtVerifier`, `IdentiteService`, `OffreService`, `CandidatureService`, `CandidatureStatut` allow `SUPERUSER` while preserving business validation/transitions).
- `profils-service`: DONE (`ProfilController` and `CVController` allow `SUPERUSER`).
- `entreprises-service`: DONE (`AuthInterceptor` `PUBLISH_ROLES` and `ADMIN_ROLES` include `SUPERUSER`).
- `tests-service`: DONE (`SecuriteTests`, `ClientIdentite`, `Identite.verifierAccesResultat` allow `SUPERUSER`).
- `alertes-service`: DONE (`AdminInterceptor` and `CandidatInterceptor` allow `SUPERUSER`).
- `messagerie-service`: GAP FIXED (`UserClient.Role` enum was missing `SUPERUSER`, causing annuaire deserialization to fail for `SUPERUSER` users; added `SUPERUSER` + test in `UserClientTest`).
- `api-gateway`: DONE (pure WebFlux proxy; forwards `Authorization` header unchanged without blocking `SUPERUSER`).

## Deferred work

- None remaining for Phase 2: all gateway routes and frontend service URLs now use the dossier's `/api`/gateway contract via `lb://<service-name>` Eureka routes; messagerie is routed through the gateway (no more direct `http://localhost:8086`).

## Phase 2 (2026-12-01) decisions

- Eureka: every service (commun, offres, profils, entreprises, tests, alertes, messagerie) and api-gateway already had `spring-cloud-starter-netflix-eureka-client`, `spring.application.name`, and `eureka.client.service-url.defaultZone`; verified present, no change needed.
- Gateway: all routes consolidated to `lb://<service-name>` (Eureka), kept every existing route, added messagerie route, CORS restricted to `http://localhost:4200`, default port 8090 via `GATEWAY_PORT`.
- Frontend: messagerie calls switched from `http://localhost:8086` to the gateway (port 8090).
- Config Server: removed per user request (`config-service` module, `config-repo`, `spring-cloud-starter-config`, and README/context references removed). Services use local `application.yml` + environment variables.
- Swagger: gateway aggregates all 7 services' OpenAPI docs under `/swagger-ui.html`.
- Compose: `docker/mysql/init.sql` already creates all 7 schemas (commun_db, offres_db, profils_db, entreprises_db, tests_db, alertes_db, messagerie_db).

## Verification log (continued)

- 2026-12-04: `mvn -q test` green in all 8 backend modules (api-gateway + 7 services). Runtime E2E through the gateway on 8090 as `tester@swagger.tn`: created profile + CV, offer + application, alert + favorite, owned and non-owned companies with a published review, direct and group conversations + messages, a test attempt and a notification; `dryRun=true` returned the per-service counters and deleted nothing; the real reset returned 200, all per-user GETs became empty (`/api/applications`, `/api/alerts/me`, `/api/favorites/me`, `/api/conversations/me`, `/api/notifications`, `/api/results/me`) and the profile/owned offer/owned company became 404, while the non-owned company stayed with `noteMoyenne` recomputed to 0 and its user review removed; the account and login stayed available and a second reset was idempotent. `tests-service` initially answered 401 on `/internal/**` because the opaque-token chain ran before the token-validating controller; fixed by permitting `/internal/**` in `SecuriteTests`.
- 2026-12-04: `POST /api/dev/superuser/reset` now targets `swagger.tester.id` by default (`66` / `tester@swagger.tn` / `Tester`) and accepts an optional `userId`; no password or request body is needed. Verified through the gateway: the default dry run reported `userId=66` with 7 service reports, explicit `userId=66` matched, missing `confirm` returned 400, and a real run kept login at 200 while `/api/profiles/me` returned 404.

- 2026-12-01: `refactor(gateway): use Eureka lb routes` — gateway tests 10/10.
- 2026-12-01: `refactor(frontend): route messagerie through gateway` — `npm run build` OK.
- 2026-12-01: `feat(<service>): import config server` committed for tests-service, alertes-service, api-gateway, commun-service, profils-service, entreprises-service (each with `mvn -q test` green). Messagerie-service and offres-service config import could not be committed green because pre-existing uncommitted Phase 4/5 changes break their test compilation (offres: 54 constructor errors; messagerie: 6 test failures + 1 error).
- 2026-12-01: `docs: unified Swagger` — gateway tests 10/10.
- 2026-12-01: `docker compose config --quiet` OK; init.sql creates all 7 schemas.

## Verification log

- 2026-11-30: Merged `origin/chahd_Offre_Candidature` (`84fa29f`) into `main` as `03eb473` (`merge: chahd_Offre_Candidature`); no conflicts.
- 2026-11-30: `Frontend/npm run build` passed after the chahd merge.
- 2026-11-30: Backend `mvn -q test` passed in `offres-service`, `commun-service`, `api-gateway`, `config-service`, and `discovery-service` with the Byte Buddy config.
- 2026-11-30: Merged `origin/sarra_profil+cv` (`b2a8952`) into `main`; resolved gateway, app shell, and back-office conflicts as unions. Kept the committed frontend API URL at `http://localhost:8090`.
- 2026-11-30: `Frontend/npm run build` passed after the sarra merge; `mvn -q test` passed in `profils-service` and `api-gateway`.
- 2026-11-30: Merged `origin/Koussay_Test+Competences` (`ccbebc3`) into `main`; resolved gateway, README, app shell, and back-office conflicts as unions. Added the tests-service module, front-office test views, and back-office test management.
- 2026-11-30: `Frontend/npm run build` passed after the Koussay merge; `mvn -q test` passed in `tests-service`, `api-gateway`, and `profils-service`.
- 2026-11-30: Merged `origin/skander_entreprise+avis` (`0770826`) into `main`; resolved app shell, back-office, gateway, README, and env conflicts as unions. Added `entreprises-service`, public directory, company/review back-office screens, and RabbitMQ event support.
- 2026-11-30: `Frontend/npm run build` passed after the Skander merge; `mvn -q test` passed in `entreprises-service`, `api-gateway`, and `commun-service` (0 failures in surefire reports).
- 2026-11-30: Merged `origin/amir_alert+favoris` (`16236b3`) into `main`; resolved env, gateway, app shell, back-office, and README conflicts as unions. Added `alertes-service`, alert/favorite pages, admin tables, and CI workflow.
- 2026-11-30: `Frontend/npm run build` passed after the Amir merge; `mvn -q test` passed in `alertes-service` (16 tests) and `api-gateway` (10 tests).
- 2026-11-30: `docker compose config --quiet` passed after reconciling `compose.yaml` with the MySQL/phpMyAdmin profile.
- 2026-12-01: Merged `origin/attia_meriem_messagerie` into `main`; resolved `.gitignore`, gateway CORS/routes, app shell, and back-office conflicts as unions. Added `messagerie-service`, frontend messagerie/admin modules, and the commun annuaire API.
- 2026-12-01: `Frontend/npm run build` passed after the messagerie merge; `mvn -q test` passed in `messagerie-service`, `api-gateway`, and `commun-service`.

## Séparation des notifications vers Alertes

- Commun conserve l'authentification et les utilisateurs MySQL ; MongoDB et RabbitMQ sont retirés de ce module.
- Les consommateurs, l'API, le flux SSE, le journal admin et les repositories MongoDB des notifications sont déplacés dans Alertes. La gateway conserve les URL publiques et change leur destination.
- Alertes conserve PostgreSQL pour les alertes/favoris et réutilise MongoDB `commun_notifications`. Les noms historiques des files `commun.*` et les alias MongoDB sont préservés, sans migration des documents ni purge des files.
- La purge interne des données de notifications appartient maintenant à Alertes ; Commun ne purge plus de notifications.
- Offres conserve ses trois événements. Des logs `SYNC` sont ajoutés à la candidature, et Alertes journalise la réception RabbitMQ et la notification enregistrée. Le consumer OfferPublished accepte aussi le champ `offreId` émis par Offres.
- Validation : Offres (114 tests), Gateway (21), Alertes (47), Commun (28 tests isolés) réussis. Les deux tests de contexte Commun nécessitant la vraie base MySQL ne sont pas exécutés. Quatre exécutables reconstruits proprement, redémarrés et UP ; les six consumers RabbitMQ appartiennent à la connexion d'Alertes. Swagger expose les notifications dans Alertes et plus dans Commun ; les routes restent protégées (401 sans token).
- Guide professeur : `Documentation/OFFRES_COMMUNICATION_VALIDATION.md`. Une candidature réelle a confirmé le parcours synchrone Profils puis asynchrone ApplicationSubmitted jusqu'à la notification du recruteur. Les consommateurs doivent être activés au lancement d'Alertes (`MESSAGING_ENABLED=true`).

## Progress
- 68d25bc fix(auth,docker): provision Keycloak users, fix gateway JWT headers and add cross-platform startup scripts
- ed7300b docs: update French READMEs and add Keycloak/architecture Mermaid diagrams
- f95eee4 feat(frontend): add Keycloak login, Dockerfile and nginx config
- 01554a8 chore(compose): wire Keycloak issuer, gateway JWKS and service env vars
- d51111e docker(messagerie): validate Keycloak JWT and containerize messagerie-service
- 173648b docker(alertes): validate Keycloak JWT and containerize alertes-service
- 7904e1e docker(tests): validate Keycloak JWT and containerize tests-service
- 13b0911 docker(entreprises): validate Keycloak JWT and containerize entreprises-service
- 64632fa docker(profils): validate Keycloak JWT and containerize profils-service
- 6d36198 docker(offres): validate Keycloak JWT and containerize offres-service
- d0080eb docker(commun): validate Keycloak JWT and containerize commun-service
- b6897ee docker(discovery): containerize Eureka server
- 904b786 docs: record Keycloak infrastructure progress
- f5d575c infra: add Keycloak and full Docker Compose stack
- 492ec0b refactor(alertes): move notifications out of commun-service
- 9d2a791 fix(offres): require manual JWT authentication without SUPERUSER
- dea006d docs: touch readme
- 651bebe docs: log live notifications progress
- 24106c9 feat(admin): live RabbitMQ events panel
- a5acd45 feat(frontend): live notifications with toast, sound and title badge
- 37c5ec8 feat(gateway): pass notification stream through
- c96ff78 feat(commun): SSE stream for notifications
- 158d97d fix(mongo): align authenticated MongoDB URIs and init script
- 999bdc1 docs: finalize polyglot allocation and smoke notes
- ca4b281 test: use Testcontainers (mongo:7) for Mongo services

- 6dd40b8 docs: add polyglot todo checklist
- b539b3f docs: add remaining polyglot follow-ups
- 8a18e3e docs: record polyglot migration progress
- dfbc033 docs: align polyglot db config and migration notes
- 58a0816 feat(tests): migrate persistence to mongodb
- f694ddc feat(messagerie): migrate persistence to mongodb
- 3722c78 chore: align mongo init db names with services
- 7ba5c35 docs: align env and README with polyglot databases
- a14d44c docs: update polyglot migration progress and blockers
- 5771348 feat(commun): use numeric Mongo notification ids
- 4bff836 feat(offres): migrate persistence to PostgreSQL
- 3f582cb feat(entreprises): migrate persistence to PostgreSQL
- adc3d4f fix(swagger): persist Authorize across definitions and use one bearerAuth scheme
- 642be04 feat(commun): default SUPERUSER reset to tester 66 without password
- 8250ac1 feat(commun): SUPERUSER data reset endpoint
- 12b4259 feat(messagerie): internal purge of a user's data
- 2a06670 feat(tests): internal purge of a user's data
- 651cfd3 feat(entreprises): internal purge of a user's data
- 55e24ed feat(offres): internal purge of a user's data
- de0f972 feat(alertes): internal purge of a user's data
- 91bee72 feat(profils): internal purge of a user's data
- c6b2d7c feat(gateway): block internal purge routes and route dev reset
- 4d8d45d docs(swagger): unhide message and CV endpoints
- ceb0d49 feat(gateway): auto-auth for local Swagger calls
- 2fb9cd7 feat(commun): seed SUPERUSER test account for Swagger
- f8051db fix(messagerie): complete SUPERUSER bypass
- b74778f feat(messagerie): SUPERUSER bypass for role and ownership checks
- 589092d feat(alertes): SUPERUSER bypass for role and ownership checks
- fe292a3 feat(tests): SUPERUSER bypass for role and ownership checks
- 77e9bb6 feat(entreprises): SUPERUSER bypass for role and ownership checks
- 42bcad1 feat(profils): SUPERUSER bypass for role and ownership checks
- 5320be1 feat(offres): SUPERUSER bypass for role and ownership checks
- 700a62f feat(commun): add SUPERUSER role
- 4eccd78 refactor(commun): migrate to canonical /api paths
- 514f567 refactor(offres): migrate to canonical /api paths
- 3e7a4fc refactor(infra): remove config-server and fix offres-service build
- aa7a976 refactor(profils): migrate to canonical /api paths
- bdd5a88 refactor(entreprises): migrate to canonical /api paths
- c56dee7 refactor(alertes): migrate to canonical /api paths
- 34d438d refactor(messagerie): migrate to canonical /api paths
- d174ff0 docs: integration audit
- df1a956 feat(commun): add notification persistence and RabbitMQ consumers
- 03538a9 refactor(errors): standardize application/problem+json responses
- ae35231 fix(commun): update admin interceptor to /api/users/**
- 2614718 fix(offres): migrate internal client paths to /api
- 503739c fix(profils): migrate IdentityResolver path to /api/users/me
- 86a2b69 fix(tests): migrate ClientIdentite path to /api/users/me
- 4abcf5c fix(messagerie): migrate internal client paths to /api
- ec0af53 feat(frontend): wire notification bell to /api/notifications
- abd1170 feat(commun): add user role and active status endpoints
- 67f9d9f feat(entreprises): add GET /api/reviews/pending endpoint
- 6b0a9fc feat(messagerie): add conversation read and unread-count endpoints
- 6fbba80 feat(frontend): enforce role guards on restricted views
- 0f7213e docs: integration audit
- 1db3fb7 docs: update README for canonical /api and notifications
- 0335d58 chore(scripts): add end-to-end smoke test script
- 2fc41ca chore(scripts): add start-all and stop-all microservice runners
- 96de154 fix(offres): remove leftover spring-cloud-starter-config dependency
- 76425cb fix(scripts): load nvm Node 20+ for Angular dev server
- 4ea8a9e chore(gateway): move default port from 8080 to 8090
- 7050b38 fix(gateway): restore login routing and CORS on 8090
- 17cc424 fix(entreprises): reviews listing 500
- 3dba066 fix(entreprises): map avis columns, fix reviews listing
- 0fd47db fix(frontend): render company reviews from the /api response
- 70eac68 fix(messagerie): notify recipients on MessageSent
- cf1570a feat(profils): limit to 3 CVs
- 950f89f feat(offres): validate chosen CV on apply
- c6ad986 feat(frontend): CV picker in the application form
- ee09c27 fix(offres): correct tests-service URL and error mapping
- 29f45c2 refactor(frontend): clean up and make the top navigation responsive
- 961d97b fix(offres): status transitions and allowed-actions field
- 6632ae2 fix(frontend): recruiter decision actions, error details, double submit
- 775f020 feat(offres): publish ApplicationSubmitted and StatusChanged with notification data
- d8a98c7 feat(commun): notify candidate on status change and recruiter on new application
- c0ec8ee feat(frontend): notification links and bell for candidate and recruiter
- 17dc9a4 fix(tests): allow OpenAPI docs endpoint
- 4f9065f fix(openapi): add springdoc-openapi dependency to commun, profils, alertes
- 6ce44bc feat(frontend): add landing page
- a5bff22 chore(frontend): add landing page assets and ignore runtime uploads
- 5f98101 merge: Koussay_Test+Competences update
- 3657398 feat(messagerie): richer MessageSent event data
- 766ffe9 fix(commun): notify only recipients and group message notifications
- 6dc0410 feat(alertes): migrate to PostgreSQL
- 83f3a24 feat(commun): store notifications in MongoDB
- 97cf091 docs: document polyglot persistence
- 29eaffe fix(auth): consistent JWT secret across services and 401 handling
- 3e52b30 fix(swagger): use gateway server URL, bearer auth and CORS for Try it out

## Persistance polyglotte (2026-12-03, mise à jour 2026-12-05)

- Allocation cible (8 DB) : PostgreSQL `offres_db` (offres), `entreprises_db` (entreprises), `alertes_db` (alertes) ; MongoDB `messagerie_db` (messagerie, **non migré**), `notifications_db` (notifications commun, **nom logique visé**), `tests_db` (tests, **non migré**) ; MySQL inchangé `commun_db` (utilisateurs/auth) et `profils_db` (profils).
- **Fait** : `entreprises-service` -> PostgreSQL 16 (`entreprises_db`, `POSTGRES_*`, H2 PG-mode en test). Smoke gateway 8090 : liste/création entreprise, avis, modération PUBLIE, `noteMoyenne` recalculée.
- **Fait** : `offres-service` -> PostgreSQL 16 (`offres_db`, `POSTGRES_*`, H2 PG-mode en test) en conservant JPA/règles métier. Smoke gateway 8090 : création BROUILLON + publication + liste ; tables `offres`/`candidatures` présentes.
- **Fait** : `alertes-service` déjà sur PostgreSQL 16 (`alertes_db`) (branche existante).
- **Fait** : `commun-service` notifications/`processed_events` sur MongoDB ; utilisateurs/auth restent MySQL/JPA. Ids notification rendus **numériques** (`Long`) via compteur atomique `$inc` `counters` (pas d'ObjectId exposé) ; `processed_events` dédupliqué par `eventId` (clé/index unique).
- **Fait (2026-12-06, suite)** : `messagerie-service` -> MongoDB (`messagerie_db`, Spring Data Mongo, UUID `String` IDs conservés tels quels; index participants/`conversationId+date`; Signalement/AuditLog/SuspensionEnvoi aussi en Mongo; tests adaptés même assertions). `tests-service` -> MongoDB (`tests_db`, `Question` embarquée dans `TestTechnique`, IDs numériques `Long` via compteur atomique `counters`, tentatives atomiques par index unique `(testId,candidatId,tentative)` + retry + test concurrence conservé).
- **Carte DB finale (split 3/3/2)** : PostgreSQL = `offres_db` (offres), `entreprises_db` (entreprises), `alertes_db` (alertes). MongoDB = `commun_notifications` (notifications commun), `messagerie_db` (messagerie), `tests_db` (tests/résultats). MySQL = `commun_db` (auth/users), `profils_db` (profils).
- Infra : `compose.yaml` + `docker/postgres/init.sql` (offres/entreprises/alertes) + `docker/mongo/init.js` (messagerie/commun_notifications/tests). `.env.example`/`README` alignés. Conteneurs existants réutilisés ; MySQL/RabbitMQ inchangés.
- Données existantes non migrées ; anciens schémas MySQL conservés. Aucune modification API/JSON/enums/codes/ports/gateway/CORS/JWT/RabbitMQ/Frontend. Vérification : 8/8 modules backend `mvn -q test` PASS, `Frontend npm run build` PASS. Smoke (services directs + Mongo réel, auth JWT mocké) : messagerie create/list conversation+message avec IDs UUID string conservés ; tests create/list + 4 soumissions => 200/200/200 puis 409 limite 3 tentatives. Smoke gateway/Eureka complet non rejoué (discovery/gateway non démarrés dans cette session).
- Tests Mongo (messagerie-service, tests-service) : Testcontainers `mongo:7` (`@ServiceConnection`) => `mvn test` requiert Docker en fonctionnement. CI GitHub Actions (`ubuntu-latest`) dispose de Docker, workflow inchangé.
- 2026-12-07: Messagerie IDs restent des UUID `String` (Mongo ObjectId-like UUID) pour conversations/messages/signalements/audit/suspensions. Les consommateurs (Angular types/routes, lien notification `/messagerie/{id}`, événement MessageSent `conversationId/messageId`) traitent les ids comme des chaînes opaques; aucun `parseInt/Number` sur ces ids côté frontend.

### Audit allocation (2026-12-07)
- DONE PostgreSQL: `offres-service` (`offres_db`, JPA/Postgres, converter compétences, purge interne, expiry job, validations/événements conservés).
- DONE PostgreSQL: `entreprises-service` (`entreprises_db`, JPA/Postgres, noteMoyenne recalculée sur avis PUBLIE, unique avis (company,user), une entreprise par recruteur, purge interne).
- DONE PostgreSQL: `alertes-service` (`alertes_db`, JPA/Postgres, motsCles converter, max 5 actives 422, favoris uniques, OfferPublished->AlertMatched, purge interne).
- DONE MongoDB: `messagerie-service` (`messagerie_db`, UUID String ids conservés, index participants/conversationId+date, purge interne).
- DONE MongoDB: `tests-service` (`tests_db`, ids Long compteur atomique, tentatives uniques (testId,candidatId,tentative), purge interne).
- DONE MongoDB: notifications `commun-service` (`commun_notifications`, users/auth restent MySQL; `@EnableJpaRepositories`/`@EnableMongoRepositories` séparés; ids Long compteur; index (userId,lu,date desc); `processed_events` unique eventId; purge interne).
- DONE MySQL: users/auth `commun-service` (`commun_db`), `profils-service` (`profils_db`).
- MISSING: aucun (allocation cible conforme au code).

### Smoke gateway 8090 (2026-12-07, session partielle)
- OK (gateway 8090 + Eureka): register/login, `GET /api/users/me`.
- OK (MySQL profils): POST /api/profiles + upload CV PDF (`/api/profiles/me/cv`).
- OK (Postgres): create company (SUPERUSER), publish offer, apply with cvId, status transitions RECUE->PRESELECTIONNEE->ENTRETIEN_PLANIFIE->ACCEPTEE.
- OK (Mongo notifications): notification APPLICATION_RECEIVED reçue côté recruteur via gateway.
- BLOQUANT (préexistant, pas polyglot): mismatch bindings RabbitMQ — offres publie routing keys `OfferPublished`/`StatusChanged`/`ApplicationSubmitted` vers queues `skillmatch.offres.*` alors que alertes consomme `alertes.offer-published` (routing `offer.published`) et commun consomme `commun.*`; résultat: `alertes.offer-published` 0 consumer, `skillmatch.offres.StatusChanged` messages non consommés, notifications candidat status-change non livrées.
- BLOQUANT (env): `messagerie-service` instance en cours rejette JWT HS384 (clé 344 bits < 384) => smoke messagerie/conversation non terminé via gateway; `tests-service` non démarré dans la stack en cours. Tests unitaires Mongo des 2 services passent (Testcontainers).
- Non rejoué sur cette stack: alert/favorite/AlertMatched bout-en-bout, review+noteMoyenne via gateway, test/admin/submit 409, reset dryRun/real (endpoint présent, tests commun OK), Swagger agrégé complet.

### TODO (polyglot restant)
- [ ] Migrer les données existantes MySQL -> MongoDB/PostgreSQL si un environnement contient déjà des données.
- [ ] Rejouer smoke bout-en-bout via gateway `8090` + Swagger agrégé avec stack complète (discovery + gateway + services + DBs) après correction bindings RabbitMQ + secret JWT cohérent (>=384 bits pour HS384) + démarrage tests/messagerie.
- [x] Testcontainers Mongo activé pour `messagerie-service`/`tests-service` (Docker requis pour `mvn test`).

No MySQL data migrated (new databases start empty, recreate data with swagger_test_bodies.txt); old MySQL schemas untouched.

## Koussay update review (2026-12-03)

New commit on `origin/Koussay_Test+Competences` after the first merge: `7de348f feat(skillmatch): intégrer Eureka et Swagger à la passerelle` (the only commit not already in `main` per `git cherry`).

Accepted (SAFE, tests-service):
- Swagger `@Operation`/`@ApiResponse`/`@Tag` annotations plus the new `OpenApiTests` bearerAuth definition on the tests-service controllers.
- Re-exposed the previously `@Hidden` tests controllers/endpoints so `/api/tests`, `/api/tests/{id}/definition`, `/api/tests/{testId}/submit`, `/api/results/me`, and `/api/results/check` appear in the tests-service OpenAPI contract.
- `springdoc` block in `tests-service/application.yml` (`paths-to-match: /api/**`).
- New public-Swagger test in `DemarrageServiceTest`, the `SecuriteTests` Swagger permit, and the `backoffice-tests.css` responsive tweak.

Rejected (PROTECTED, main wins):
- `.env.example`, `README.md`, `Backend/README.md`, `Backend/api-gateway/README.md`, `Frontend/README.md`, `Backend/tests-service/README.md` (ports/run docs; the branch still referenced `8080`/`/skillmatch`, main uses `8090` and canonical `/api`).
- `api-gateway/pom.xml`, `api-gateway/application.yml`, `ApiGatewayApplicationTests` (main already has Eureka `lb://` routes and aggregated springdoc; the branch duplicated them with a different `/v3/api-docs/tests-service` naming).
- `discovery-service/*` (main already tracks a richer discovery-service; the branch re-added an older copy).
- `tests-service/pom.xml` (main already adds springdoc `2.6.0`).
- `tests-service/application.yml` Eureka/RabbitMQ entries (kept main `register/fetch=false` defaults and RabbitMQ `5673` credentials; only the `springdoc` block was kept).
- `Frontend/src/app/app.css` (protected app-shell file; the branch media-query nav tweak was dropped).

Adapted to main's contract:
- Kept `SecuriteTests` `/api/results/check` at `CANDIDAT,RECRUTEUR,ADMIN` (required by the Offres required-test check on apply); the branch had restricted it back to `RECRUTEUR,ADMIN`.
- Kept main's `Identite.verifierAccesResultat` principal check on `/api/results/check`, annotated with `@Parameter(hidden = true)`.
- Kept main's existing `/v3/api-docs/**`, `/swagger-ui/**` permit rules.

### Status transition decision (2026-12-03)
- Kept the existing `PUT /api/applications/{id}` and `GET /api/applications` endpoints in `offres-service` rather than adding parallel `/status`, `/me`, or `/offers/{id}/applications` routes; added `transitionsAutorisees` to `CandidatureResponse` and named the current and requested status in 409 `problem+json` details while keeping the strict `RECUE -> PRESELECTIONNEE -> ENTRETIEN_PLANIFIE -> ACCEPTEE` cycle.

## Audit 2026-12-01

- [x] **Eureka** (`commun`, `offres`, `profils`, `entreprises`, `tests`, `alertes`, `messagerie`, `api-gateway` have `eureka-client`, `spring.application.name`, `defaultZone`): **DONE**
- [x] **Config Server** (removed per user decision; local `application.yml` + env vars used across all services): **DONE**
- [x] **Gateway** (`lb://` routes, messagerie route, no frontend `localhost:8086` call, `GATEWAY_PORT` default `8090`, unified Swagger): **DONE**
- [x] **Paths** (all 20 controllers, gateway routes, internal REST clients, and interceptors use canonical `/api/...` paths): **DONE**
- [x] **Errors** (`application/problem+json` `ProblemDetail` `GlobalExceptionHandler` present in all 7 backend services): **DONE**
- [x] **Events & Notifications** (envelope, queues, idempotency, `Notification` entity/API/consumers in `commun-service`, Angular notification bell wired to `/api/notifications`): **DONE**
- [x] **Phase 5 — Offres** (recommended score, application validation chain, 503 fallbacks, `/api` internal clients): **DONE**
- [x] **Phase 5 — Profils** (PDF <= 5 MB, completeness, `TestPassedConsumer`, `/api/users/me` resolver): **DONE**
- [x] **Phase 5 — Tests** (hide solutions, submit, results, `/api/users/me` client): **DONE**
- [x] **Phase 5 — Entreprises** (companies CRUD, reviews, moderation, `GET /api/reviews/pending`): **DONE**
- [x] **Phase 5 — Alertes** (max 5 active, `PUBLIEE` favorites, `OfferPublishedListener`): **DONE**
- [x] **Phase 5 — Messagerie** (participants, edit unread, `MessageEnvoye`, `PUT /api/conversations/{id}/read` & `GET /api/conversations/{id}/unread-count`, `/api` clients): **DONE**
- [x] **Phase 5 — Commun** (`PUT /api/users/{id}/role`, `PUT /api/users/{id}/active`, admin interceptor on `/api/users/**`): **DONE**
- [x] **Phase 5 — Frontend role guards** (explicit view/action guards for unauthorized roles): **DONE**
- [x] **Phase 6** (`scripts/smoke.sh`, `README.md`, CI): **DONE** — `scripts/smoke.sh`, `README.md`, and `.github/workflows/ci.yml` present

## Audit notifications

- `commun-service` entité `Notification` et endpoints `GET /api/notifications`, `PUT /api/notifications/{id}/read`, `PUT /api/notifications/read-all`, contrôle 403 destinataire : **FAIT** (champ optionnel `lien` **MANQUANT**).
- Échange RabbitMQ `skillmatch.events` et idempotence `processed_events` (`eventId`) : **FAIT**.
- Enveloppe `{eventId, type, occurredAt, source, data}` dans `offres-service` (`EvenementOffres`) : **PARTIEL** (utilise `date`/`donnees` sans `source`, `StatutChange` sans `titreOffre`).
- Publication `ApplicationSubmitted` et `StatusChanged` (`AFTER_COMMIT`, sans bloquer la transaction) : **FAIT** (`log.error` -> à passer en `log.warn`).
- Consommateurs `commun-service` (`NotificationEventListener`, `NotificationService`) : **PARTIEL** (`ApplicationSubmitted` queue/binding/listener **MANQUANT** ; `StatusChanged` ne gère pas encore les messages par statut ni le routage vers `recruteurId` pour `RETIREE`).
- Cloche Angular (`app.html`, `app.ts`, `notification.service.ts`) : **PARTIEL** (badge/liste/read/read-all présents ; **MANQUANT** : masquage visiteur non connecté, polling 30 s, états chargement/erreur, style lu/non lu, date relative, navigation via `lien`).

