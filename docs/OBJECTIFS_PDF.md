# Correspondance avec les objectifs du PDF

| Objectif | Réponse du projet | État |
|---|---|---|
| Trois tiers | Spring Boot, JDBC, MySQL | En place |
| Base normalisée | Script MySQL fourni | En place |
| Calculs côté base | Vues `v_totaux_*` | En place |
| Authentification | Session + BCrypt | En place |
| Clients | Liste, recherche, création, archivage | En place |
| Catalogue | Consultation et recherche | En place |
| Objectifs R4 et R5 | Voir `docs/R4_R5.md` | Code écrit, à valider sur MySQL |

## Critère final

```text
Connexion → client → article → devis → calcul SQL → émission → PDF
→ acceptation → facture → règlement → reste à payer → journal
```
