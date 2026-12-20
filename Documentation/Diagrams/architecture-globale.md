# Architecture globale SkillMatch

```mermaid
flowchart TB
    User["Utilisateur (Candidat, Recruteur, Admin)"] --> FE["Frontend Angular 21 (nginx :4200)"]
    FE -- "OIDC / PKCE" --> KC["Keycloak 26.4 (:8091)\nRealm: skillmatch"]
    FE -- "HTTP /api/** + Bearer JWT" --> GW["API Gateway (:8090)\nSpring Cloud Gateway"]

    GW -. "Découverte lb://" .-> EU["Eureka discovery-service (:8761)"]
    GW -- "Validation JWKS" --> KC

    GW --> COM["commun-service (:8087)"]
    GW --> OFF["offres-service (:8081)"]
    GW --> PRO["profils-service (:8082)"]
    GW --> ENT["entreprises-service (:8083)"]
    GW --> TES["tests-service (:8084)"]
    GW --> ALE["alertes-service (:8085)"]
    GW --> MES["messagerie-service (:8086)"]

    COM -. "Register" .-> EU
    OFF -. "Register" .-> EU
    PRO -. "Register" .-> EU
    ENT -. "Register" .-> EU
    TES -. "Register" .-> EU
    ALE -. "Register" .-> EU
    MES -. "Register" .-> EU

    subgraph Databases["Persistance polyglotte (1 conteneur par moteur)"]
        PG[("PostgreSQL 16 (postgres:5432)\noffres_db, entreprises_db,\nalertes_db, keycloak_db")]
        MY[("MySQL 8.0 (mysql:3306)\ncommun_db, profils_db")]
        MG[("MongoDB 7 (mongo:27017)\ncommun_notifications,\nmessagerie_db, tests_db")]
    end

    KC --> PG
    OFF --> PG
    ENT --> PG
    ALE --> PG
    COM --> MY
    PRO --> MY
    ALE --> MG
    MES --> MG
    TES --> MG

    RMQ[("RabbitMQ 4 (:5672 / UI :15673)\nExchange: skillmatch.events")]
    OFF -- "OfferPublished, ApplicationSubmitted, StatusChanged" --> RMQ
    PRO -- "ProfileUpdated" --> RMQ
    TES -- "TestPassed" --> RMQ
    ENT -- "AvisModere" --> RMQ
    ALE -- "AlertMatched" --> RMQ
    MES -- "MessageSent" --> RMQ

    RMQ -- "OfferPublished, ApplicationSubmitted, StatusChanged, AlertMatched, TestPassed, MessageSent" --> ALE
    RMQ -- "TestPassed" --> PRO
    RMQ -- "ProfileUpdated" --> ENT
```
