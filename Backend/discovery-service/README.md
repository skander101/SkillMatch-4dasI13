# Discovery Service

Le serveur Eureka fournit le registre des microservices SkillMatch. Il garde en mémoire les instances déclarées par les clients et permet à la passerelle de résoudre leur nom de service.

## Démarrage

La commande suivante démarre le module depuis `Backend/discovery-service` sous Java 17.

```sh
mvn spring-boot:run
```

Dans IntelliJ IDEA, importer le `pom.xml` puis exécuter `DiscoveryServiceApplication` avec le JDK 17. `SERVER_PORT` permet de configurer le port du serveur. Sa valeur par défaut est `8761`. `EUREKA_HOSTNAME` permet de définir le nom d’hôte du registre, par défaut `localhost`.

| Ressource | Adresse par défaut |
| --- | --- |
| Tableau de bord | [localhost:8761](http://localhost:8761/) |
| Registre REST | [localhost:8761/eureka/apps](http://localhost:8761/eureka/apps) |
| État Actuator | [localhost:8761/actuator/health](http://localhost:8761/actuator/health) |

## Inscription des clients

Démarrer Eureka avant les autres services. Configurer les clients avec `EUREKA_URL=http://localhost:8761/eureka/` et activer, selon leur rôle, l’inscription avec `EUREKA_REGISTER=true` et la lecture du registre avec `EUREKA_FETCH=true`. Les noms affichés sont dérivés de `spring.application.name`.

Vérifier l’inscription dans le tableau de bord ou interroger le registre en JSON.

```powershell
curl.exe -fsS -H "Accept: application/json" http://localhost:8761/eureka/apps
```
