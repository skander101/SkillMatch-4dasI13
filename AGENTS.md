# SkillMatch: agent context (read first)

Monorepo: Angular (Frontend/) + Spring Boot 3 / Java 17 microservices (Backend/): api-gateway, discovery-service (Eureka 8761), config-service (8888), commun (auth + notifications), offres, profils, entreprises, tests, alertes, messagerie. One MySQL schema per service (XAMPP), RabbitMQ topic exchange `skillmatch.events`. Spec = dossier rules in KILO_PROMPT.md (canonical /api endpoints, events, sync calls, rules). History/decisions/progress = INTEGRATION_NOTES.md.

## Facts that cost time before
- Work on `main`, one commit per task, conventional commits, never force-push, don't push unless asked.
- Gateway dev port = 8090 (Frontend apiUrl http://localhost:8090). NEVER 10080 (browser-blocked port, requests fail with status 0 while curl works) and 8080 is taken by Apache.
- All public routes go through the gateway under /api/... (dossier names: /api/offers, /api/applications, /api/companies, /api/reviews, /api/profiles, /api/tests, /api/results, /api/alerts, /api/favorites, /api/conversations, /api/notifications). No direct calls to service ports from the frontend.
- Gateway CORS: origin http://localhost:4200 only; allowed headers must include Authorization.
- Errors are application/problem+json. A downstream outage is 503, never a business error.
- JDK is 25 locally; .mvn/maven.config sets the Byte Buddy flag, keep it. Poms target Java 17.
- Existing DB tables keep old French column names (e.g. avis_entreprises: commentaire, date_creation, utilisateur_id, entreprise_id): map them with @Column instead of renaming.
- Public registration = CANDIDAT/RECRUTEUR only; ADMIN is provisioned in the DB.
- Candidates may have up to 3 CVs; the application form must let them pick one (cvId required, validated through Feign against profils).

## Rules for every task
- Use tools, no status-only replies, no questions, no "deferred".
- grep + short line ranges, pipe long output through `tail -n 30`.
- Before each commit: `mvn -q test` in touched modules, `cd Frontend && npm run build` if the frontend changed.
- After each commit append `- <hash> <message>` under "## Progress" in INTEGRATION_NOTES.md.
