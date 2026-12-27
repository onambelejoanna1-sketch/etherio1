# Installation SQL

Le script SQL complet est disponible dans ce dossier sous le nom `factures_devis_complet.sql`.

## Installation

Installe **MySQL Community Server 8.x** avec l'installateur officiel Windows. MySQL Workbench est facultatif.

Vérifie ensuite :

```powershell
mysql --version
```

Si `mysql` est introuvable, ajoute le dossier `bin` de ton installation MySQL au `PATH` Windows. Le chemin dépend de la version installée.

Depuis PowerShell, exécute la base localement :

```powershell
Get-Content .\sql\factures_devis_complet.sql -Raw | mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4
```

Le script demande le mot de passe MySQL et utilise `127.0.0.1:3306` par défaut.

Depuis CMD, utilise plutôt la redirection suivante :

```powershell
mysql -h 127.0.0.1 -P 3306 -u root -p --default-character-set=utf8mb4 < sql\factures_devis_complet.sql
```

## Vérification

```sql
USE factures_devis;
SHOW TABLES;
SELECT * FROM v_totaux_document WHERE id_document = 1;
```

Le document de référence doit donner un total TTC de `894017` FCFA.

Les déclencheurs de règlement utilisent `v_totaux_document`. La vue doit donc être créée avant `trg_reglement_bi` et `trg_reglement_ai` si MySQL refuse la création dans l'ordre original.
