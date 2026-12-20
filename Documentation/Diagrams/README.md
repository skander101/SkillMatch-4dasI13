# Diagrammes

Ce dossier contient les exports PNG des diagrammes du projet.

## Diagrammes présents

| Fichier | Contenu |
|---|---|
| `diagramme de cas d'utilisation.png` | Cas d'utilisation général et acteurs |
| `Diagramme de classe Offres & Candidatures.png` | Diagramme de classes du service Offres & Candidatures |
| `Diagramme de classe Profils & CV.png` | Diagramme de classes du service Profils & CV |
| `Diagramme de classe Entreprises & Avis.png` | Diagramme de classes du service Entreprises & Avis |
| `Diagramme de classe Tests & Compétences.png` | Diagramme de classes du service Tests & Compétences |
| `Diagramme de classe Alertes & Favoris.png` | Diagramme de classes du service Alertes & Favoris |
| `Diagramme de classe Conversations & Messages.png` | Diagramme de classes du service Messagerie |
| `Diagramme de classe Authentification & Notifications.png` | Diagramme de classes du service commun |
| `Diagramme de séquence — Tests & Compétences.png` | Exemple de diagramme de séquence pour le service Tests |
| `architecture-globale.md` | Architecture globale polyglotte (Mermaid : PostgreSQL, MongoDB, MySQL, RabbitMQ, Keycloak) |
| `sequence-jwt-keycloak.md` | Séquence d'authentification JWT Keycloak RS256 (Mermaid) |

## Diagrammes à compléter

| Diagramme | Usage |
|---|---|
| Architecture globale | Obligatoire pour la soumission Blackboard |
| Séquence d'authentification JWT | Sécurité et service commun |
| Séquence synchrone REST | Interactions entre microservices |
| Séquence asynchrone RabbitMQ | Événements métier |
| États d'une candidature | Cycle de vie d'une candidature |
| Planning Gantt | Planning du projet |
| Répartition des tâches | Organisation de l'équipe |
| Structure Git et stratégie de branches | Organisation du dépôt |

## Règles

- Le diagramme d'architecture globale reflète la persistance polyglotte réelle : PostgreSQL 16 (`offres_db`, `entreprises_db`, `alertes_db`, `keycloak_db`), MongoDB 7 (`commun_notifications`, `messagerie_db`, `tests_db`), MySQL 8.0 (`commun_db`, `profils_db`), RabbitMQ 4 et Keycloak 26.4.
- Les diagrammes sont exportés en PNG ou SVG pour les slides et le document technique.
- Le diagramme d'architecture globale est également fourni en fichier image pour Blackboard.
- Pour les prochains ajouts, utiliser des noms en minuscules avec des tirets.
