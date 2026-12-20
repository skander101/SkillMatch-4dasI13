# Séquence d'authentification JWT via Keycloak

```mermaid
sequenceDiagram
    actor U as Utilisateur
    participant FE as Frontend Angular (:4200)
    participant KC as Keycloak (:8091)
    participant GW as API Gateway (:8090)
    participant COM as commun-service (:8087)
    participant SVC as Microservice cible
    participant MY as MySQL (commun_db)

    U->>FE: Clique "Se connecter via Keycloak"
    FE->>KC: GET /realms/skillmatch/protocol/openid-connect/auth (PKCE S256)
    KC-->>U: Formulaire de connexion Keycloak
    U->>KC: Identifiants (email / mot de passe)
    KC-->>FE: Redirection avec ?code=...&state=...
    FE->>KC: POST /protocol/openid-connect/token (code + code_verifier)
    KC-->>FE: access_token JWT RS256 (realm_access.roles, email, sub)

    FE->>GW: GET /api/users/me (Authorization: Bearer JWT)
    GW->>KC: Récupère les clés publiques JWKS (cache)
    GW->>GW: Valide signature RS256, issuer, expiration et injecte X-Auth-Roles
    GW->>COM: Forward GET /api/users/me (Bearer JWT)
    COM->>KC: Validation OAuth2 Resource Server (JWKS)
    COM->>MY: Upsert utilisateur (email, nom, rôle)
    COM-->>FE: 200 UserResponse {id, nom, email, role}

    FE->>GW: Appel métier /api/... (Authorization: Bearer JWT)
    GW->>SVC: Forward avec Bearer JWT
    SVC->>SVC: Validation JWT (JWKS) + contrôle ROLE_*
    SVC-->>FE: Réponse JSON (ou application/problem+json 401/403/503)
```
