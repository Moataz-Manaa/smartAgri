# SmartAgri

SmartAgri est une application web de gestion agricole. Elle suit les exploitations, les parcelles, les plantations et les travaux des champs, affiche la météo et ses alertes, et aide au diagnostic des maladies des plantes à partir d'une photo.

Le dépôt contient aussi la chaîne CI/CD du projet : un `git push` lance les tests, l'analyse de qualité, la publication des images Docker et le déploiement.

## Sommaire

- [Fonctionnalités](#fonctionnalités)
- [Architecture](#architecture)
- [Lancer l'application](#lancer-lapplication)
- [Tests et couverture](#tests-et-couverture)
- [Pipeline CI/CD](#pipeline-cicd)
- [Diagnostic par photo](#diagnostic-par-photo)
- [Organisation du dépôt](#organisation-du-dépôt)

## Fonctionnalités

- **Exploitations et parcelles**, avec affectation des agriculteurs et des agronomes à chaque parcelle.
- **Catalogue** des cultures et des variétés, **campagnes** et **plantations**.
- **Activités agricoles** : observations, irrigations, fertilisations, traitements et récoltes, avec le rendement réel et un historique commun.
- **Météo** par parcelle et **alertes** de chaleur, de gel et de forte pluie (OpenWeather).
- **Diagnostic par photo** : proposition du modèle, puis avis d'un agronome.
- **Tableau de bord**, notifications et e-mails.

| Rôle | Ce qu'il peut faire |
| --- | --- |
| `ADMIN` | Gérer les utilisateurs, les affectations, les exploitations, les parcelles, le catalogue et les campagnes |
| `AGRICULTEUR` | Saisir les plantations et les activités de ses parcelles, envoyer des photos à diagnostiquer |
| `AGRONOME` | Consulter les parcelles qui lui sont affectées, examiner les diagnostics et donner son avis |

Keycloak gère les comptes. À chaque requête, le backend contrôle le jeton, l'état du compte et le rôle. Retirer une affectation retire l'accès à la parcelle immédiatement.

## Architecture

```mermaid
flowchart LR
    N[Navigateur] --> F[Frontend<br/>Angular]
    N --> B[Backend<br/>Spring Boot]
    N --> K[Keycloak]
    B --> K
    B --> ML[Service ML<br/>FastAPI]
    B --> M[Mailpit]
    K --> M
    B --> P[(PostgreSQL)]
    B --> O[OpenWeather]
```

| Service | Technologie | Adresse locale |
| --- | --- | --- |
| `frontend` | Angular 22, Tailwind CSS, serveur Node 24 | http://localhost:4200 |
| `backend` | Java 21, Spring Boot 4.1 | http://localhost:8081 |
| `keycloak` | Keycloak 26.8 | http://127.0.0.1:8082 |
| `mailpit` | Mailpit, qui capte les e-mails sans les envoyer | http://127.0.0.1:8025 |
| `ml` | Python 3.11, FastAPI, PyTorch | réseau Docker seulement |
| `postgres` | PostgreSQL 18 | réseau Docker seulement |

**Réseaux.** La base est isolée : `smartagri-donnees` ne relie que PostgreSQL et le backend, sans accès à Internet. Les autres services sont sur `smartagri-app`. Seul le backend est présent sur les deux.

**Volumes.** La base, les données de Keycloak et les photos sont conservées quand les conteneurs sont recréés.

**Images.** Le backend et le frontend ont un Dockerfile multi-stage : la compilation se fait dans une première image, et l'image finale ne garde que l'exécution. Les trois images SmartAgri tournent avec un utilisateur non root.

## Lancer l'application

Il faut [Docker Desktop](https://www.docker.com/products/docker-desktop/) et Git. Les ports 4200, 8025, 8081 et 8082 doivent être libres. Les commandes sont écrites pour PowerShell.

1. Récupérer le projet :

   ```powershell
   git clone https://github.com/Moataz-Manaa/smartAgri.git
   cd smartAgri
   ```

2. Créer le fichier `.env` et y remplacer les valeurs d'exemple :

   ```powershell
   Copy-Item .env.example .env
   ```

   | Variable | Rôle |
   | --- | --- |
   | `DB_PASSWORD` | Mot de passe de PostgreSQL |
   | `KC_BOOTSTRAP_ADMIN_USERNAME`, `KC_BOOTSTRAP_ADMIN_PASSWORD` | Administrateur de la console Keycloak |
   | `KEYCLOAK_ADMIN_CLIENT_SECRET` | Secret partagé entre Keycloak et le backend |
   | `OPENWEATHER_API_KEY` | Facultatif : sans clé, la météo et les alertes sont indisponibles |
   | `DOCKERHUB_USER`, `TAG` | Facultatif : images Docker Hub à utiliser |
   | `SMARTAGRI_MODELE_DIR` | Facultatif : dossier du modèle de diagnostic |

   Le fichier `.env` est ignoré par Git et ne doit jamais être publié.

3. Construire les images et démarrer les six services :

   ```powershell
   docker compose up -d --build --wait
   ```

   Pour utiliser les images publiées au lieu de les construire, mettre `DOCKERHUB_USER=moataz0` dans `.env`, puis lancer :

   ```powershell
   docker compose pull
   docker compose up -d --no-build --wait
   ```

4. Créer le premier administrateur. L'installation ne contient aucun compte utilisateur :
   - ouvrir la console Keycloak, http://127.0.0.1:8082, avec l'administrateur défini dans `.env` ;
   - choisir le realm `smartagri`, créer un utilisateur avec un e-mail et définir son mot de passe ;
   - lui attribuer le rôle de realm `ADMIN`.

5. Ouvrir http://localhost:4200 et se connecter. Les autres comptes se créent depuis l'application : chaque personne reçoit une invitation par e-mail, à lire dans Mailpit.

Pour arrêter l'application en gardant les données :

```powershell
docker compose down
```

Le [guide Keycloak](keycloak/README.md) détaille le realm, le thème de connexion et les e-mails.

## Tests et couverture

Les tests du backend demandent un JDK 21. Ils se lancent depuis le dossier `backend` :

| Tests | Commande | Contenu |
| --- | --- | --- |
| Unitaires | `.\mvnw.cmd test` | JUnit 5 et Mockito, sans contexte Spring |
| Intégration | `.\mvnw.cmd verify "-DskipUnitTests=true"` | Contexte Spring complet, profil `test`, base H2 |
| Fonctionnels | `.\mvnw.cmd verify -Pfonctionnels` | Deux scénarios sur l'application déployée |

Les scénarios fonctionnels vérifient que les services répondent et que l'API refuse un accès sans jeton, puis que les droits de l'administrateur et de l'agriculteur sont respectés. Ils ont besoin de l'application démarrée et des variables d'environnement `KC_BOOTSTRAP_ADMIN_USERNAME` et `KC_BOOTSTRAP_ADMIN_PASSWORD`, avec les valeurs du `.env`.

JaCoCo mesure la couverture et fait échouer le build sous **70 %** des lignes. Au 22 décembre 2026, elle est de **85,5 %** des lignes, pour 48 tests unitaires, 226 tests d'intégration et 7 tests fonctionnels. Parmi eux, 31 sont ignorés par défaut, car ils demandent une vraie clé OpenWeather ou une instance Keycloak dédiée. Après `.\mvnw.cmd verify`, le rapport se trouve dans `backend/target/site/jacoco/index.html`.

Les tests du frontend (Vitest) se lancent depuis le dossier `frontend` :

```powershell
npm ci
npm test
```

## Pipeline CI/CD

Un `git push` sur `main` prévient Jenkins par un webhook GitHub. Jenkins tourne en local ; ngrok lui donne une adresse publique. Le pipeline est décrit dans le [Jenkinsfile](Jenkinsfile).

| Stage | Rôle |
| --- | --- |
| Checkout | Récupère le commit et prépare le tag des images |
| Build | Compile le backend |
| Tests unitaires | Lance les tests JUnit et Mockito |
| Tests d'intégration | Lance les tests Spring et contrôle le seuil de couverture |
| Analyse SonarQube | Envoie le code et le rapport JaCoCo à SonarQube |
| Quality Gate | Arrête le pipeline si la qualité est insuffisante |
| Package | Crée et archive le fichier JAR |
| Build des images | Construit les images backend, frontend et ML |
| Push Docker Hub | Publie les images |
| Déploiement | Télécharge les images et démarre les services avec Docker Compose |
| Tests fonctionnels | Teste l'application déployée |

À la fin, Jenkins publie les rapports JUnit et la couverture JaCoCo, même si un stage a échoué.

**Images publiées.** Chaque image reçoit deux tags : le hash court du commit, qui ne change jamais, et `latest`.

- [moataz0/smartagri-backend](https://hub.docker.com/r/moataz0/smartagri-backend)
- [moataz0/smartagri-frontend](https://hub.docker.com/r/moataz0/smartagri-frontend)
- [moataz0/smartagri-ml](https://hub.docker.com/r/moataz0/smartagri-ml)

**Secrets.** Ils sont enregistrés dans les Credentials de Jenkins, jamais dans le dépôt :

| Identifiant | Contenu |
| --- | --- |
| `github-cred` | Compte GitHub et token d'accès |
| `dockerhub-cred` | Compte Docker Hub et token d'accès |
| `sonar-token` | Token SonarQube |
| `smartagri-env` | Fichier `.env` du déploiement |

**SonarQube** a son propre fichier Compose. Il est ensuite disponible sur http://localhost:9000 :

```powershell
docker compose -f docker-compose.sonar.yml up -d
```

Le `Jenkinsfile` est écrit pour Jenkins sous Windows, avec un outil JDK nommé `jdk21` et un serveur SonarQube nommé `sonarqube`. Sur un autre poste, adapter `DOCKERHUB_USER` et `SMARTAGRI_MODELE_DIR` au début du fichier.

## Diagnostic par photo

L'agriculteur envoie une photo JPEG ou PNG de 5 Mo au maximum depuis une plantation. Le modèle, un MobileNetV2 préentraîné dont la dernière couche a été entraînée pour SmartAgri, propose une catégorie. Un agronome affecté à la parcelle confirme ou corrige ensuite le résultat.

| Culture | Catégories | Réponse automatique |
| --- | --- | --- |
| Tomate | Feuille saine, alternariose, septoriose | Proposition si le score atteint 0,50 |
| Pomme de terre | Feuille saine, alternariose, mildiou | Proposition si le score atteint 0,50 |
| Blé | Feuille saine, oïdium, septoriose | Toujours « Résultat incertain » |
| Autres cultures | Aucune | « Culture non couverte » |

Dans tous les cas, la photo peut être examinée par l'agronome, y compris si le service ML est en panne.

### Limites

Le modèle est un prototype, et son résultat ne remplace pas l'avis d'un agronome.

| Photos de test, culture connue | Bonnes réponses |
| --- | ---: |
| Test interne, photos des mêmes sources que l'entraînement | 1 003 sur 1 056 (95,0 %) |
| Photos de terrain (PlantDoc) | 9 sur 22 (40,9 %) |

- Les résultats baissent nettement sur des photos prises au champ, et ce test ne compte que 22 photos.
- L'alternariose et la septoriose de la tomate sont parfois confondues.
- Le modèle n'est pas dans le dépôt. Sans lui, l'application fonctionne, mais chaque photo attend directement l'avis de l'agronome.

Images d'entraînement : [PlantVillage](https://huggingface.co/datasets/mohanty/PlantVillage) (CC BY-SA 3.0) pour la tomate et la pomme de terre, [John Innes Centre](https://zenodo.org/records/7573133) (CC BY 4.0) pour le blé.

### Fonctions reportées

L'estimation des besoins en irrigation, l'estimation du rendement et la détection d'anomalies sont reportées : l'historique enregistré est encore trop court pour les évaluer.

## Organisation du dépôt

```text
smartAgri/
├── backend/                  API Spring Boot, tests et Dockerfile
│   └── service-ml/           Service de diagnostic FastAPI
├── frontend/                 Application Angular
├── keycloak/                 Realm, thème et scripts de vérification
├── docker-compose.yml        Application complète
├── docker-compose.sonar.yml  SonarQube
├── Jenkinsfile               Pipeline CI/CD
└── .env.example              Modèle de configuration
```
