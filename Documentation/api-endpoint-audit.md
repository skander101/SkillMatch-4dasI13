# SkillMatch Endpoint Naming Audit

Current gateway/controller path → canonical `/api/...` path (dossier contract).
Gateway strips nothing by default; after migration each service exposes its canonical
`/api/...` paths and the gateway forwards `/api/...` → `lb://<service>`.

## commun (current prefix `/skillmatch`)

| Current path | Canonical path | Method | Notes |
|---|---|---|---|
| /skillmatch/auth/register | /api/auth/register | POST | public |
| /skillmatch/auth/login | /api/auth/login | POST | public |
| /skillmatch/auth/me | /api/users/me | GET | JWT |
| /skillmatch/utilisateurs | /api/users | GET | ADMIN |
| /skillmatch/utilisateurs/{id} | /api/users/{id} | PUT role/active | ADMIN |
| /skillmatch/notifications | /api/notifications | GET | recipient |
| /skillmatch/notifications/{id}/read | /api/notifications/{id}/read | PUT | recipient |
| /skillmatch/notifications/read-all | /api/notifications/read-all | PUT | recipient |
| /skillmatch/annuaire/utilisateurs | /api/annuaire/utilisateurs | GET | internal |
| /skillmatch/annuaire/utilisateurs/{id} | /api/annuaire/utilisateurs/{id} | GET | internal |
| /skillmatch/annuaire/utilisateurs/batch | /api/annuaire/utilisateurs/batch | POST | internal |

## offres (current prefix `/skillmatch`)

| Current path | Canonical path | Method | Notes |
|---|---|---|---|
| /skillmatch/offres | /api/offers | GET | public |
| /skillmatch/offres/mes-offres | /api/offers/recommended | GET | CANDIDAT |
| /skillmatch/offres/{id} | /api/offers/{id} | GET | public |
| /skillmatch/offres | /api/offers | POST | RECRUTEUR |
| /skillmatch/offres/{id} | /api/offers/{id} | PUT | owner |
| /skillmatch/candidatures | /api/applications | POST | CANDIDAT |
| /skillmatch/candidatures | /api/applications/me | GET | CANDIDAT |
| /skillmatch/candidatures/exists | /api/applications/exists | GET | internal |
| /skillmatch/offres/{id}/candidatures | /api/offers/{id}/applications | GET | owner |
| /skillmatch/candidatures/{id} | /api/applications/{id} | PUT status | RECRUTEUR |
| /skillmatch/candidatures/internal/{id} | /api/applications/{id} | GET | internal |

## profils (current prefix `/skillmatch`)

| Current path | Canonical path | Method | Notes |
|---|---|---|---|
| /skillmatch/profiles | /api/profiles | POST | |
| /skillmatch/profiles/me | /api/profiles/me | GET / PUT | |
| /skillmatch/profiles/me/completeness | /api/profiles/me/completeness | GET | |
| /skillmatch/profiles/me/cv | /api/profiles/me/cv | POST | PDF ≤ 5 MB |
| /skillmatch/profiles/me/cv | /api/profiles/me/cv | GET | |
| /skillmatch/profiles/me/cv/{cvId} | /api/profiles/me/cv/{cvId} | DELETE | |
| /skillmatch/profiles/{userId} | /api/profiles/{userId} | GET | RECRUTEUR/internal |
| /skillmatch/profiles/{userId}/cv/{cvId} | /api/profiles/{userId}/cv/{cvId} | GET | internal |

## entreprises (current prefix `/skillmatch`)

| Current path | Canonical path | Method | Notes |
|---|---|---|---|
| /skillmatch/entreprises | /api/companies | GET | public |
| /skillmatch/entreprises | /api/companies | POST | RECRUTEUR |
| /skillmatch/entreprises/{id} | /api/companies/{id} | GET | public |
| /skillmatch/entreprises/{id} | /api/companies/{id} | PUT | owner |
| /skillmatch/entreprises/{id}/avis | /api/companies/{id}/reviews | POST | CANDIDAT |
| /skillmatch/entreprises/{id}/avis | /api/companies/{id}/reviews | GET | public, PUBLIE |
| /skillmatch/avis | /api/reviews/pending | GET | ADMIN |
| /skillmatch/avis/{id}/moderation | /api/reviews/{id}/status | PUT | ADMIN |
| /skillmatch/avis/{id} | /api/reviews/{id} | DELETE | author/ADMIN |

## tests (current prefix `/api/tests` / `/api/results`)

| Current path | Canonical path | Method | Notes |
|---|---|---|---|
| /api/tests | /api/tests | GET | |
| /api/tests | /api/tests | POST / PUT / DELETE | ADMIN |
| /api/tests/{id} | /api/tests/{id} | GET | no solutions |
| /api/tests/{id}/submit | /api/tests/{id}/submit | POST | CANDIDAT |
| /api/results/me | /api/results/me | GET | CANDIDAT |
| /api/tests/{id}/results | /api/tests/{id}/results | GET | ADMIN |
| /api/results/check | /api/results/check | GET | internal |

## alertes (current prefix `/skillmatch`)

| Current path | Canonical path | Method | Notes |
|---|---|---|---|
| /skillmatch/alerts | /api/alerts | POST | max 5 active |
| /skillmatch/alerts/me | /api/alerts/me | GET | owner |
| /skillmatch/alerts/{id} | /api/alerts/{id} | GET / PUT / DELETE | owner |
| /skillmatch/alerts/{id}/active | /api/alerts/{id}/active | PUT | owner |
| /skillmatch/favorites | /api/favorites | POST | PUBLIEE only |
| /skillmatch/favorites/me | /api/favorites/me | GET | owner |
| /skillmatch/favorites/{id} | /api/favorites/{id} | DELETE | owner |

## messagerie (current prefix `/skillmatch/messagerie`)

| Current path | Canonical path | Method | Notes |
|---|---|---|---|
| /skillmatch/messagerie/conversations | /api/conversations | POST | |
| /skillmatch/messagerie/conversations | /api/conversations/me | GET | |
| /skillmatch/messagerie/conversations/{id} | /api/conversations/{id} | GET | participants |
| /skillmatch/messagerie/conversations/{id}/messages | /api/conversations/{id}/messages | GET | paginated |
| /skillmatch/messagerie/conversations/{id}/messages | /api/conversations/{id}/messages | POST | |
| /skillmatch/messagerie/conversations/{id}/read | /api/conversations/{id}/read | PUT | |
| /skillmatch/messagerie/conversations/{id}/unread-count | /api/conversations/{id}/unread-count | GET | |
| /skillmatch/messagerie/messages/{id} | /api/messages/{id} | PUT | author, only if unread |
| /skillmatch/messagerie/messages/{id} | /api/messages/{id} | DELETE | author |

## Gateway route normalization

Existing `/skillmatch/...` predicates are replaced by `/api/...` predicates pointing at
`lb://<service-name>`. One route per service (commun, offres, profils, entreprises,
tests, alertes, messagerie). Swagger groups updated to `/<service>/v3/api-docs`.

## Decision

Migrate one service per commit (order: commun, tests, offres, profils, entreprises,
alertes, messagerie). Each commit updates: service controllers, gateway routes,
Swagger, service tests, and the matching Angular service(s), so the app never breaks
and no dual routes remain at the end.
