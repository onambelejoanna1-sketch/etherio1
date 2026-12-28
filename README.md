# etherio1

Application Etherio de gestion des factures et devis.


## Prérequis

- JDK 21 ;
- Maven ;
- MySQL Community Server 8.x ;
- un service MySQL démarré sur le port `3306`.

Vérifier les installations :

```cmd
java -version
javac -version
mvn -version
mysql --version
```

Toutes les commandes ci-dessous doivent être exécutées depuis la racine du projet.

## Installation de la base

Importer `sql\factures_devis_complet.sql` dans MySQL :

```cmd
mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4 < sql\factures_devis_complet.sql
```

Puis appliquer l'évolution R4 / R5 (sans perte de données, à faire aussi sur une base existante) :

```cmd
mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4 < sql\evolution_r4_r5.sql
```

Après cette mise à jour, lancer `mvn clean` une fois pour supprimer les anciennes classes compilées.

## Configurer une base existante

Créer le fichier local de connexion :

```cmd
copy config\application-local.properties.example config\application-local.properties
notepad config\application-local.properties
```

Modifier ces trois paramètres :

```properties
spring.datasource.url=jdbc:mysql://ADRESSE:PORT/NOM_BASE
spring.datasource.username=UTILISATEUR
spring.datasource.password=MOT_DE_PASSE
```

Spring Boot charge automatiquement `config/application-local.properties` au démarrage. Ce fichier ne doit pas être partagé, car il contient le mot de passe.

## Lancer l'application

Dans CMD :

```cmd
mvn spring-boot:run
```

Dans PowerShell :

```powershell
mvn spring-boot:run
```

Maven doit afficher que l'application Spring Boot est démarrée. Ne ferme pas ce terminal pendant l'utilisation de l'application.

Ouvrir ensuite :

```text
http://localhost:8080/connexion
```

## Comptes de démonstration

```text
admin       / Admin@2026
commercial  / Commercial@2026
comptable   / Comptable@2026
```

## Documentation

- `PLAN_ACTIONS.md` : feuille de route complète ;
- `docs/IMPLEMENTATION.md` : installation et méthode ;
- `docs/OBJECTIFS_PDF.md` : correspondance avec le PDF ;
- `docs/DECISIONS.md` : décisions d'architecture ;
- `docs/SOUTENANCE.md` : scénario de démonstration ;
- `sql/README.md` : installation de la base.

## Principe important

Les montants officiels proviennent des vues SQL :

```text
v_lignes_montant
v_totaux_section
v_totaux_document
v_reste_a_payer
```

Le code Java affiche les résultats de la base et ne remplace pas les règles métier SQL.
