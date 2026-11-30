# SkillMatch Integration Notes

Safety tag: `backup/pre-integration`
Integration target: `main`
Source branches: `chahd_Offre_Candidature`, `sarra_profil+cv`, `Koussay_Test+Competences`, `skander_entreprise+avis`, `amir_alert+favoris`, `attia_meriem_messagerie`

## Decisions

- 2026-11-30: Enabled `net.bytebuddy.experimental=true` in `.mvn/maven.config`. The local JDK is Java 25 and Mockito 5.11/Byte Buddy 1.14 otherwise cannot mock service classes used by the offres and commun tests. This keeps plain `mvn -q test` working in every backend module.
- 2026-11-30: Kept the Koussay tests-service Mockito resources (`mock-maker-subclass`, `member-accessor-reflection`) alongside the repo-wide Byte Buddy flag.
- 2026-11-30: Kept public registration limited to `CANDIDAT` and `RECRUTEUR`; admin accounts must be provisioned in the database. Removed the Koussay README curl example that claimed public `ADMIN` registration.
- 2026-11-30: Kept the existing `/skillmatch` routes and added the tests routes `/api/tests`, `/api/results/me`, and `/api/results/check`. Their normalization to the canonical `/api` layout is deferred to the API unification phase.

## Deferred work

- Normalize all gateway routes and frontend service URLs to the dossier's `/api` contract; tests-service currently uses `/api/tests` and `/api/results`, while existing modules use `/skillmatch`.

## Verification log

- 2026-11-30: Merged `origin/chahd_Offre_Candidature` (`84fa29f`) into `main` as `03eb473` (`merge: chahd_Offre_Candidature`); no conflicts.
- 2026-11-30: `Frontend/npm run build` passed after the chahd merge.
- 2026-11-30: Backend `mvn -q test` passed in `offres-service`, `commun-service`, `api-gateway`, `config-service`, and `discovery-service` with the Byte Buddy config.
- 2026-11-30: Merged `origin/sarra_profil+cv` (`b2a8952`) into `main`; resolved gateway, app shell, and back-office conflicts as unions. Kept the committed frontend API URL at `http://localhost:8080`.
- 2026-11-30: `Frontend/npm run build` passed after the sarra merge; `mvn -q test` passed in `profils-service` and `api-gateway`.
- 2026-11-30: Merged `origin/Koussay_Test+Competences` (`ccbebc3`) into `main`; resolved gateway, README, app shell, and back-office conflicts as unions. Added the tests-service module, front-office test views, and back-office test management.
- 2026-11-30: `Frontend/npm run build` passed after the Koussay merge; `mvn -q test` passed in `tests-service`, `api-gateway`, and `profils-service`.

