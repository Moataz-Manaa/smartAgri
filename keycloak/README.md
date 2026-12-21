# Configuration Keycloak de SmartAgri

Le fichier `smartagri-realm.json` permet de recréer la configuration du realm.
Il est destiné à une installation neuve, et ne constitue pas une sauvegarde des comptes.

## Contenu

- Realm `smartagri` et rôles `ADMIN`, `AGRICULTEUR`, `AGRONOME`.
- Client public `smartagri-angular`, redirection `http://localhost:4200/*`, origine `http://localhost:4200`, PKCE S256 et audience `smartagri-api`.
- Client confidentiel `smartagri-admin` avec authentification par compte de service.
- Compte technique avec `manage-users` et `view-realm` du client `realm-management`.
- Paramètres, scopes et parcours d'authentification conservés depuis l'export local.

Les comptes personnels et les anciennes clés de signature sont exclus.
Keycloak génère de nouvelles clés sur la nouvelle instance.
Le secret du client est remplacé par la référence `${KEYCLOAK_ADMIN_CLIENT_SECRET}`.
Cette variable doit être fournie **au conteneur Keycloak lors de l'import**, puis avec la même valeur au backend.

L'import ne crée pas de compte humain avec le rôle métier ADMIN.
Sur une installation neuve, créer ce premier compte depuis la console Keycloak et lui attribuer le rôle ADMIN dans le realm smartagri.
Les profils PostgreSQL ne sont pas exportés par cet outil : une base métier existante peut référencer des identifiants d'utilisateurs absents de la nouvelle instance.

## Page de connexion SmartAgri

Le thème `themes/smartagri` reprend le thème officiel `keycloak.v2` et lui ajoute
l'identité SmartAgri : logo, couleurs de l'application et textes en français.
Tous les écrans de Keycloak restent disponibles (erreurs, mise à jour du mot de passe, etc.).

Réglages du realm `smartagri`, présents dans l'export et appliqués par le script ci-dessous :

| Réglage | Valeur |
| --- | --- |
| Thème de connexion | `smartagri`, nom affiché « SmartAgri » |
| Langue | français uniquement, sans sélecteur de langue |
| « Rester connecté » | activé |
| Protection contre les essais répétés | blocage temporaire après 5 échecs : 1 minute, puis plus long, au plus 15 minutes |
| Règle de mot de passe | 8 à 128 caractères, différent de l'identifiant et de l'e-mail, comme dans le backend |

Le lien « Mot de passe oublié » est actif : voir « E-mails » ci-dessous.
Pendant un blocage, Keycloak affiche volontairement le même message qu'un mot de passe
incorrect, pour ne pas révéler l'existence du compte.

### Appliquer le thème à l'instance existante

L'import d'un realm ne modifie pas un realm déjà présent. Pour l'instance locale
`smartagri-keycloak`, depuis la racine du projet :

```powershell
.\keycloak\appliquer-reglages-connexion.ps1
```

Le script copie le thème dans le conteneur, demande le mot de passe de l'administrateur
Keycloak (realm `master`) sans l'afficher, puis applique les réglages avec `kcadm.sh`.
Le thème copié ainsi disparaît si le conteneur est recréé : relancer alors le script,
ou monter le dossier du thème comme dans la commande d'installation ci-dessous.
Keycloak en mode `start-dev` ne met pas les thèmes en cache : une modification du CSS
ou des textes est visible au rechargement de la page.

Vérification du 10 décembre 2026 sur un Keycloak 26.8.1 temporaire : thème appliqué,
textes en français, message d'erreur traduit, affichage correct en 375 px,
et réimport du realm réussi avec `verify_import.py`.

## E-mails

Keycloak envoie deux e-mails, en français et aux couleurs de SmartAgri
(thème `themes/smartagri/email`) :

| E-mail | Déclencheur | Validité du lien |
| --- | --- | --- |
| Invitation : identifiant et lien « Choisir mon mot de passe » | création d'un compte par l'administrateur, ou bouton « Renvoyer l'invitation » de la liste des utilisateurs | 3 jours |
| Réinitialisation du mot de passe | lien « Mot de passe oublié » de la page de connexion | 30 minutes |

L'administrateur ne choisit plus de mot de passe : personne d'autre que l'utilisateur ne le connaît.
Si l'envoi échoue, le compte est quand même créé et l'interface invite à renvoyer l'invitation.

Le backend envoie aussi deux e-mails métier par le même serveur SMTP (`SMTP_HOTE`, `SMTP_PORT`,
par défaut `127.0.0.1:1025`), seulement vers des comptes actifs :

| E-mail | Destinataires | Envoi |
| --- | --- | --- |
| Avis de l'agronome sur un diagnostic | l'agriculteur qui a envoyé la photo | dès l'enregistrement de l'avis |
| Alerte météo critique | les personnes affectées à la parcelle | un seul e-mail par parcelle et par calcul ; une alerte n'est annoncée qu'une fois |

Un échec d'envoi est journalisé sans annuler l'action. Sans `spring.mail.host` (cas des tests),
aucun e-mail métier n'est envoyé.

### Mailpit en développement

Mailpit capte tous les e-mails sans les remettre à de vraies adresses. Boîte de lecture :
`http://127.0.0.1:8025`. Keycloak le joint par le réseau Docker `smartagri`.

```powershell
docker network create smartagri
docker network connect smartagri smartagri-keycloak
docker run -d --name smartagri-mailpit --network smartagri --restart unless-stopped -p 127.0.0.1:8025:8025 -p 127.0.0.1:1025:1025 axllent/mailpit:v1.34.1
```

Les réglages d'envoi (serveur `smartagri-mailpit:1025`, expéditeur `no-reply@smartagri.local`)
sont dans l'export et dans `reglages-connexion.sh`. Pour un autre serveur SMTP, définir
`SMTP_HOTE` et `SMTP_PORT` avant d'appliquer le script.

## Vérifier le réimport sans toucher à l'installation actuelle

Prérequis : Docker Desktop démarré, Python disponible et image `quay.io/keycloak/keycloak:26.8.1` présente.
Depuis la racine du projet :

```powershell
python keycloak/verify_import.py
```

Ce script crée un conteneur neuf avec un nom et un port local disponibles.
Il génère des identifiants aléatoires, importe le realm et vérifie les réglages.
Il supprime ensuite son propre conteneur et son stockage de test.
Il ne monte aucun volume de l'instance actuelle et ne lit pas ses identifiants.
Les identifiants temporaires ne sont ni affichés ni enregistrés.

Vérification du 26 octobre 2026 : import réussi avec Keycloak 26.8.1.
Le test a confirmé les trois rôles métier, le client Angular, PKCE S256, l'audience smartagri-api,
la résolution du secret par variable et les permissions du compte technique.
Il a également créé, modifié et supprimé un utilisateur de test avec ce compte technique.
Le conteneur temporaire a été supprimé après ces vérifications.

## Installation sur une nouvelle machine

Les commandes suivantes concernent uniquement une installation neuve :
le nom du conteneur doit être disponible et le volume de données doit être vide.
Un realm déjà présent n'est pas remplacé par `--import-realm`.

Depuis la racine du projet, remplacer les valeurs d'exemple dans le terminal :

```powershell
$env:KEYCLOAK_ADMIN_CLIENT_SECRET="choisir_un_secret_de_client"
$env:KC_BOOTSTRAP_ADMIN_USERNAME="admin"
$env:KC_BOOTSTRAP_ADMIN_PASSWORD="choisir_un_mot_de_passe_administrateur"
$dossierImport = (Resolve-Path .\keycloak).Path

docker network create smartagri
docker run -d --name smartagri-keycloak --network smartagri -p 127.0.0.1:8082:8080 --env KEYCLOAK_ADMIN_CLIENT_SECRET --env KC_BOOTSTRAP_ADMIN_USERNAME --env KC_BOOTSTRAP_ADMIN_PASSWORD --mount "type=volume,source=smartagri-keycloak-data,target=/opt/keycloak/data" --mount "type=bind,source=$dossierImport,target=/opt/keycloak/data/import,readonly" --mount "type=bind,source=$dossierImport\themes\smartagri,target=/opt/keycloak/themes/smartagri,readonly" quay.io/keycloak/keycloak:26.8.1 start-dev --import-realm
```

Ouvrir `http://127.0.0.1:8082`. Le mode `start-dev` est utilisé pour le développement local.
Les identifiants bootstrap servent à la première administration Keycloak.
Le secret du client technique est distinct du mot de passe administrateur.

## Actualiser le fichier à partir d'un nouvel export

Effectuer l'export CLI lorsque l'instance source est arrêtée.
Conserver le fichier brut dans un dossier temporaire extérieur au projet.
Après l'export, redémarrer l'instance source.

```powershell
python keycloak/prepare_export.py "$env:TEMP\smartagri-keycloak-export\smartagri-realm.json"
python keycloak/verify_import.py
```

`prepare_export.py` retire les secrets, les composants portant les anciennes clés et les utilisateurs.
Il rétablit ensuite le compte technique et ses deux permissions prévues pour SmartAgri.
Il désactive les parcours interactifs du client technique et retire ses redirections de navigateur.
Une nouvelle fédération d'utilisateurs ou un fournisseur d'identité externe nécessite une vérification spécifique ; le script refuse ces cas.

Documentation officielle : [import/export Keycloak](https://www.keycloak.org/server/importExport).

## Recette des comptes avec le vrai backend

Depuis la racine du projet :

```powershell
python keycloak/verify_backend.py
```

Prérequis : Python, Maven, Java 21, Docker Desktop et les images
`quay.io/keycloak/keycloak:26.8.1` et `postgres:18-alpine`.
Les dépendances Maven doivent déjà être disponibles localement ; le script utilise le mode hors ligne.
Le cache Maven du profil courant est utilisé s'il existe.
Pour choisir un autre cache, définir `SMARTAGRI_MAVEN_REPOSITORY` dans le terminal.

Le script crée une instance Keycloak et une base PostgreSQL indépendantes, avec des noms uniques,
des ports locaux attribués automatiquement et des secrets aléatoires.
Il importe le realm nettoyé, puis lance le test d'intégration `RecetteKeycloakIT`.
Le backend utilise ses vrais contrôleurs, son filtre JWT, ses services et ses repositories ;
Keycloak et PostgreSQL ne sont pas simulés.
Les appels à l'API du backend passent par MockMvc : cette recette ne remplace pas une vérification dans le navigateur.

Les tests couvrent :

1. La création, la modification du rôle et la désactivation d'un compte.
2. Un identifiant déjà utilisé dans Keycloak, avec un email différent.
3. Un refus SQL pendant la création : aucun profil conservé et compte Keycloak supprimé.
4. Un refus SQL pendant la modification : anciennes informations et ancien rôle restaurés.
5. Une panne pendant l'attribution initiale du rôle : création du compte annulée.
6. Une panne pendant le changement de rôle : compte et rôle précédents restaurés.
7. Une activation non confirmée : profil conservé, compte désactivé, puis reprise par activation.
8. Un échec de l'annulation : erreur explicite et compte désactivé à vérifier.
9. Un mot de passe refusé par une politique Keycloak plus stricte que la validation du formulaire.
10. Le parcours complet d'un administrateur, de deux agriculteurs et de deux agronomes :
    créations par l'API, affectations multiples, restrictions, doublons et retrait individuel.
11. Le refus d'un JWT déjà émis pendant la désactivation du compte, puis la reconnexion après réactivation.
12. Le refus des fonctions administratives avec un ancien JWT après retrait du rôle ADMIN.
13. Le refus d'un ancien JWT lorsque les rôles actuels sont ambigus ou absents.
14. Une panne du contrôle du compte, le retour au fonctionnement normal,
    le prévol CORS Angular et le refus des requêtes sans authentification.
15. Le catalogue du sprint 2 : cultures et variétés, consultation par les trois rôles,
    modification réservée à l'administrateur, doublons, contraintes PostgreSQL et rattachement des variétés.
16. Les campagnes du sprint 2 : dates ISO dans PostgreSQL, consultation par les trois rôles,
    transitions réservées à l'administrateur, clôture en lecture seule et protection contre les modifications concurrentes,
    rattachement multiple aux parcelles, filtrage des identifiants et des noms, totaux sans doublons
    et perte d'accès après retrait de la dernière affectation concernée.
17. Les plantations du sprint 2 : création et modification par un agriculteur affecté,
    culture déduite de la variété, consultation par l'agronome, pagination PostgreSQL,
    refus de saisie par l'agronome, clôture en lecture seule et retrait immédiat d'accès.
18. Les observations agricoles : auteur déterminé côté backend, création et modification par l'agriculteur,
    consultation par l'agronome, pagination, clôture en lecture seule et refus d'accès après retrait d'affectation.
19. Les irrigations : volume et unité conservés, conversion litres/m³, calcul du total avec PostgreSQL,
    recalcul après modification, auteur, lecture par l'agronome, clôture et refus du total après retrait d'affectation.
20. Les fertilisations : enregistrement et correction des produits et quantités, auteur déterminé côté backend,
    consultation par l'agronome, pagination, clôture et retrait d'accès.
21. Les traitements : produit, cible et quantité conservés avec PostgreSQL, correction par l'agriculteur,
    consultation par l'agronome, clôture et refus d'accès après retrait d'affectation.
22. Les récoltes : plusieurs enregistrements en kg ou tonnes, total converti, rendement réel par hectare,
    recalcul après correction, auteur, consultation par l'agronome, clôture et retrait d'accès au bilan.
23. L'historique agricole unifié : cinq types réunis dans PostgreSQL, tri et pagination globale,
    filtres de type et de dates inclusives, lecture par les trois rôles, clôture et retrait d'affectation.
24. Le parcours complet du sprint 2 : catalogue, campagne, plantation, cinq types d'activité,
    conversions et rendement, partage entre deux agriculteurs et un agronome,
    retrait individuel d'affectation avec le même JWT, maintien des autres accès,
    réaffectation et clôture en lecture seule.
25. La localisation du sprint 3 : coordonnées nulles ou complètes, zéro conservé dans PostgreSQL,
    correction et effacement par l'administrateur, refus des valeurs partielles et hors limites,
    conservation des valeurs après un refus et consultation sans modification par les comptes affectés.
26. La météo par parcelle : fournisseur HTTP local avec une clé fictive, trois rôles réellement connectés,
    conversion des données et des probabilités, partage du cache entre parcelles et refus d'accès après retrait d'affectation.
27. Les alertes : stockage dans PostgreSQL pour une parcelle créée par l'API, réévaluation sans doublon
    et levée après réception de nouvelles valeurs qui n'atteignent plus les seuils.
28. L'API des alertes : filtres combinés et pagination PostgreSQL, lecture personnelle et répétée,
    indépendance des autres comptes, compteurs, retrait individuel d'affectation et réaffectation avec les mêmes JWT.
29. Le tableau de bord : agrégations et activités récentes avec PostgreSQL, filtres de période, campagne
    et parcelle, cumuls en m³ et kg sans doubler les parcelles partagées, lecture personnelle des alertes,
    consultation par les trois rôles et retrait immédiat d'accès avec les mêmes JWT.
30. Le parcours intégré du sprint 3 : collecte météo HTTP, génération sans doublon, lecture personnelle,
    compteurs du tableau de bord, panne fournisseur, source ancienne puis indisponible, retrait d'affectation,
    réaffectation et expiration à l'échéance. Seule l'horloge météo est contrôlée pour avancer le temps ;
    les JWT, comptes et persistances restent réels. Le fournisseur HTTP est local et fictif.

Les refus SQL sont déclenchés par une contrainte ajoutée uniquement dans la base jetable.
Un relais HTTP local provoque certaines réponses d'erreur ciblées avant de transmettre les autres appels au vrai Keycloak.
Il ne journalise ni les corps de requête ni les jetons.
Un client autorisant l'authentification directe est créé uniquement dans cette instance de test
pour obtenir de vrais JWT des comptes de recette ; la configuration Angular du projet reste inchangée.
Les tests optionnels sont désactivés lors d'un `mvn test` habituel.

Les deux conteneurs et leur stockage sont supprimés en fin de recette, y compris en cas d'échec.
Le rapport Maven est conservé dans `backend/target/recette-reelle.log`.

Résultat du 14 novembre 2026 : **30 tests réussis**, sans échec ni test ignoré.
La validation visuelle du sprint 3 utilise un Firefox isolé avec API/authentification fictives,
distinct de la recette PostgreSQL/Keycloak : voir [le guide de recette du sprint 3](../RECETTE_SPRINT_3.md).
Les confirmations utilisateur des sprints précédents restent consignées dans leurs propres guides.
