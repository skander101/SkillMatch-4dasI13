# Frontend SkillMatch

Interface web Angular de SkillMatch pour les candidats, les recruteurs et les administrateurs.

Le template Angular 21 choisi par l'équipe est intégré directement dans ce dossier. Le thème vert foncé/blanc, la recherche d'offres, les favoris et les modales ont été conservés. Un back office Angular s'ouvre automatiquement après la connexion d'un utilisateur `ADMIN`. Il est connecté au service commun pour les utilisateurs, aux services Offres/Profils/Tests et à [`entreprises-service`](../Backend/entreprises-service/README.md) pour le CRUD des entreprises et la modération des avis. Le site public affiche aussi un annuaire des entreprises avec avis approuvés et formulaire de publication.

## Prérequis

- Node.js `20.19+`, `22.12+` ou `24+`
- npm
- API Gateway démarrée sur `http://localhost:8090` ; adapter `src/environments/environment.development.ts` si besoin

## Démarrage

```bash
cd Frontend
npm install
npm start
```

`npm start` lance `ng serve` sur `http://localhost:4200`.

Pour un build de production :

```bash
npm run build
```

## Stack

- Angular 21
- TypeScript
- Angular Signals
- `HttpClient` pour les appels vers l'API Gateway
- FormsModule pour les formulaires utilisateur

## Structure

```text
src/
├── app/
│   ├── app.ts                  logique de la page, auth et bascule back office
│   ├── app.html                interface publique + conteneur back office
│   ├── app.css                 thème vert foncé et responsive
│   ├── alertes/
│   │   ├── alertes.model.ts            Alerte, Favori, ContratType, Frequence
│   │   ├── alertes.service.ts          appels alertes-service + favoris partagés (bouton ♡)
│   │   ├── frontoffice-alertes.*       pages « Mes alertes » et « Mes favoris »
│   │   └── backoffice-alertes.*        rubrique back office « Alertes & Favoris »
│   ├── backoffice/
│   │   ├── backoffice.ts       panneau admin, CRUD utilisateurs/entreprises et modération
│   │   ├── backoffice.html     interface du back office
│   │   ├── backoffice.css      thème du back office
│   │   └── nav.data.ts         navigation et notifications de démonstration
│   ├── entreprises/
│   │   ├── entreprise.model.ts Entreprise, Avis et requêtes associées
│   │   └── entreprise.service.ts appels HTTP entreprises et avis via la gateway
│   ├── shared/
│   │   └── confirm-dialog/     modale de confirmation réutilisable et thémée
│   └── user/
│       ├── auth.service.ts     login, register, logout et session
│       ├── auth.interceptor.ts ajout automatique du JWT
│       ├── user.model.ts       User, Role et requêtes
│       └── user.service.ts     CRUD utilisateurs via l'API Gateway
├── environments/
│   ├── environment.ts
│   └── environment.development.ts
├── index.html
├── main.ts
└── styles.css
```

## Fonctionnalité utilisateur

La gestion des utilisateurs est connectée au microservice commun via l'API Gateway. Le backend correspondant est implémenté dans [`Backend/commun-service/`](../Backend/commun-service/README.md) et routé par [`Backend/api-gateway/`](../Backend/api-gateway/README.md).

| Action | Endpoint | Méthode |
|---|---|---|
| Connexion (JWT RS256) | `http://localhost:8091/realms/skillmatch/protocol/openid-connect/token` (ou PKCE `/auth`) | `POST` |
| Inscription (Keycloak + MySQL) | `/api/auth/register` (via Gateway `:8090`) | `POST` |
| Utilisateur courant | `/api/users/me` (via Gateway `:8090`) | `GET` |

Dans Docker Compose, le frontend est compilé en build de production et servi par `nginx:1.27-alpine` sur `http://localhost:4200` (healthcheck sur `http://127.0.0.1/`). La variable d'environnement `KEYCLOAK_URL` permet de pointer vers l'instance Keycloak (défaut `http://localhost:8091`).

Inscription publique : `CANDIDAT` ou `RECRUTEUR`. Les comptes `ADMIN` existants
se connectent normalement ; l'inscription ADMIN est refusée côté backend (403).

Le formulaire d'inscription envoie :

```json
{
  "nom": "Nom complet",
  "email": "vous@exemple.com",
  "password": "motDePasse",
  "role": "CANDIDAT"
}
```

Le formulaire de connexion envoie :

```json
{
  "email": "vous@exemple.com",
  "password": "motDePasse"
}
```

Réponse attendue :

```json
{
  "token": "<jwt>",
  "user": {
    "id": 1,
    "nom": "Nom complet",
    "email": "vous@exemple.com",
    "role": "CANDIDAT"
  }
}
```

Le JWT est stocké dans `localStorage` sous `skillmatch.jwt` et l'utilisateur sous `skillmatch.user`.

L'intercepteur `auth.interceptor.ts` ajoute automatiquement l'en-tête :

```text
Authorization: Bearer <jwt>
```

L'en-tête affiche le nom et le rôle de l'utilisateur connecté, avec un bouton de déconnexion. Les boutons « Se connecter » et « S'inscrire » sont affichés uniquement lorsque aucun utilisateur n'est connecté.

Le bouton « Postuler » dépose une candidature sur `POST /skillmatch/candidatures`.

## Offres candidat et recruteur

Démarrer MySQL, discovery-service (Eureka sur 8761), commun-service,
offres-service et la Gateway avant Angular.
Pour publier les événements, démarrer aussi RabbitMQ avant Offres :
[guide RabbitMQ](../Backend/offres-service/RABBITMQ.md).
Les services Commun et Offres doivent utiliser la même variable `JWT_SECRET`.
La configuration et les ports sont détaillés dans [offres-service](../Backend/offres-service/README.md).

- CANDIDAT : consulter les offres publiées non expirées et leurs détails.
- RECRUTEUR : consulter ses offres, créer un brouillon, modifier, publier, fermer et supprimer après confirmation.
- Recherche simple par titre ; tri par salaire ou expiration, dans les deux sens.
- Les erreurs, listes vides et chargements sont affichés ; le JWT existant accompagne chaque requête.

Le dossier `src/app/offres/` contient le modèle (`offre.model.ts`), les appels HTTP
(`offre.service.ts`), la liste et les actions (`offres.ts`, `offres.html`),
le formulaire (`offre-form.ts`, `offre-form.html`) et le style (`offres.css`).
Les composants réutilisent aussi `app.css`.

Les appels utilisent `/skillmatch/offres` et `/skillmatch/offres/{id}` ; la liste
du recruteur utilise `/skillmatch/offres/mes-offres`. Les paramètres sont `search`
et `sort` affichés : `salaire`, `salaireDesc`, `dateExpiration`,
`dateExpirationDesc`. Le serveur vérifie les rôles et la propriété des offres.
ADMIN réutilise ce composant dans le back-office et choisit un recruteur réel à
la création. Le propriétaire d'une offre existante reste inchangé.

## Candidatures et administration

- CANDIDAT : « Postuler » depuis une offre ouverte, consulter ses candidatures,
  modifier sa lettre et retirer une candidature au statut `RECUE`.
- RECRUTEUR : consulter les candidatures de ses offres et modifier le statut,
  la date d'entretien, la note et le commentaire. Aucune suppression recruteur.
- ADMIN : rubriques « Toutes les offres » et « Toutes les candidatures » dans
  le back-office ; création, consultation, modification et suppression réelles.
  Pour créer une candidature, choisir une offre ouverte et un candidat existant.
- Recherche dans la lettre et tri par date de candidature dans les deux sens.

Le dossier `src/app/candidatures/` contient le modèle, le service HTTP, la liste,
le formulaire et leur présentation. Les styles et le login existants sont réutilisés.
Le menu Offres & candidatures ouvre une seule vue à la fois : `#offres` ou
`#candidatures`. Le fragment conserve le choix après actualisation et permet
les boutons Précédent/Suivant du navigateur. Après connexion, le candidat arrive
sur les offres et le recruteur sur ses offres. ADMIN reste dans le back-office,
avec une déconnexion et sans bouton Retour au site.

Les cartes ont un bandeau vert dégradé et des icônes. Les identifiants techniques
sont masqués : les candidatures affichent le titre réel de l'offre. Les offres
fermées/expirées et les candidatures indisponibles prennent un fond gris.
Avant d'afficher Postuler, la liste charge les candidatures du candidat ; le
bouton disparaît dès qu'un dépôt existe, même après retrait ou actualisation.
Le refus des doublons et la contrainte MySQL restent actifs côté backend.

Le formulaire Offre affiche les erreurs sous les champs : titre obligatoire
sans espaces seuls, salaire positif ou nul, expiration obligatoire et cohérente
avec le statut, références numériques entières positives. Les champs description,
compétences et localisation restent facultatifs selon le contrat backend existant.
Fermer conserve l'offre et ses candidatures et arrête les nouveaux dépôts.

Vérification de cette révision : build Angular réussi ; `mvn package` réussi
pour Offres (68 tests) et Commun (4 tests, dont 3 sur l'inscription). Les essais
HTTP/MySQL confirment les quatre tris, les validations, le titre des candidatures,
le refus des doublons avant/après retrait et l'inscription ADMIN refusée en 403.
Les essais ont utilisé des ports séparés et des données temporaires nettoyées.
Le navigateur de vérification n'a pas pu ouvrir sa fenêtre : le rendu et les
interactions de navigation restent à contrôler visuellement dans votre navigateur.
Redémarrer Commun et Offres pour charger les nouveaux contrôles et le titre.

Les appels utilisent `/skillmatch/candidatures` (`GET`, `POST`) et
`/skillmatch/candidatures/{id}` (`PUT`, `DELETE`). Le backend fixe le périmètre
selon le JWT : le navigateur ne choisit pas l'identité du candidat connecté.
`search` cherche dans la lettre ; `sort` vaut `dateCandidature` ou
`dateCandidatureDesc` (récentes d'abord par défaut).

Le dépôt nécessite seulement la lettre de motivation : aucun champ CV, aucun
envoi de fichier ni connexion à Profils. cvId reste facultatif pour une future intégration. Un retrait conserve la candidature et interdit
un nouveau dépôt sur la même offre. Une suppression ADMIN est définitive.
Une offre ayant des candidatures doit être fermée ; sa suppression est refusée.
Les champs de traitement sont obligatoires dans le formulaire ADMIN/RECRUTEUR.
Le tableau de bord et les autres modules de démonstration du collègue restent
distincts des rubriques Offres/Candidatures connectées.

### Contrôles des formulaires (ajout et modification)

- Offre RECRUTEUR/ADMIN : titre de 3 à 255 caractères, description de 20 à 10000,
  compétences, localisation, contrat, salaire et nom de l’entreprise obligatoires ; test facultatif ; date actuelle ou future.
- Candidature CANDIDAT/ADMIN : lettre obligatoire de 20 à 10000 caractères,
  sans CV ; choix de l'offre ouverte et du candidat pour l'ajout ADMIN.
- Traitement RECRUTEUR/ADMIN : statut, date actuelle ou future, note entière positive
  ou nulle et commentaire de 5 à 10000 caractères obligatoires.

Les champs invalides sont signalés après avoir quitté le champ ou cliqué sur
Enregistrer ; aucune requête d'enregistrement ne part tant que le formulaire
est invalide. Le validateur `saisie-valide.ts` est partagé par les deux formulaires.
Les champs restent limités au rôle : le candidat ne traite pas une candidature,
le recruteur ne modifie pas sa lettre/CV et ne crée pas de candidature.
Le backend maintient les mêmes validations et refuse aussi les nombres décimaux
pour les identifiants et les notes, plutôt que de les tronquer.

Commandes : `npm run test:forms` (5 tests du validateur), puis `npm run build`.
Ces tests vérifient les nombres/dates et la saisie native invalide ; ils ne
remplacent pas une vérification visuelle des messages dans le navigateur.

### Vérification de cette étape

`npm run build` réussit. Avec MySQL et les trois services locaux, le navigateur
a vérifié la connexion, la création, la modification, la publication, les détails,
la recherche, le tri décroissant et l'annulation de suppression. Le candidat
voit l'offre publiée sans boutons de gestion. Les six tris, la fermeture et la
suppression ont aussi été vérifiés par HTTP via la Gateway. Les deux comptes et
les deux offres temporaires ont été supprimés après le test.
`npm run test:forms` vérifie le validateur Angular partagé avec le lanceur Node,
sans dépendance supplémentaire. Les interactions de navigateur ne sont pas automatisées.

### Vérification candidatures et ADMIN

Avec trois comptes locaux temporaires et MySQL, le navigateur a vérifié : dépôt
candidat, mise à jour de la lettre, erreur de doublon, traitement recruteur avec
entretien/note/commentaire, création et publication d'offre ADMIN, création et
modification de candidature ADMIN, recherche et tri, confirmations et annulations.
La rubrique Utilisateurs existante reste accessible. Par HTTP : retrait logique,
suppression définitive ADMIN (puis lecture 404), refus de création recruteur (403),
protection d'offre liée et de candidature traitée (409), les deux tris par date.
Les données et les trois comptes de test ont été nettoyés. Aucun secret n'est commité.

Pour refaire une démonstration : créer/publier une offre avec RECRUTEUR, se
connecter avec CANDIDAT et postuler, puis revenir au RECRUTEUR pour la traiter.
Avec un compte ADMIN existant, ouvrir « Offres & Candidatures » dans le menu
latéral du back-office. La suppression définitive des candidatures est réservée
à ADMIN ; le candidat utilise le retrait.

## Back office ADMIN

Après `POST /skillmatch/auth/login` avec un compte `ADMIN`, le composant `BackOffice` remplace la page publique. Le bouton « Back office » dans l'en-tête permet d'y revenir après l'avoir quitté. Le bouton « Retour au site » du panneau republie l'interface publique sans déconnecter l'utilisateur.

La rubrique « Utilisateurs & rôles » est connectée au service commun :

| Action | Endpoint | Méthode |
|---|---|---|
| Lister | `/skillmatch/utilisateurs` | `GET` |
| Créer | `/skillmatch/utilisateurs` | `POST` |
| Modifier | `/skillmatch/utilisateurs/{id}` | `PUT` |
| Supprimer | `/skillmatch/utilisateurs/{id}` | `DELETE` |

Toutes ces requêtes passent par l'API Gateway et portent l'en-tête `Authorization: Bearer <jwt>` ajouté par l'intercepteur. Le backend vérifie le rôle `ADMIN` et répond `401` ou `403` si nécessaire.

Pour essayer le panneau, utiliser un compte ADMIN provisionné dans la base
avec un mot de passe BCrypt. L'inscription publique ne permet plus de créer ADMIN.

La rubrique « Entreprises » affiche les entreprises renvoyées par l'API et permet de créer, modifier et supprimer une fiche. La suppression passe par la modale de confirmation partagée `shared/confirm-dialog`.

| Action | Endpoint | Méthode |
|---|---|---|
| Lister | `/skillmatch/entreprises` | `GET` |
| Récupérer | `/skillmatch/entreprises/{id}` | `GET` |
| Créer | `/skillmatch/entreprises` | `POST` |
| Modifier | `/skillmatch/entreprises/{id}` | `PUT` |
| Supprimer | `/skillmatch/entreprises/{id}` | `DELETE` |

Le corps de création/modification contient `nom`, `secteur`, `ville` et `description`. La réponse contient aussi `id` et `noteMoyenne`.

La rubrique « Avis à modérer » liste les avis `EN_ATTENTE` de toutes les entreprises (un `GET /skillmatch/entreprises/{id}/avis` par entreprise) et propose Approuver / Rejeter. Après chaque décision, la liste des avis et celle des entreprises sont rafraîchies pour afficher la `noteMoyenne` recalculée.

| Action | Endpoint | Méthode |
|---|---|---|
| Avis d'une entreprise | `/skillmatch/entreprises/{id}/avis` | `GET` |
| Modérer un avis | `/skillmatch/avis/{id}/moderation` | `PUT` |
| Supprimer un avis | `/skillmatch/avis/{id}` | `DELETE` |

Le corps de modération est `{"statut":"APPROUVE"}` ou `{"statut":"REJETE"}`. Le service expose aussi `POST /skillmatch/entreprises/{id}/avis` avec `{"note":5,"commentaire":"..."}` pour la publication, utilisé par l'interface publique.

## Tests & Compétences

Démarrer `commun-service`, `tests-service` et l’[API Gateway](../Backend/api-gateway/README.md) avant de lancer Angular. La configuration et les prérequis du service sont détaillés dans le [README de `tests-service`](../Backend/tests-service/README.md).

- Avec un compte `CANDIDAT`, ouvrir « Tests & Compétences » pour consulter le catalogue, passer un test et retrouver ses résultats et tentatives.
- Avec un compte `RECRUTEUR`, ouvrir « Vérifier une réussite » pour rechercher un résultat réussi pour un candidat et un test.
- Avec un compte `ADMIN`, ouvrir le back office pour créer, modifier ou supprimer des tests et consulter leurs résultats. Un test avec des tentatives est verrouillé par le service.

## Annuaire public et avis

La section `#entreprises` de la page publique est accessible depuis le menu `Entreprises` (élément `Annuaire des entreprises`). Elle est chargée au démarrage avec `GET /skillmatch/entreprises` et propose deux filtres locaux, secteur et ville, construits à partir des données renvoyées par l'API. Les fiches affichent `nom`, `secteur`, `ville`, `description` et `noteMoyenne` (formatée avec deux décimales et une virgule).

| Action | Endpoint | Méthode |
|---|---|---|
| Annuaire | `/skillmatch/entreprises` | `GET` |
| Avis d'une entreprise | `/skillmatch/entreprises/{id}/avis` | `GET` |
| Publier un avis | `/skillmatch/entreprises/{id}/avis` | `POST` |

Les appels passent par la gateway et utilisent `EntrepriseService`, sans code HTTP dupliqué dans le composant. Le bouton « Voir les avis » ouvre une modale qui n'affiche que les avis dont le `statut` vaut `APPROUVE`, même si l'API renvoie également `EN_ATTENTE` et `REJETE`. Un message spécifique est affiché quand aucune entreprise ne correspond aux filtres, quand aucune évaluation n'est approuvée ou quand une requête échoue (avec un bouton « Réessayer » pour l'annuaire).

Le formulaire « Publier un avis » envoie uniquement `{"note":5,"commentaire":"..."}` : la note doit être comprise entre 1 et 5, le commentaire est obligatoire et l'auteur est déduit du JWT par le backend. Les règles de rôle sont les suivantes :

- un visiteur anonyme est invité à se connecter avant d'accéder au formulaire ;
- un `CANDIDAT` ou un `RECRUTEUR` connecté peut soumettre un avis, qui reste `EN_ATTENTE` jusqu'à la modération ;
- un `ADMIN` ne peut pas publier d'avis : la modération se fait dans le back office ;
- un doublon répond `409` et est signalé dans la modale, les autres erreurs affichent le message du backend.

Après une soumission réussie, la liste des avis et celle des entreprises sont rechargées pour refléter la modération et la `noteMoyenne` recalculée. Le scénario curl complet (inscription, connexion, création d'entreprise, publication, modération et moyenne) est documenté dans [`Backend/README.md`](../Backend/README.md#scénario-de-vérification-complet-curl).

## Alertes & Favoris

Le microservice [`Backend/alertes-service/`](../Backend/alertes-service/README.md) (port `8085`) est routé par la gateway sur `/skillmatch/alerts/**` et `/skillmatch/favorites/**`. Responsable : Amir Khemissi.

### Front office (compte `CANDIDAT`)

Le menu « Alertes » de l'en-tête ouvre le composant `FrontofficeAlertes` à la place de l'accueil :

- « Créer une alerte emploi » et « Gérer mes alertes » ouvrent la page **Mes alertes** : formulaire (mots-clés, localisation, contrat, fréquence), liste des alertes, interrupteur actif / en pause, modification et suppression ;
- « Mes favoris » ouvre la page **Mes favoris** : offres sauvegardées et bouton « Retirer » ;
- « Sauvegarder une offre » ramène à la liste des offres.

Le bouton **♡** des cartes d'offre est relié à l'API : il ajoute ou retire l'offre des favoris du candidat connecté. Les favoris sont chargés après la connexion et vidés à la déconnexion. Sans connexion, le bouton ouvre la fenêtre de connexion ; avec un compte d'un autre rôle, un message indique que la fonction est réservée aux candidats.

| Action | Endpoint | Méthode |
|---|---|---|
| Mes alertes | `/skillmatch/alerts/me` | `GET` |
| Créer une alerte | `/skillmatch/alerts` | `POST` |
| Modifier une alerte | `/skillmatch/alerts/{id}` | `PUT` |
| Activer / mettre en pause | `/skillmatch/alerts/{id}/active` | `PUT` |
| Supprimer une alerte | `/skillmatch/alerts/{id}` | `DELETE` |
| Mes favoris | `/skillmatch/favorites/me` | `GET` |
| Sauvegarder une offre (♡) | `/skillmatch/favorites` | `POST` |
| Retirer un favori (♥) | `/skillmatch/favorites/{id}` | `DELETE` |

Les erreurs du backend sont affichées telles quelles : `409` (alerte identique ou offre déjà en favori), `422` (plus de 5 alertes actives), `401` / `403` (connexion ou rôle).

### Back office (compte `ADMIN`)

Dans le menu latéral, « Alertes & Favoris » propose deux entrées, rendues par le composant `BackofficeAlertes` avec les données réelles de `alertes_db` :

- **Alertes** : indicateurs (total, actives, favoris, candidats), tableau filtrable, activer / désactiver, supprimer ;
- **Favoris** : tableau filtrable, suppression, et classement des offres les plus sauvegardées.

Le nom et l'email du candidat proviennent de la liste des utilisateurs déjà chargée par le back office (`GET /skillmatch/utilisateurs`).

| Action | Endpoint | Méthode |
|---|---|---|
| Toutes les alertes | `/skillmatch/alerts/admin` | `GET` |
| Activer / désactiver | `/skillmatch/alerts/admin/{id}/active` | `PUT` |
| Supprimer une alerte | `/skillmatch/alerts/admin/{id}` | `DELETE` |
| Tous les favoris | `/skillmatch/favorites/admin` | `GET` |
| Supprimer un favori | `/skillmatch/favorites/admin/{id}` | `DELETE` |

### Tester

1. Démarrer MySQL, `commun-service` (8087), `alertes-service` (8085) et `api-gateway`.
2. `npm install` puis `npm start`, ouvrir `http://localhost:4200`.
3. S'inscrire avec le rôle `CANDIDAT`, cliquer sur ♡ d'une offre, puis menu « Alertes » → « Mes favoris » et « Gérer mes alertes ».
4. Se déconnecter, s'inscrire avec le rôle `ADMIN` : le back office s'ouvre ; menu « Alertes & Favoris » → « Alertes » puis « Favoris ».

Les offres de la page d'accueil sont encore fictives (ids 1 à 6) : leur id est envoyé comme `offerId`. Laisser `OFFRES_VERIFICATION_ENABLED=false` tant que `offres-service` n'est pas branché.

## Configuration de l'API

L'URL de l'API Gateway est définie dans `src/environments/environment.development.ts` :

```ts
export const environment = {
  production: false,
  apiUrl: 'http://localhost:8090'
};
```

En développement, l'API Gateway autorise toutes les origines (`allowedOriginPatterns: "*"`). Le port de la gateway est `8090` ; adapter `environment.development.ts` si vous le changez.

## État du template

- Recherche par titre, tri, liste et détails des offres : connectés à l'API.
- CRUD des offres recruteur : connecté à l'API.
- Favoris (♡), « Mes alertes », « Mes favoris » et back office « Alertes & Favoris » : connectés à `alertes-service`.
- Authentification et inscription : connectées à l'API.
- Messagerie : à brancher progressivement sur le microservice dédié.
- Entreprises & avis : CRUD entreprises et modération des avis connectés dans le back office, annuaire public filtrable, avis approuvés affichés et publication d'avis connectée via la gateway sur `http://localhost:8090`. Les rôles, les doublons et les états vides/erreur sont gérés dans l'interface.

Les offres affichées proviennent de MySQL via la Gateway ; les anciennes cartes fictives ont été retirées.

## Aperçu statique

Le dossier `preview/` contient `apercu.html`, une version statique non interactive du template. Elle ne remplace pas `npm start`.

### Entreprise libre, tests de démonstration et cartes

Le nom de l'entreprise est saisi librement : 2 à 255 caractères, obligatoire en ajout
et modification ADMIN/RECRUTEUR. Il est enregistré dans offres.nom_entreprise et affiché
sur la carte et dans le détail. entrepriseId reste facultatif pour une future intégration.
Les anciennes offres restent lisibles ; renseigner leur nom lors d'une modification.
Hibernate ddl-auto:update ajoute la colonne au prochain démarrage.

Le catalogue HTTP local public/demo/references.json contient uniquement sept tests de
démonstration. Aucun test transmet testRequisId:null. Lors de l'intégration, remplacer
cette source et rapprocher les identifiants de démonstration des vrais identifiants.
Les cartes partagent un bandeau vert flouté, des icônes et un état gris si indisponibles.
