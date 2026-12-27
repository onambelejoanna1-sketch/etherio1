# Documentation d'implémentation

## 1. Situation de départ

Le projet initial était un prototype Java Swing avec un serveur socket. Les interfaces affichaient des données fictives et les classes `Ligne`, `Section` et `Document` réalisaient les calculs localement.

Le plan d'accélération demande une architecture en trois tiers et des calculs officiels côté base. La cible retenue est donc :

```text
Navigateur → Spring MVC → JdbcTemplate → MySQL
```

## 2. Modifications réalisées

### Projet et déploiement

- ajout de `pom.xml` ;
- ajout de l'application Spring Boot ;
- ajout de la configuration MySQL par variables d'environnement ;
- import SQL direct avec le client MySQL local ;
- suppression des anciens écrans Swing et du serveur socket devenus inutiles.

### Accès aux données

Les repositories JDBC ajoutés sont :

- `UtilisateurRepository` : compte et hash BCrypt ;
- `ClientRepository` : recherche, création, archivage ;
- `ArticleRepository` : consultation du catalogue ;
- `DocumentRepository` : lecture de `v_totaux_document`.

### Pages disponibles

```text
/connexion
/tableau-de-bord
/clients
/clients/nouveau
/articles
/documents
/documents/{id}/totaux
```

Les montants affichés dans les pages Documents sont lus dans la vue SQL `v_totaux_document`. Ils ne sont pas recalculés dans Java.

## 3. Installation complète

### Prérequis

- JDK 21 ;
- Maven ;
- MySQL Community Server 8.x ;
- le script SQL du projet.

Vérifier :

```cmd
java -version
javac -version
mvn -version
mysql --version
```

Toutes les commandes sont lancées depuis la racine du projet.

### Base de données locale

Vérifier que le service MySQL est démarré et que `mysql.exe` est accessible dans le `PATH`, puis exécuter :

```powershell
Get-Content .\sql\factures_devis_complet.sql -Raw | mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4
```

Créer ensuite la configuration locale de l'application :

```cmd
copy config\application-local.properties.example config\application-local.properties
notepad config\application-local.properties
```

Renseigner l'URL, l'utilisateur et le mot de passe de la base existante.

Le script utilise MySQL sur `127.0.0.1:3306` et demande le mot de passe de l'utilisateur `root`.

### Application

```powershell
mvn spring-boot:run
```

Ouvrir ensuite `http://localhost:8080/connexion`.

### Compilation

```powershell
mvn clean package
```

## 4. Parcours de vérification

1. Se connecter avec un utilisateur de la table `UTILISATEUR`.
2. Ouvrir le tableau de bord.
3. Rechercher un client.
4. Ouvrir le catalogue.
5. Ouvrir les documents.
6. Ouvrir les totaux d'un document.
7. Vérifier que le total correspond à `v_totaux_document`.

## 5. Difficultés corrigées

### `Math.powExact`

Cette méthode n'existe pas en Java 21. Les appels ont été remplacés par une méthode locale calculant précisément les puissances de dix dans `TotalLabel`.

### Ancien `main`

Le serveur initial avait `main()` au lieu de `main(String[] args)`. Il a été corrigé pour respecter le lanceur Java.

### Calculs dupliqués

Les anciennes classes de calcul Swing ont été supprimées. L'application web utilise les vues SQL comme source officielle.

## 6. Travail restant pour la cible complète

- créer et modifier les articles depuis l'interface ;
- construire l'éditeur complet de devis ;
- appeler `emettre_document` depuis Java ;
- ajouter acceptation, refus et expiration ;
- appeler la conversion devis-facture ;
- implémenter règlements et avoirs ;
- générer les PDF ;
- compléter le tableau de bord ;
- écrire les tests CT-01 à CT-06 ;
- ajouter les écritures automatiques dans `JOURNAL`.

Ces étapes sont détaillées dans `PLAN_ACTIONS.md`.
