# Scénario de soutenance

## Préparation

```powershell
Get-Content .\sql\factures_devis_complet.sql -Raw | mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4
copy config\application-local.properties.example config\application-local.properties
# Modifier application-local.properties avec les paramètres de la base
mvn spring-boot:run
```

Ouvrir `http://localhost:8080/connexion`.

## Démonstration

1. Connexion avec un compte de démonstration.
2. Affichage du tableau de bord.
3. Recherche d'un client.
4. Affichage du catalogue.
5. Ouverture de la liste des documents.
6. Affichage des totaux d'un document.
7. Vérification SQL du total TTC de référence : `894017` FCFA.
8. Explication : MySQL calcule, Spring Boot affiche.
9. Présentation des tables, vues et procédures.
10. Présentation des erreurs métier refusées par les contraintes.

## Preuves à préparer

- capture de la connexion ;
- capture de la liste des clients ;
- capture du catalogue ;
- capture du total `894017` ;
- résultats des tests SQL ;
- PDF final ;
- journal d'audit ;
- historique Git ;
- résultat de `mvn clean package`.

## Explication de l'architecture

> Le navigateur envoie une requête au serveur Spring Boot. Le serveur contrôle la session et appelle MySQL avec JDBC. MySQL applique les contraintes, les déclencheurs et les procédures. Les vues calculent les montants. L'application affiche ensuite ces résultats.
