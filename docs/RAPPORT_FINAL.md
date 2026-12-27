# Rapport final — Factures & Devis

> Ce fichier est le modèle du rapport final. Les éléments entre crochets doivent être remplacés par les preuves du groupe.

## 1. Présentation

Le projet est une application de gestion commerciale permettant de créer des devis, de les émettre, de les convertir en factures, d'enregistrer des règlements et de produire des documents PDF.

## 2. Architecture

```text
Navigateur → Spring Boot / Thymeleaf → JDBC → MySQL
```

La base de données porte les contraintes métier et les calculs. L'application contrôle les sessions, appelle les procédures et affiche les résultats.

## 3. Objectifs SMART

| Objectif | Mesure | Preuve | État |
|---|---|---|---|
| Calculer les totaux en base | CT-01 = 894017 FCFA | capture SQL + capture écran | [ ] |
| Valider les entrées | CT-03 et CT-04 refusés | sortie des tests | [ ] |
| Émettre un document | numéro sans doublon | deux émissions testées | [ ] |
| Générer un PDF | PDF lisible et complet | fichier PDF | [ ] |
| Gérer les règlements | reste à payer correct | capture facture | [ ] |

## 4. Exigences métier

Les règles sont principalement garanties par :

- clés étrangères ;
- contraintes `CHECK` ;
- contraintes `UNIQUE` ;
- déclencheurs ;
- procédures stockées ;
- rôles SQL.

## 5. Tests de recette

| Référence | Test | Résultat attendu | Résultat obtenu |
|---|---|---|---|
| CT-01 | Total du document de référence | 894017 FCFA | [ ] |
| CT-02 | Montants en lettres | 14 cas corrects | [ ] |
| CT-03 | Prix ou quantité invalides | insertion refusée | [ ] |
| CT-04 | Désignation en double | insertion refusée | [ ] |
| CT-05 | Modification après émission | modification refusée | [ ] |
| CT-06 | Émissions concurrentes | numéros distincts | [ ] |

## 6. Trois indicateurs à publier

Chaque rapport d'étape doit contenir :

1. **Objectifs SMART** : objectifs atteints, en cours et en retard ;
2. **Exigences M opérationnelles** : nombre de tests réussis et nombre de tests restants ;
3. **Commits par membre** : extrait de `git shortlog` ou d'un tableau équivalent.

Commandes utiles :

```powershell
git shortlog -sn --all
git log --oneline --decorate -20
```

## 7. Limites connues

Documenter ici les fonctionnalités non terminées plutôt que de les présenter comme achevées.

## 8. Conclusion

Le projet est validé lorsque le scénario complet de `docs/SOUTENANCE.md` fonctionne sur une base neuve sans modification directe des données pendant la démonstration.
