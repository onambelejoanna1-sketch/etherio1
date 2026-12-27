# Décisions techniques

## D1 — Spring Boot plutôt que le serveur socket

Le serveur socket initial était utile pour tester les messages, mais il ne correspondait pas à l'architecture web en trois tiers demandée. Spring MVC fournit des routes HTTP lisibles et une séparation entre contrôleur, service et accès aux données.

## D2 — JdbcTemplate plutôt qu'un ORM

La base contient déjà les vues, procédures et déclencheurs métier. `JdbcTemplate` permet d'appeler directement MySQL sans déplacer les calculs dans Java.

## D3 — Calculs côté base

Les vues `v_lignes_montant`, `v_totaux_section`, `v_totaux_document` et `v_reste_a_payer` sont la source officielle des montants. Java affiche les valeurs retournées.

## D4 — Thymeleaf

Thymeleaf est suffisant pour une application étudiante et permet de produire rapidement des pages serveur sans ajouter un deuxième projet JavaScript.

## D5 — MySQL local

Le projet utilise MySQL Community Server installé localement. Cela évite Docker et correspond à une installation classique sur les postes étudiants. La base est importée directement avec le client `mysql.exe`.

## D6 — Nettoyage du prototype

Les classes Swing, le serveur socket et leurs fichiers compilés ont été supprimés. Ils ne correspondaient plus à l'architecture web finale et créaient une confusion au lancement du projet.
