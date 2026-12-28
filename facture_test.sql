-- Crée une facture de test puis l'émet (à lancer après sql/evolution_r4_r5.sql).
USE factures_devis;
START TRANSACTION;
INSERT INTO `DOCUMENT`(type_document,id_utilisateur,code_taux,code_client) VALUES ('FACTURE',3,'TVA_19_25','CLI-0007');
SET @id = LAST_INSERT_ID();
INSERT INTO FACTURE(id_document,date_echeance) VALUES (@id, DATE_ADD(CURDATE(), INTERVAL 30 DAY));
INSERT INTO SECTION VALUES (@id,1,'Fournitures');
INSERT INTO LIGNE VALUES (@id,1,1,'Disjoncteur DPN 16A',2,NULL,NULL,4500,'ART-001');
COMMIT;
CALL emettre_document(@id, 3, @numero);
SELECT numero, statut, code_client, total_ttc FROM v_reste_a_payer;
