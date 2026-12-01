# api-gateway

Passerelle Spring Cloud Gateway de SkillMatch.

## Rôle

- Point d'entrée HTTP du frontend : `http://localhost:8080`.
- Route les appels d'authentification vers `commun-service` sur `http://localhost:8087`.
- Route le catalogue, les soumissions et les résultats vers `tests-service` sur `http://localhost:8084`.
- Route les appels entreprises et avis vers `entreprises-service` sur `http://localhost:8083`.
- Autorise les requêtes CORS en développement ; à restreindre en production.

## Routes actuelles

| Route | Destination |
|---|---|
| `/skillmatch/auth/**` | `commun-service` |
| `/skillmatch/utilisateurs/**` | `commun-service` |
| `/skillmatch/offres/**` | `lb://offres-service` via Eureka |
| `/skillmatch/candidatures/**` | `lb://offres-service` via Eureka |
| `/skillmatch/profiles/**` | `profils-service` |
| `/skillmatch/cvs/**` | `profils-service` |
| `/api/tests`, `/api/tests/**`, `/api/results/me`, `/api/results/check` | `tests-service` |
| `/skillmatch/entreprises/**` | `entreprises-service` |
| `/skillmatch/avis/**` | `entreprises-service` |
| `/skillmatch/alerts/**`, `/skillmatch/favorites/**` | `alertes-service` (`ALERTES_SERVICE_URL`, défaut `http://localhost:8085`) |
| `/offres/v3/api-docs` | `lb://offres-service/v3/api-docs` via Eureka et `SetPath` |

## Swagger unifié (Offres et candidatures)

Springdoc 2.6.0 est utilisé avec Spring Boot 3.3.5 : starter WebMVC dans
Offres, starter WebFlux dans Gateway. Toute la configuration applicative
reste dans les fichiers `application.yml`.

Après démarrage des dépendances et des services :

- Swagger unifié : http://localhost:8080/swagger-ui.html
- Documentation Offres via Gateway : http://localhost:8080/offres/v3/api-docs
- Swagger direct Offres : http://localhost:8081/swagger-ui.html
- Documentation directe : http://localhost:8081/v3/api-docs

La route de documentation utilise toujours Eureka (`lb://offres-service`),
même si `OFFRES_SERVICE_URL` force une adresse pour les routes métier.
Vérifier que l'instance `OFFRES-SERVICE` est enregistrée dans Eureka.

Sélectionner **Offres**, puis **Authorize** et coller uniquement le JWT
(sans le préfixe `Bearer`, ajouté automatiquement). Utiliser un token valide
obtenu par le mécanisme d'authentification existant. Les contrôles JWT et de
rôle restent exécutés dans Offres ; l'accès à la documentation est public.

Avec **Try it out**, appeler par exemple `GET /skillmatch/offres` :
la **Request URL** doit commencer par `http://localhost:8080/skillmatch/`.
Le serveur OpenAPI relatif `/` conserve l'origine de Swagger UI et fonctionne
aussi en accès direct sur 8081. Aucun appel interorigine vers 8081 n'est nécessaire
depuis le Swagger unifié ; la configuration CORS existante est conservée.
Sans JWT, les endpoints métier doivent conserver leur refus d'authentification.

Pour intégrer un autre microservice ultérieurement, ajouter sa route de
documentation avec `SetPath`, puis une entrée dans `springdoc.swagger-ui.urls`.
Seul Offres est actuellement déclaré dans cette liste.

Validation de l'ajout Swagger : `mvn -B -o test` réussi dans les deux modules
(95 tests Offres, 9 tests Gateway). `OpenApiTest` charge Springdoc et les vrais
contrôleurs avec les services métier simulés : JSON OpenAPI, chemins, schéma
Bearer, serveur relatif et ressources Swagger UI. `GatewayRoutesTest` vérifie
le transport HTTP et `SetPath` avec une découverte locale de test à la place
d'Eureka. Ces tests ne remplacent pas le parcours navigateur avec un JWT réel,
MySQL et les services déployés.

## Entreprises et avis

Les routes entreprises et avis sont disponibles via la gateway. Les endpoints protégés exigent un JWT ; la gateway ne valide pas les tokens elle-même, elle transmet l'en-tête `Authorization` aux services.

Le frontend consomme ces routes pour ses deux flux : le back office `ADMIN` utilise `GET`/`POST`/`PUT`/`DELETE /skillmatch/entreprises/**` et `PUT`/`DELETE /skillmatch/avis/**` pour la modération, tandis que le site public utilise `GET /skillmatch/entreprises` et `GET /skillmatch/entreprises/{id}/avis` sans token et `POST /skillmatch/entreprises/{id}/avis` avec le JWT d'un `CANDIDAT` ou `RECRUTEUR`. Le corps de publication est uniquement `{"note":4,"commentaire":"..."}` : l'auteur est déduit du JWT. Le scénario complet ADMIN provisionné / inscription candidat / création / avis / modération / moyenne est dans [`Backend/README.md`](../README.md#scénario-de-vérification-complet-curl) ; il s'exécute avec `GATEWAY=http://localhost:8090` si le port `8080` est occupé.

## Configuration

- Port : `8080`
- Nom Spring : `api-gateway`
- Fichier : `src/main/resources/application.yml`

Variables possibles :

- `SERVER_PORT`
- `COMMUN_SERVICE_URL`
- `OFFRES_SERVICE_URL` (par défaut `lb://offres-service`, découvert via Eureka)
- `PROFILS_SERVICE_URL` (par défaut `http://localhost:8082`)
- `TESTS_SERVICE_URL` (par défaut `http://localhost:8084`)
- `ENTREPRISES_SERVICE_URL` (par défaut `http://localhost:8083`)
- `ALERTES_SERVICE_URL` (par défaut `http://localhost:8085`)
- `EUREKA_URL`, `EUREKA_REGISTER`, `EUREKA_FETCH`

## Démarrage

```bash
cd Backend/api-gateway
mvn spring-boot:run
```

Si le port `8080` est déjà occupé, l'arrêter ou lancer la passerelle avec :

```bash
SERVER_PORT=8090 mvn spring-boot:run
```

Puis adapter `Frontend/src/environments/environment.development.ts`.

Pour l'authentification et les utilisateurs, la validation JWT est faite dans
`commun-service` via `/skillmatch/auth/me` et un intercepteur ADMIN sur
`/skillmatch/utilisateurs/**`. La Gateway ne valide pas les tokens elle-même.

Pour les offres et candidatures, `offres-service` vérifie localement le JWT,
puis résout l'identité via le service commun. La Gateway transmet le chemin,
les paramètres, le corps et l'en-tête Authorization sans les modifier.
Définir le même `JWT_SECRET` dans les deux services métier ; la Gateway
n'a pas besoin de cette clé. Démarrer MySQL, discovery-service, commun-service, offres-service,
puis la Gateway pour utiliser les CRUD via `http://localhost:8080/skillmatch`.

Eureka découvre aussi le port temporaire 18081 d'Offres : aucune modification
de route n'est nécessaire. Ne pas définir `OFFRES_SERVICE_URL` pour utiliser
la découverte ; cette variable permet encore de forcer une adresse directe.
Les ports officiels restent 8080 et 8081. La Gateway n'utilise pas RabbitMQ ;
Offres publie ses événements selon [ce guide](../offres-service/RABBITMQ.md).
Config Server reste inactif.
Voir [le guide Eureka](../discovery-service/README.md).

Le service commun valide les JWT via `/skillmatch/auth/me`. Le service Tests utilise ce point d’accès pour identifier l’utilisateur puis vérifie les rôles requis pour chaque opération. `entreprises-service` appelle aussi `/skillmatch/auth/me` pour valider le JWT et appliquer ses propres règles de rôle. La gateway ne valide pas encore les tokens elle-même.

Test : `mvn test`. `GatewayRoutesTest` démarre deux petits serveurs simulés
pour vérifier les deux nouvelles routes et les routes communes existantes,
ainsi que les méthodes HTTP, paramètres, corps, codes et en-têtes transmis.

Vérification : `mvn package` réussi, 8 tests passés. Avec les deux vrais JAR,
les routes offres et candidatures ont renvoyé le même 401 sans JWT en direct
sur 18081 et via la Gateway sur 8080. Les instances de vérification ont été arrêtées.

Le port `8080` doit être libre avant le démarrage ; tout autre serveur (par exemple Apache) doit être arrêté ou la passerelle lancée sur un autre port via `SERVER_PORT`.
