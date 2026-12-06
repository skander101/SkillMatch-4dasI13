# SkillMatch

Plateforme de mise en relation entre candidats et recruteurs, construite en microservices dans le cadre du projet AWD de la filière 4DAS (Data & AI) à ESPRIT.

> Validation intermédiaire — séance 4. Le projet reste en cours : ce dépôt contient la conception, la structure, la répartition du travail et les premières tranches fonctionnelles fusionnées sur `main` et `skander_entreprise+avis`.

## Problématique

Les candidats ont du mal à identifier les offres réellement adaptées à leur profil, tandis que les recruteurs reçoivent de nombreuses candidatures peu qualifiées. SkillMatch centralise les offres, les profils, les tests techniques, les avis d'entreprises, les alertes et la messagerie dans une plateforme unique.

## Acteurs

- **Candidat** : crée son profil et son CV, consulte les offres, postule, passe des tests, sauvegarde des offres et définit des alertes.
- **Recruteur** : publie des offres, consulte les candidatures, planifie des entretiens et échange avec les candidats.
- **Administrateur** : modère les avis et supervise la plateforme.

## Storytelling et ODD


## Fonctionnalités principales

- Authentification JWT et gestion des rôles.
- Gestion des offres et des candidatures avec suivi de statut.
- Recommandation d'offres calculée à partir du profil du candidat.
- Gestion du profil, du CV, des compétences et des badges.
- Tests techniques avec correction automatique et limite de tentatives.
- Avis sur les entreprises avec modération.
- Alertes emploi et offres sauvegardées.
- Messagerie entre candidats et recruteurs.
- Notifications temps réel persistées dans `commun-service` via RabbitMQ.

## Architecture globale

L'application suit une architecture microservices :

- un **API Gateway** expose l'API publique (`/api/**`) et transmet les JWT aux services qui les valident ;
- **Eureka** assure la découverte des services (`discovery-service`) et chaque service charge sa configuration locale (`application.yml` + variables d'environnement) ;
- six **microservices métier** indépendants ;
- un **service commun** pour l'authentification, l'annuaire et les notifications ;
- **RabbitMQ dans Docker** pour les événements asynchrones, configuré dans [`compose.yaml`](compose.yaml). Démarrage depuis la racine : `docker compose up -d --wait rabbitmq`. Le profil `mysql` peut aussi fournir MySQL et phpMyAdmin. Voir le [guide RabbitMQ](Backend/offres-service/RABBITMQ.md).
- persistance polyglotte : **MySQL** pour la majorité des services, **PostgreSQL 16** pour `alertes-service` et **MongoDB 7** pour les notifications de `commun-service` (une base distincte par service) ;
- un **frontend** unique qui consomme l'API via la gateway.

Le schéma d'architecture complet et les autres diagrammes se trouvent dans [`Documentation/Diagrams/`](Documentation/Diagrams/).

## Microservices

| Microservice | Port | Base de données | Responsabilité |
|---|---:|---|---|
| `offres-service` | 8081 | `offres_db` (PostgreSQL) | Offres, candidatures, recommandation et statuts |
| `profils-service` | 8082 | `profils_db` (MySQL) | Profils, CV, compétences, expériences et badges |
| `entreprises-service` | 8083 | `entreprises_db` (PostgreSQL) | Entreprises et avis modérés |
| `tests-service` | 8084 | `tests_db` (MySQL, migration Mongo cible) | Tests techniques, résultats et tentatives |
| `alertes-service` | 8085 | `alertes_db` (PostgreSQL) | Alertes emploi et offres sauvegardées |
| `messagerie-service` | 8086 | `messagerie_db` (MySQL, migration Mongo cible) | Conversations et messages |
| `commun-service` | 8087 | `commun_db` (MySQL, identité) + `commun_notifications` (MongoDB) | Utilisateur, authentification JWT, annuaire et notifications |
| `api-gateway` | 8090 | — | Routage auth/utilisateurs, offres, profils/CV, tests et entreprises/avis ; validation JWT dans les services |
| `discovery-service` | 8761 | — | Serveur Eureka |
| `Frontend` | 4200 | — | Interface candidat, recruteur et administrateur |

> **Gateway dev port is 8090. Do not use 10080: browsers block it (restricted port list), requests fail with status 0 even though curl works.**

> **Swagger auto-auth (dev uniquement) :** en local, `api-gateway` injecte automatiquement un JWT `SUPERUSER` (`tester@swagger.tn`) pour les appels émis depuis Swagger UI sur `http://localhost:8090` (`Referer` `/webjars/swagger-ui` ou `/swagger-ui`, adresse loopback uniquement, sans `Authorization` existant ; les appels Angular `localhost:4200` et externes ne sont pas touchés). Désactiver avant toute démo ou déploiement avec `swagger.dev-auth.enabled=false` (gateway) et `swagger.tester.enabled=false` (`commun-service`, désactivés par défaut sous le profil `prod`).

> **Réinitialisation des données SUPERUSER (dev uniquement) :** un compte `SUPERUSER` authentifié peut appeler `POST /api/dev/superuser/reset?confirm=true&dryRun=false` sur `http://localhost:8090`. Par défaut, l'endpoint cible le compte `66` (`tester@swagger.tn`, `Tester`) ; `userId` permet de choisir un autre compte. Aucun mot de passe n'est demandé dans la requête. L'endpoint supprime, dans tous les microservices, les données liées à ce compte (profil/CV, offres et candidatures, entreprise et avis, résultats de tests, alertes/favoris, conversations/messages/audits, notifications) tout en conservant la ligne `utilisateurs` (email, mot de passe, rôle). Utiliser `dryRun=true` pour obtenir les compteurs sans rien supprimer. L'endpoint n'existe que si `swagger.tester.enabled=true` (`commun-service`), et la gateway bloque toujours les routes `/internal/**` utilisées en interne.

### Persistance polyglotte

| Base | Moteur | Port hôte | Conteneur Compose | Utilisée par |
|---|---|---:|---|---|
| `offres_db`, `entreprises_db`, `alertes_db` | PostgreSQL 16 | 5432 | `postgres` | Offres, entreprises, alertes |
| `commun_notifications` (notifications) ; `messagerie_db`, `tests_db` (cibles) | MongoDB 7 | 27017 | `mongo` | Notifications commun (messagerie/tests : migration cible) |
| `commun_db`, `profils_db` (+ `messagerie_db`, `tests_db` historiques) | MySQL 8.0 | 3306 | XAMPP ou `mysql` (profil `mysql`) | Auth/utilisateurs, profils, et bases messagerie/tests tant que non migrées |
| Événements | RabbitMQ 4 | 5673 (UI 15673) | `rabbitmq` | Tous les services |

`commun-service` conserve les utilisateurs/auth sur MySQL (`commun_db`) ; seules les notifications + l'idempotence sont sur MongoDB. `messagerie-service` et `tests-service` ne sont pas encore migrés vers MongoDB sur cette branche (voir `Documentation/INTEGRATION_NOTES.md`). Anciennes données MySQL non migrées / non supprimées.

```bash
docker compose up -d --wait postgres mongo rabbitmq
# Variante sans XAMPP : ajouter MySQL et phpMyAdmin
docker compose --profile mysql up -d --wait
```

PostgreSQL et MongoDB sont initialisés automatiquement par Compose. Les services doivent démarrer après que les bases sont `healthy`.

Le détail des contrats, des entités, des appels synchrones et des événements est dans [`Backend/README.md`](Backend/README.md).

Le frontend consomme l’authentification, la gestion des utilisateurs et le service Tests & Compétences via la passerelle. Le parcours des tests est disponible dans le frontoffice et dans le backoffice administrateur. Les instructions de démarrage figurent dans le [README du frontend](Frontend/README.md#tests--compétences).

Le service `entreprises-service` fournit le CRUD de l'entité `Entreprise`, la publication et la modération des avis avec recalcul de la moyenne, ainsi que les événements RabbitMQ `AvisModere` (publié) et `ProfileUpdated` (consommé). Les routes `/api/companies/**` et `/api/reviews/**` passent par la gateway sur `http://localhost:8090` et sont protégées par JWT : lecture publique, publication par `CANDIDAT`/`RECRUTEUR`, modération et CRUD entreprise par `ADMIN`. Swagger unifié est disponible sur `http://localhost:8090/swagger-ui.html` via la gateway (et directement sur `http://localhost:8083/swagger-ui.html`). Le frontend est désormais connecté à ces routes : le back office `ADMIN` gère entreprises et modération, tandis que le site public affiche l'annuaire filtrable et les avis `APPROUVE` et permet à un `CANDIDAT`/`RECRUTEUR` connecté de publier un avis. Le scénario de vérification complet est dans [`Backend/README.md`](Backend/README.md#scénario-de-vérification-complet-curl) et automatisé via `scripts/smoke.sh`.

## Technologies

- Java 17, Spring Boot 3.3.x, Spring Cloud 2023.x
- Spring Data JPA, Spring Data MongoDB, Spring Web, Spring AMQP
- MySQL sous XAMPP
- PostgreSQL 16
- MongoDB 7
- RabbitMQ
- API Gateway, Eureka
- JWT
- springdoc-openapi et Swagger UI pour la documentation des API
- Angular et TypeScript pour le frontend
- Docker Compose pour PostgreSQL, MongoDB, RabbitMQ et les outils d'infrastructure
- Git et GitHub pour la gestion de version

## Structure du dépôt

```text
skillmatch-4das16-gX/
├── Backend/
│   ├── README.md
│   ├── _template-service/
│   ├── offres-service/
│   ├── profils-service/
│   ├── entreprises-service/
│   ├── tests-service/
│   ├── alertes-service/
│   ├── messagerie-service/
│   ├── commun-service/
│   ├── api-gateway/
│   └── discovery-service/
├── Frontend/
├── Documentation/
│   ├── Presentation/
│   ├── Diagrams/
│   └── Technical-Document/
└── README.md
```

Les dossiers de microservices sont créés par leurs responsables sur leurs branches respectives, puis fusionnés dans `main` via des pull requests.

## Prérequis

- JDK 17
- Maven 3.9+
- Node.js 20+ et npm
- Angular CLI
- XAMPP avec MySQL démarré sur le port 3306
- Docker (PostgreSQL, MongoDB et RabbitMQ via Compose)
- Git

## Démarrage local

1. Démarrer MySQL dans XAMPP et créer les bases `offres_db`, `profils_db`, `entreprises_db`, `tests_db`, `messagerie_db` et `commun_db` (ou utiliser le profil `mysql` de Compose).
2. Démarrer PostgreSQL, MongoDB et RabbitMQ : `docker compose up -d --wait postgres mongo rabbitmq` (UI RabbitMQ sur http://localhost:15673, `skillmatch`/`skillmatch-local` par défaut). `alertes_db` et `commun_notifications` sont créées automatiquement.
3. Copier `.env.example` vers `.env` et adapter les valeurs locales.
4. Démarrer `discovery-service`, les microservices, puis `api-gateway` une fois les bases `healthy`.
5. Démarrer le frontend avec `npm install` puis `npm start` (ou `ng serve`).

Chaque service est un projet Maven indépendant. Depuis son dossier :

```bash
mvn spring-boot:run
```

### Démarrage minimal : authentification, back office et entreprises

Pour utiliser uniquement l’authentification, démarrer MySQL, `commun-service`, `api-gateway` et le frontend. Pour le parcours entreprises/avis, démarrer aussi `entreprises-service`.

```bash
cp .env.example .env
set -a; . ./.env; set +a
```

Puis, dans quatre terminaux distincts :

```bash
cd Backend/commun-service && mvn spring-boot:run
```

```bash
cd Backend/api-gateway && mvn spring-boot:run
```

```bash
cd Frontend && npm install && npm run dev
```

```bash
cd Backend/entreprises-service && mvn spring-boot:run
```

Spring Boot ne lit pas automatiquement le fichier `.env` : les variables doivent être exportées dans chaque terminal ou définies dans l'IDE. Les bases `commun_db` et `entreprises_db` sont créées au premier démarrage si l'utilisateur MySQL dispose du droit `CREATE`.

`entreprises-service` est routé par la gateway sur `http://localhost:8090` ; Swagger et le health restent accessibles directement sur `http://localhost:8083`. Les événements utilisent l'exchange `skillmatch.events` ; le listener `ProfileUpdated` est désactivé par défaut, donc le service démarre sans RabbitMQ et la publication d'`AvisModere` journalise les erreurs broker sans annuler la modération. L'enregistrement Eureka est désactivé par défaut en local.

## Organisation Git

- `main` contient le socle commun et les fonctionnalités validées.
- Chaque membre travaille sur une branche dédiée, par exemple `feature/<service>` ou `skander_entreprise+avis`.
- Les pull requests sont relues avant fusion.
- Chaque microservice possède un premier commit clair créé par son responsable.

Voir [`CONTRIBUTING.md`](CONTRIBUTING.md) pour les conventions détaillées.

## Équipe et répartition

| Membre | Microservice / responsabilité | Branche |
|---|---|---|
| Membre 1 | Offres & Candidatures | `feature/offres-service` |
| Membre 2 | Profils & CV | `feature/profils-service` |
| Membre 3 | Entreprises & Avis | `skander_entreprise+avis` |
| Membre 4 | Tests & Compétences | `feature/tests-service` |
| Membre 5 | Alertes & Favoris | `feature/alertes-service` |
| Membre 6 | Messagerie | `feature/messagerie-service` |

Les six membres se répartissent également les briques du service commun : authentification, notifications, API Gateway, Eureka et configuration, Docker Compose et CI, layout et login du frontend.

## Planning

| Semaine | Objectif |
|---|---|
| S1 | Conception, Git, diagrammes, document technique, présentation de la séance 4 |
| S2–S4 | Développement des microservices métier et du service commun |
| S3–S5 | Développement du frontend |
| S5 | Intégration REST et RabbitMQ |
| S6 | Tests et corrections |
| S7 | Documentation finale, démonstration et soutenance |

## Documentation

- [Documentation](Documentation/README.md)
- [Présentation](Documentation/Presentation/README.md)
- [Diagrammes](Documentation/Diagrams/README.md)
- [Document technique](Documentation/Technical-Document/README.md)
- [commun-service](Backend/commun-service/README.md)
- [entreprises-service](Backend/entreprises-service/README.md)
- [api-gateway](Backend/api-gateway/README.md)
- [Frontend](Frontend/README.md)
