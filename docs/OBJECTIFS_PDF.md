# Correspondance avec les objectifs du PDF

| Objectif | Réponse du projet | État |
|---|---|---|
| Trois tiers | Spring Boot, JDBC, MySQL | En place |
| Base normalisée | Script MySQL fourni | En place |
| Calculs côté base | Vues `v_totaux_*` | En place |
| Authentification | Session + BCrypt | En place |
| Clients | Liste, recherche, création, archivage | En place |
| Catalogue | Consultation et recherche | En place |
| Éditeur de devis | Prévu dans l'application web | À terminer |
| Cycle des documents | Procédures SQL disponibles | Intégration à terminer |
| Numérotation sans trou | `emettre_document` | SQL disponible |
| Montant en lettres | Fonction MySQL | SQL disponible |
| Règlements | Tables, vue et triggers | Intégration à terminer |
| Avoirs | Procédure SQL | Intégration à terminer |
| PDF | Dépendance et emplacement prévus | À terminer |
| Tableau de bord | Liste de documents en place | À compléter |
| Journal d'audit | Table SQL disponible | À compléter côté application |
| Tests CT-01 à CT-06 | À automatiser | À terminer |

## Critère final

```text
Connexion → client → article → devis → calcul SQL → émission → PDF
→ acceptation → facture → règlement → reste à payer → journal
```
