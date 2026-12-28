-- EBD-10 : plans d'exécution avant et après les 3 index. Capturer les deux sorties pour le rapport.
-- Sur une base de démonstration très petite, l'optimiseur peut préférer un parcours complet.
USE factures_devis;
ALTER TABLE `DOCUMENT` DROP INDEX idx_document_type_statut_date;
ALTER TABLE CLIENT DROP INDEX idx_client_nom;
ALTER TABLE REGLEMENT DROP INDEX idx_reglement_date;

SELECT 'AVANT' AS etape;
EXPLAIN SELECT id_document, numero FROM `DOCUMENT` WHERE type_document='FACTURE' AND statut='EMISE' AND date_emission >= '2026-01-01';
EXPLAIN SELECT code_client, nom_client FROM CLIENT WHERE nom_client LIKE 'Soc%';
EXPLAIN SELECT num_reglement, montant FROM REGLEMENT WHERE date_reglement BETWEEN '2026-12-01' AND '2026-12-31';

CREATE INDEX idx_document_type_statut_date ON `DOCUMENT`(type_document,statut,date_emission);
CREATE INDEX idx_client_nom ON CLIENT(nom_client);
CREATE INDEX idx_reglement_date ON REGLEMENT(date_reglement);

SELECT 'APRES' AS etape;
EXPLAIN SELECT id_document, numero FROM `DOCUMENT` WHERE type_document='FACTURE' AND statut='EMISE' AND date_emission >= '2026-01-01';
EXPLAIN SELECT code_client, nom_client FROM CLIENT WHERE nom_client LIKE 'Soc%';
EXPLAIN SELECT num_reglement, montant FROM REGLEMENT WHERE date_reglement BETWEEN '2026-12-01' AND '2026-12-31';
