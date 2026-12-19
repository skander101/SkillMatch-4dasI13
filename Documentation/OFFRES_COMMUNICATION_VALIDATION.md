# Validation : Offres, appels synchrones et notifications asynchrones

Commun gère les utilisateurs et l'authentification. Alertes gère les alertes emploi,
les favoris et les notifications. Offres conserve ses trois événements RabbitMQ.

## Où montrer le code

Les chemins ci-dessous sont relatifs à la racine du projet.

| Partie | Fichier | Méthode à montrer |
|---|---|---|
| Scénario de candidature | `Backend/offres-service/src/main/java/tn/esprit/skillmatch/offres/service/CandidatureService.java` | `creer` : CV, test éventuel, enregistrement, événement |
| Appel synchrone à Profils | `Backend/offres-service/src/main/java/tn/esprit/skillmatch/offres/client/ProfilsClient.java` | `verifierCv`, puis `lireCv` : appel HTTP et réponse attendue |
| Appel synchrone à Tests | `Backend/offres-service/src/main/java/tn/esprit/skillmatch/offres/client/TestsClient.java` | `aReussi`, puis `interroger` : appel HTTP si un test est requis |
| Les trois événements | `Backend/offres-service/src/main/java/tn/esprit/skillmatch/offres/event/EvenementOffres.java` | `offrePubliee`, `candidatureDeposee`, `statutChange` |
| Producer RabbitMQ | `Backend/offres-service/src/main/java/tn/esprit/skillmatch/offres/event/RabbitPublisher.java` | `envoyer` : `AFTER_COMMIT`, puis `convertAndSend` |
| Exchange et files Offres | `Backend/offres-service/src/main/java/tn/esprit/skillmatch/offres/event/RabbitConfig.java` | exchange topic `skillmatch.events` |
| Consumer des candidatures/statuts | `Backend/alertes-service/src/main/java/tn/esprit/skillmatch/alertes/messaging/NotificationEventListener.java` | `onApplicationSubmitted`, `onStatusChanged` et leurs `@RabbitListener` |
| Consumer des nouvelles offres | `Backend/alertes-service/src/main/java/tn/esprit/skillmatch/alertes/messaging/OfferPublishedListener.java` | `onOfferPublished` : recherche d'alertes et production de `AlertMatched` |
| Files des notifications | `Backend/alertes-service/src/main/java/tn/esprit/skillmatch/alertes/config/RabbitMQConfig.java` | files et liaisons des événements avec l'exchange |
| Création et destinataire | `Backend/alertes-service/src/main/java/tn/esprit/skillmatch/alertes/service/NotificationService.java` | `handleEvent`, `resolveNotification`, sauvegarde MongoDB et `publishLive` |
| Liste et lecture des notifications | `Backend/alertes-service/src/main/java/tn/esprit/skillmatch/alertes/controller/NotificationController.java` | `/api/notifications`, flux SSE et marquage lu |

## Démonstration dans Swagger et IntelliJ

1. Démarrer RabbitMQ, les bases et les services. Sur ce PC, Swagger passe par
   `http://localhost:8091/swagger-ui.html`.
2. Préparer une offre publiée appartenant à un recruteur, un candidat et un CV
   appartenant à ce candidat. Si l'offre impose un test, le candidat doit l'avoir réussi.
3. Se connecter avec le compte candidat via `POST /api/auth/login`. Copier son token
   et le saisir dans **Authorize** de la documentation Offres.
4. Appeler `POST /api/applications` avec les vrais identifiants :

```json
{
  "offreId": 1,
  "cvId": 1,
  "lettre": "Je souhaite postuler à cette offre."
}
```

5. Dans la console **Run d'Offres** dans IntelliJ, montrer :

```text
SYNC -> profils-service : verification CV userId=... cvId=...
SYNC <- profils-service : CV valide userId=... cvId=...
SYNC -> tests-service : verification resultat userId=... testId=...
SYNC <- tests-service : reussi=true userId=... testId=...
RabbitMQ confirmé : ApplicationSubmitted eventId=...
```

Les deux lignes Tests n'apparaissent que si l'offre impose un test. Offres attend
les réponses HTTP avant d'accepter la candidature. Un CV inexistant fait échouer
la demande avant l'envoi de l'événement.

6. Dans la console **Run d'Alertes**, montrer le même `eventId` :

```text
RabbitMQ recu : ApplicationSubmitted eventId=... source=offres-service
Notification creee : type=ApplicationSubmitted eventId=... userId=... notificationId=...
```

7. Se connecter comme le **recruteur propriétaire de l'offre** et utiliser son token
   pour `GET /api/notifications` dans la documentation Alertes. Montrer la notification
   « Nouvelle candidature reçue ». Elle est également stockée dans la collection
   `notifications` de MongoDB et diffusée en direct par SSE aux utilisateurs connectés.

Si les services sont lancés en arrière-plan plutôt que dans IntelliJ, leurs logs
locaux sont dans `.run/live-stack/`. Depuis le terminal PowerShell à la racine :

```powershell
Get-Content .run/live-stack/offres-service.log -Tail 30 -Wait
```

Dans un deuxième terminal :

```powershell
Get-Content .run/live-stack/alertes-service.log -Tail 30 -Wait
```

## Les trois scénarios asynchrones

| Action | Événement produit par Offres | Traitement dans Alertes |
|---|---|---|
| Publier une offre | `OfferPublished` | Cherche les alertes actives correspondantes, produit `AlertMatched`, puis crée la notification du candidat concerné |
| Déposer une candidature | `ApplicationSubmitted` | Crée une notification pour le recruteur |
| Changer le statut d'une candidature | `StatusChanged` | Prévient le candidat ; un retrait prévient le recruteur |

Offres est le **producer**. Alertes est le **consumer** de ces événements.
Pour les nouvelles offres, Alertes est aussi producer et consumer de `AlertMatched`.
Le producer attend une confirmation de RabbitMQ, mais pas la création de la notification.
Une confirmation RabbitMQ n'est donc pas, à elle seule, une preuve de livraison à l'utilisateur.
Les notifications sont dans l'application (`IN_APP`), sans envoi d'e-mail par ce parcours.

## Données et compatibilité de la séparation

- Commun utilise MySQL pour les utilisateurs ; il n'a plus de dépendance MongoDB ou RabbitMQ.
- Alertes conserve PostgreSQL pour les alertes et favoris, et utilise MongoDB pour les notifications.
- La base MongoDB existante garde son nom `commun_notifications` pour préserver les données.
  Ce nom historique ne signifie pas que Commun y accède encore. `ALERTES_MONGODB_URI`
  peut définir explicitement sa connexion ; `MONGODB_URI` reste compatible.
- Les files `commun.application-submitted`, `commun.status-changed`, etc. gardent leur
  nom historique pour préserver les messages en attente. Leurs consommateurs sont maintenant
  dans **Alertes**, pas dans Commun. Il faut redémarrer Commun pour arrêter l'ancien consumer.
- Démarrer Alertes avec `MESSAGING_ENABLED=true`. Un ancien lancement IntelliJ ayant
  cette variable à `false` démarre le serveur HTTP mais pas les consommateurs RabbitMQ.
  Vérifier `Consumers >= 1` sur les files concernées dans RabbitMQ Management ;
  `Ready = 0` est normal une fois les messages traités.
- Les routes publiques et le frontend restent identiques : la gateway envoie désormais
  `/api/notifications/**` et `/api/admin/events/**` vers Alertes. Le journal des événements
  reste réservé aux administrateurs ; les notifications sont limitées à l'utilisateur connecté.
- Aucun ancien document MongoDB n'est supprimé ou copié. Les alias de types des anciens
  documents et le compteur d'identifiants sont conservés.
