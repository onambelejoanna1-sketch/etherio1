-- Évolution R4 / R5 : à exécuter APRÈS factures_devis_complet.sql (ne supprime aucune donnée).
--   mysql -u root -p --default-character-set=utf8mb4 < sql\evolution_r4_r5.sql
-- Le script peut être relancé sans erreur.
SET NAMES utf8mb4;
USE factures_devis;

DROP PROCEDURE IF EXISTS _evolution_schema;
DELIMITER $$
CREATE PROCEDURE _evolution_schema()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='ENTREPRISE' AND column_name='telephone') THEN
    ALTER TABLE ENTREPRISE ADD COLUMN telephone VARCHAR(60), ADD COLUMN email VARCHAR(150);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='ARTICLE' AND column_name='archive') THEN
    ALTER TABLE ARTICLE ADD COLUMN archive TINYINT(1) NOT NULL DEFAULT 0;
  END IF;
  -- RG-13 : un devis peut donner plusieurs factures (acompte, situations, solde).
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='FACTURE' AND index_name='idx_facture_devis') THEN
    ALTER TABLE FACTURE ADD INDEX idx_facture_devis (id_document_devis);
  END IF;
  IF EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='FACTURE' AND index_name='uq_facture_devis') THEN
    ALTER TABLE FACTURE DROP INDEX uq_facture_devis;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='FACTURE' AND column_name='pourcentage') THEN
    ALTER TABLE FACTURE ADD COLUMN pourcentage DECIMAL(5,2) NOT NULL DEFAULT 100;
  END IF;
  -- Une facture ne peut recevoir qu'un avoir (annulation totale).
  IF NOT EXISTS (SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='AVOIR' AND index_name='uq_avoir_facture') THEN
    ALTER TABLE AVOIR ADD UNIQUE KEY uq_avoir_facture (id_document_facture);
  END IF;
END$$
DELIMITER ;
CALL _evolution_schema();
DROP PROCEDURE _evolution_schema;

CREATE TABLE IF NOT EXISTS COMPTE_CLIENT (
  code_client VARCHAR(30) PRIMARY KEY,
  hash_mot_de_passe VARCHAR(100) NOT NULL,
  FOREIGN KEY (code_client) REFERENCES CLIENT(code_client)
) ENGINE=InnoDB;

-- Une facture annulée par avoir ne doit plus rien.
CREATE OR REPLACE VIEW v_reste_a_payer AS
SELECT f.id_document AS id_document_facture, d.numero, d.statut, d.code_client,
       t.total_ttc, COALESCE(SUM(r.montant),0) AS total_regle,
       IF(d.statut='ANNULEE_AVOIR', 0, GREATEST(t.total_ttc-COALESCE(SUM(r.montant),0),0)) AS reste_a_payer,
       f.date_echeance
FROM FACTURE f JOIN `DOCUMENT` d ON d.id_document=f.id_document
JOIN v_totaux_document t ON t.id_document=f.id_document
LEFT JOIN REGLEMENT r ON r.id_document_facture=f.id_document
GROUP BY f.id_document,d.numero,d.statut,d.code_client,t.total_ttc,f.date_echeance;

DROP PROCEDURE IF EXISTS verifier_identite;
DROP PROCEDURE IF EXISTS numeroter_document;
DROP PROCEDURE IF EXISTS emettre_document;
DROP PROCEDURE IF EXISTS copier_contenu;
DROP PROCEDURE IF EXISTS dupliquer_devis;
DROP PROCEDURE IF EXISTS convertir_devis;
DROP PROCEDURE IF EXISTS changer_statut_devis;
DROP PROCEDURE IF EXISTS expirer_devis;
DROP PROCEDURE IF EXISTS enregistrer_reglement;
DROP PROCEDURE IF EXISTS creer_avoir;

DELIMITER $$

-- Un compte SQL personnel ne peut agir que sous sa propre identité.
-- Seuls le serveur (app_factures, session authentifiée) et root transmettent un autre identifiant.
CREATE PROCEDURE verifier_identite(IN p_user INT)
BEGIN
  IF SUBSTRING_INDEX(USER(),'@',1) NOT IN ('app_factures','root') AND NOT EXISTS (
       SELECT 1 FROM UTILISATEUR WHERE id_utilisateur=p_user AND actif=1 AND login=SUBSTRING_INDEX(USER(),'@',1)) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Identité refusée : ce compte SQL ne peut pas agir pour cet utilisateur.';
  END IF;
END$$

-- Interne : attribue le numéro suivant. L'appelant gère la transaction.
CREATE PROCEDURE numeroter_document(IN p_id INT, IN p_user INT, OUT p_numero VARCHAR(50))
BEGIN
  DECLARE v_type VARCHAR(20); DECLARE v_statut VARCHAR(30); DECLARE v_role VARCHAR(50);
  DECLARE v_annee INT; DECLARE v_n INT; DECLARE v_nb INT;
  CALL verifier_identite(p_user);
  SELECT type_document, statut INTO v_type, v_statut FROM `DOCUMENT` WHERE id_document=p_id FOR UPDATE;
  IF v_type IS NULL THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Document introuvable.'; END IF;
  IF v_statut <> 'BROUILLON' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Ce document est déjà émis.'; END IF;
  SELECT role INTO v_role FROM UTILISATEUR WHERE id_utilisateur=p_user AND actif=1;
  IF v_role IS NULL
     OR (v_type='DEVIS' AND v_role NOT IN ('ADMIN','COMMERCIAL'))
     OR (v_type<>'DEVIS' AND v_role NOT IN ('ADMIN','COMPTABLE')) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Votre rôle ne permet pas d''émettre ce document.';
  END IF;
  SELECT COUNT(*) INTO v_nb FROM LIGNE WHERE id_document=p_id;
  IF v_nb=0 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document sans ligne ne peut pas être émis.'; END IF;
  SET v_annee=YEAR(CURDATE());
  -- Verrou exclusif direct sur le compteur : évite l'interblocage entre deux sessions.
  INSERT INTO COMPTEUR(type_document,annee,derniere_valeur) VALUES(v_type,v_annee,1)
    ON DUPLICATE KEY UPDATE derniere_valeur=derniere_valeur+1;
  SELECT derniere_valeur INTO v_n FROM COMPTEUR WHERE type_document=v_type AND annee=v_annee FOR UPDATE;
  SET p_numero=CONCAT(CASE v_type WHEN 'DEVIS' THEN 'DEV' WHEN 'FACTURE' THEN 'FAC' ELSE 'AV' END,'-',v_annee,'-',LPAD(v_n,4,'0'));
  UPDATE `DOCUMENT` SET numero=p_numero, date_emission=CURDATE(),
         statut=CASE v_type WHEN 'DEVIS' THEN 'ENVOYE' WHEN 'FACTURE' THEN 'EMISE' ELSE 'EMIS' END
   WHERE id_document=p_id;
  INSERT INTO JOURNAL(action,table_cible,id_cible,detail,id_utilisateur)
  VALUES('EMISSION','DOCUMENT',p_numero,CONCAT('Emission de ',p_numero),p_user);
END$$

CREATE PROCEDURE emettre_document(IN p_id_document INT, IN p_id_utilisateur INT, OUT p_numero VARCHAR(50))
BEGIN
  DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
  START TRANSACTION;
  CALL numeroter_document(p_id_document, p_id_utilisateur, p_numero);
  COMMIT;
END$$

-- Interne : copie sections et lignes d'un document vers un brouillon.
CREATE PROCEDURE copier_contenu(IN p_source INT, IN p_cible INT)
BEGIN
  INSERT INTO SECTION(id_document,num_section,titre_section)
  SELECT p_cible,num_section,titre_section FROM SECTION WHERE id_document=p_source;
  INSERT INTO LIGNE(id_document,num_section,num_ligne,libelle_ligne,quantite,nb_jours,nb_personnes,pu_applique_ht,ref_article)
  SELECT p_cible,num_section,num_ligne,libelle_ligne,quantite,nb_jours,nb_personnes,pu_applique_ht,ref_article
    FROM LIGNE WHERE id_document=p_source;
END$$

CREATE PROCEDURE dupliquer_devis(IN p_devis INT, IN p_user INT, OUT p_nouveau INT)
BEGIN
  DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
  START TRANSACTION;
  CALL verifier_identite(p_user);
  IF NOT EXISTS (SELECT 1 FROM DEVIS WHERE id_document=p_devis) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Devis introuvable.';
  END IF;
  INSERT INTO `DOCUMENT`(type_document,taux_remise,montant_remise,exonere,motif_exoneration,id_utilisateur,code_taux,code_client,id_adresse_facturation,id_adresse_execution)
  SELECT 'DEVIS',taux_remise,montant_remise,exonere,motif_exoneration,p_user,code_taux,code_client,id_adresse_facturation,id_adresse_execution
    FROM `DOCUMENT` WHERE id_document=p_devis;
  SET p_nouveau=LAST_INSERT_ID();
  INSERT INTO DEVIS SELECT p_nouveau, duree_validite_jours FROM DEVIS WHERE id_document=p_devis;
  CALL copier_contenu(p_devis, p_nouveau);
  COMMIT;
END$$

CREATE PROCEDURE convertir_devis(IN p_devis INT, IN p_user INT, IN p_echeance DATE, IN p_pct DECIMAL(5,2), OUT p_facture INT)
BEGIN
  DECLARE v_statut VARCHAR(30); DECLARE v_deja DECIMAL(7,2);
  DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
  START TRANSACTION;
  CALL verifier_identite(p_user);
  SELECT statut INTO v_statut FROM `DOCUMENT` WHERE id_document=p_devis AND type_document='DEVIS' FOR UPDATE;
  IF v_statut IS NULL OR v_statut<>'ACCEPTE' THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Seul un devis accepté peut être facturé.';
  END IF;
  SELECT COALESCE(SUM(f.pourcentage),0) INTO v_deja FROM FACTURE f JOIN `DOCUMENT` d ON d.id_document=f.id_document
   WHERE f.id_document_devis=p_devis AND d.statut<>'ANNULEE_AVOIR';
  IF p_pct IS NULL OR p_pct<=0 OR v_deja+p_pct>100 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='La part demandée dépasse le reste à facturer sur ce devis.';
  END IF;
  INSERT INTO `DOCUMENT`(type_document,taux_remise,montant_remise,exonere,motif_exoneration,id_utilisateur,code_taux,code_client,id_adresse_facturation,id_adresse_execution)
  SELECT 'FACTURE',taux_remise,ROUND(montant_remise*p_pct/100,0),exonere,motif_exoneration,p_user,code_taux,code_client,id_adresse_facturation,id_adresse_execution
    FROM `DOCUMENT` WHERE id_document=p_devis;
  SET p_facture=LAST_INSERT_ID();
  INSERT INTO FACTURE(id_document,date_echeance,id_document_devis,pourcentage) VALUES(p_facture,p_echeance,p_devis,p_pct);
  CALL copier_contenu(p_devis, p_facture);
  IF p_pct<100 THEN
    UPDATE LIGNE SET pu_applique_ht=ROUND(pu_applique_ht*p_pct/100,0),
      libelle_ligne=LEFT(CONCAT(libelle_ligne,' (',p_pct,' %)'),255) WHERE id_document=p_facture;
  END IF;
  INSERT INTO JOURNAL(action,table_cible,id_cible,detail,id_utilisateur)
  VALUES('CONVERSION','DOCUMENT',p_devis,CONCAT('Devis facturé à ',p_pct,' % : facture ',p_facture),p_user);
  COMMIT;
END$$

CREATE PROCEDURE changer_statut_devis(IN p_devis INT, IN p_statut VARCHAR(30), IN p_user INT)
BEGIN
  DECLARE v_statut VARCHAR(30); DECLARE v_fin DATE;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
  START TRANSACTION;
  CALL verifier_identite(p_user);
  SELECT d.statut, DATE_ADD(d.date_emission, INTERVAL v.duree_validite_jours DAY) INTO v_statut, v_fin
    FROM `DOCUMENT` d JOIN DEVIS v ON v.id_document=d.id_document WHERE d.id_document=p_devis FOR UPDATE;
  IF v_statut IS NULL OR v_statut<>'ENVOYE' OR p_statut NOT IN ('ACCEPTE','REFUSE') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Changement de statut impossible.';
  END IF;
  IF p_statut='ACCEPTE' AND v_fin < CURDATE() THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Ce devis a expiré.';
  END IF;
  UPDATE `DOCUMENT` SET statut=p_statut WHERE id_document=p_devis;
  INSERT INTO JOURNAL(action,table_cible,id_cible,detail,id_utilisateur)
  VALUES(p_statut,'DOCUMENT',p_devis,'Changement de statut du devis',p_user);
  COMMIT;
END$$

CREATE PROCEDURE expirer_devis()
BEGIN
  UPDATE `DOCUMENT` d JOIN DEVIS v ON v.id_document=d.id_document
     SET d.statut='EXPIRE'
   WHERE d.statut='ENVOYE' AND DATE_ADD(d.date_emission, INTERVAL v.duree_validite_jours DAY) < CURDATE();
END$$

CREATE PROCEDURE enregistrer_reglement(IN p_facture INT, IN p_montant DECIMAL(15,2), IN p_mode VARCHAR(50),
                                       IN p_reference VARCHAR(100), IN p_user INT, OUT p_num VARCHAR(50))
BEGIN
  DECLARE v_n INT;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
  START TRANSACTION;
  CALL verifier_identite(p_user);
  INSERT INTO COMPTEUR(type_document,annee,derniere_valeur) VALUES('REGLEMENT',YEAR(CURDATE()),1)
    ON DUPLICATE KEY UPDATE derniere_valeur=derniere_valeur+1;
  SELECT derniere_valeur INTO v_n FROM COMPTEUR WHERE type_document='REGLEMENT' AND annee=YEAR(CURDATE()) FOR UPDATE;
  SET p_num=CONCAT('REG-',YEAR(CURDATE()),'-',LPAD(v_n,4,'0'));
  INSERT INTO REGLEMENT VALUES(p_num,CURDATE(),p_montant,p_mode,p_reference,p_facture);
  INSERT INTO JOURNAL(action,table_cible,id_cible,detail,id_utilisateur)
  VALUES('REGLEMENT','REGLEMENT',p_num,CONCAT('Règlement de ',p_montant),p_user);
  COMMIT;
END$$

CREATE PROCEDURE creer_avoir(IN p_facture INT, IN p_motif VARCHAR(255), IN p_user INT, OUT p_avoir INT, OUT p_numero VARCHAR(50))
BEGIN
  DECLARE v_statut VARCHAR(30);
  DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;
  START TRANSACTION;
  CALL verifier_identite(p_user);
  SELECT statut INTO v_statut FROM `DOCUMENT` WHERE id_document=p_facture AND type_document='FACTURE' FOR UPDATE;
  IF v_statut IS NULL OR v_statut NOT IN ('EMISE','PART_PAYEE','PAYEE') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un avoir ne porte que sur une facture émise non annulée.';
  END IF;
  IF p_motif IS NULL OR TRIM(p_motif)='' THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Le motif de l''avoir est obligatoire.';
  END IF;
  INSERT INTO `DOCUMENT`(type_document,taux_remise,montant_remise,exonere,motif_exoneration,id_utilisateur,code_taux,code_client,id_adresse_facturation,id_adresse_execution)
  SELECT 'AVOIR',taux_remise,montant_remise,exonere,motif_exoneration,p_user,code_taux,code_client,id_adresse_facturation,id_adresse_execution
    FROM `DOCUMENT` WHERE id_document=p_facture;
  SET p_avoir=LAST_INSERT_ID();
  INSERT INTO AVOIR(id_document,motif_avoir,id_document_facture) VALUES(p_avoir,p_motif,p_facture);
  CALL copier_contenu(p_facture, p_avoir);
  CALL numeroter_document(p_avoir, p_user, p_numero);
  UPDATE `DOCUMENT` SET statut='ANNULEE_AVOIR' WHERE id_document=p_facture;
  COMMIT;
END$$

-- ============ Déclencheurs : immuabilité (EBD-06) ============
DROP TRIGGER IF EXISTS trg_document_bi$$
CREATE TRIGGER trg_document_bi BEFORE INSERT ON `DOCUMENT` FOR EACH ROW
BEGIN
  IF NEW.statut<>'BROUILLON' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document se crée en brouillon.'; END IF;
END$$

DROP TRIGGER IF EXISTS trg_document_bu$$
CREATE TRIGGER trg_document_bu BEFORE UPDATE ON `DOCUMENT` FOR EACH ROW
BEGIN
  IF OLD.statut<>'BROUILLON' THEN
    IF NOT (NEW.numero<=>OLD.numero AND NEW.type_document<=>OLD.type_document AND NEW.date_creation<=>OLD.date_creation
        AND NEW.date_emission<=>OLD.date_emission AND NEW.taux_remise<=>OLD.taux_remise AND NEW.montant_remise<=>OLD.montant_remise
        AND NEW.exonere<=>OLD.exonere AND NEW.motif_exoneration<=>OLD.motif_exoneration AND NEW.id_utilisateur<=>OLD.id_utilisateur
        AND NEW.code_taux<=>OLD.code_taux AND NEW.code_client<=>OLD.code_client
        AND NEW.id_adresse_facturation<=>OLD.id_adresse_facturation AND NEW.id_adresse_execution<=>OLD.id_adresse_execution) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
    END IF;
    IF NEW.statut<>OLD.statut AND NOT (
         (OLD.type_document='DEVIS' AND OLD.statut='ENVOYE' AND NEW.statut IN ('ACCEPTE','REFUSE','EXPIRE'))
      OR (OLD.type_document='FACTURE' AND OLD.statut='EMISE' AND NEW.statut IN ('PART_PAYEE','PAYEE','ANNULEE_AVOIR'))
      OR (OLD.type_document='FACTURE' AND OLD.statut='PART_PAYEE' AND NEW.statut IN ('PAYEE','ANNULEE_AVOIR'))
      OR (OLD.type_document='FACTURE' AND OLD.statut='PAYEE' AND NEW.statut='ANNULEE_AVOIR')) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Transition de statut interdite.';
    END IF;
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_document_bd$$
CREATE TRIGGER trg_document_bd BEFORE DELETE ON `DOCUMENT` FOR EACH ROW
BEGIN
  IF OLD.statut<>'BROUILLON' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis ne se supprime pas.'; END IF;
END$$
DELIMITER ;

DELIMITER $$
DROP TRIGGER IF EXISTS trg_ligne_bi$$
CREATE TRIGGER trg_ligne_bi BEFORE INSERT ON LIGNE FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=NEW.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_ligne_bu$$
CREATE TRIGGER trg_ligne_bu BEFORE UPDATE ON LIGNE FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=OLD.id_document AND statut<>'BROUILLON') OR EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=NEW.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_ligne_bd$$
CREATE TRIGGER trg_ligne_bd BEFORE DELETE ON LIGNE FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=OLD.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_section_bi$$
CREATE TRIGGER trg_section_bi BEFORE INSERT ON SECTION FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=NEW.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_section_bu$$
CREATE TRIGGER trg_section_bu BEFORE UPDATE ON SECTION FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=OLD.id_document AND statut<>'BROUILLON') OR EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=NEW.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_section_bd$$
CREATE TRIGGER trg_section_bd BEFORE DELETE ON SECTION FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=OLD.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_devis_bi$$
CREATE TRIGGER trg_devis_bi BEFORE INSERT ON DEVIS FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=NEW.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_devis_bu$$
CREATE TRIGGER trg_devis_bu BEFORE UPDATE ON DEVIS FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=OLD.id_document AND statut<>'BROUILLON') OR EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=NEW.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_devis_bd$$
CREATE TRIGGER trg_devis_bd BEFORE DELETE ON DEVIS FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=OLD.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_facture_bi$$
CREATE TRIGGER trg_facture_bi BEFORE INSERT ON FACTURE FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=NEW.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_facture_bu$$
CREATE TRIGGER trg_facture_bu BEFORE UPDATE ON FACTURE FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=OLD.id_document AND statut<>'BROUILLON') OR EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=NEW.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_facture_bd$$
CREATE TRIGGER trg_facture_bd BEFORE DELETE ON FACTURE FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=OLD.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_avoir_bi$$
CREATE TRIGGER trg_avoir_bi BEFORE INSERT ON AVOIR FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=NEW.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_avoir_bu$$
CREATE TRIGGER trg_avoir_bu BEFORE UPDATE ON AVOIR FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=OLD.id_document AND statut<>'BROUILLON') OR EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=NEW.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_avoir_bd$$
CREATE TRIGGER trg_avoir_bd BEFORE DELETE ON AVOIR FOR EACH ROW
BEGIN
  IF EXISTS (SELECT 1 FROM `DOCUMENT` WHERE id_document=OLD.id_document AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document émis est immuable.';
  END IF;
END$$

-- Le taux et la nature d'article entrent dans les calculs : figés dès qu'un document émis les utilise.
DROP TRIGGER IF EXISTS trg_taux_bu$$
CREATE TRIGGER trg_taux_bu BEFORE UPDATE ON TAUX_TVA FOR EACH ROW
BEGIN
  IF NEW.taux<>OLD.taux AND EXISTS (SELECT 1 FROM `DOCUMENT` WHERE code_taux=OLD.code_taux AND statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Ce taux figure sur des documents émis : créez un nouveau taux.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_article_bu$$
CREATE TRIGGER trg_article_bu BEFORE UPDATE ON ARTICLE FOR EACH ROW
BEGIN
  IF NEW.nature_article<>OLD.nature_article AND EXISTS (SELECT 1 FROM LIGNE l JOIN `DOCUMENT` d ON d.id_document=l.id_document
       WHERE l.ref_article=OLD.ref_article AND d.statut<>'BROUILLON') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='La nature de cet article figure sur des documents émis.';
  END IF;
END$$

-- ============ Règlements (EF-12) ============
DROP TRIGGER IF EXISTS trg_reglement_bi$$
CREATE TRIGGER trg_reglement_bi BEFORE INSERT ON REGLEMENT FOR EACH ROW
BEGIN
  DECLARE v_statut VARCHAR(30); DECLARE v_total DECIMAL(15,2); DECLARE v_regle DECIMAL(15,2);
  SELECT statut INTO v_statut FROM `DOCUMENT` WHERE id_document=NEW.id_document_facture FOR UPDATE;
  IF v_statut IS NULL OR v_statut NOT IN ('EMISE','PART_PAYEE') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Cette facture n''accepte pas de règlement.';
  END IF;
  SELECT total_ttc INTO v_total FROM v_totaux_document WHERE id_document=NEW.id_document_facture;
  SELECT COALESCE(SUM(montant),0) INTO v_regle FROM REGLEMENT WHERE id_document_facture=NEW.id_document_facture;
  IF NEW.montant > v_total - v_regle THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Règlement supérieur au reste à payer.';
  END IF;
END$$

DROP TRIGGER IF EXISTS trg_reglement_ai$$
CREATE TRIGGER trg_reglement_ai AFTER INSERT ON REGLEMENT FOR EACH ROW
BEGIN
  DECLARE v_total DECIMAL(15,2); DECLARE v_regle DECIMAL(15,2);
  SELECT total_ttc INTO v_total FROM v_totaux_document WHERE id_document=NEW.id_document_facture;
  SELECT COALESCE(SUM(montant),0) INTO v_regle FROM REGLEMENT WHERE id_document_facture=NEW.id_document_facture;
  UPDATE `DOCUMENT` SET statut=IF(v_regle>=v_total,'PAYEE','PART_PAYEE') WHERE id_document=NEW.id_document_facture;
END$$

DROP TRIGGER IF EXISTS trg_reglement_bu$$
CREATE TRIGGER trg_reglement_bu BEFORE UPDATE ON REGLEMENT FOR EACH ROW
BEGIN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un règlement enregistré ne se modifie pas.';
END$$

DROP TRIGGER IF EXISTS trg_reglement_bd$$
CREATE TRIGGER trg_reglement_bd BEFORE DELETE ON REGLEMENT FOR EACH ROW
BEGIN
  SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un règlement enregistré ne se supprime pas.';
END$$
DELIMITER ;

-- ============ Rôles SQL (EBD-09) ============
CREATE ROLE IF NOT EXISTS 'role_admin', 'role_commercial', 'role_comptable';
GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE ON factures_devis.* TO 'role_admin';
GRANT SELECT ON factures_devis.* TO 'role_commercial', 'role_comptable';
GRANT INSERT, UPDATE ON factures_devis.CLIENT TO 'role_commercial';
GRANT INSERT, UPDATE ON factures_devis.ADRESSE TO 'role_commercial';
GRANT INSERT, UPDATE ON factures_devis.ARTICLE TO 'role_commercial';
-- Jamais statut, numero ni date_emission : l'émission passe uniquement par la procédure.
REVOKE IF EXISTS INSERT, UPDATE ON factures_devis.`DOCUMENT` FROM 'role_commercial';
GRANT INSERT (type_document,taux_remise,montant_remise,exonere,motif_exoneration,id_utilisateur,code_taux,code_client,id_adresse_facturation,id_adresse_execution), UPDATE (type_document,taux_remise,montant_remise,exonere,motif_exoneration,id_utilisateur,code_taux,code_client,id_adresse_facturation,id_adresse_execution), DELETE ON factures_devis.`DOCUMENT` TO 'role_commercial';
GRANT INSERT, UPDATE, DELETE ON factures_devis.DEVIS TO 'role_commercial';
GRANT INSERT, UPDATE, DELETE ON factures_devis.SECTION TO 'role_commercial';
GRANT INSERT, UPDATE, DELETE ON factures_devis.LIGNE TO 'role_commercial';
GRANT EXECUTE ON PROCEDURE factures_devis.emettre_document TO 'role_commercial', 'role_comptable';
GRANT EXECUTE ON PROCEDURE factures_devis.dupliquer_devis TO 'role_commercial';
GRANT EXECUTE ON PROCEDURE factures_devis.changer_statut_devis TO 'role_commercial';
GRANT EXECUTE ON PROCEDURE factures_devis.convertir_devis TO 'role_commercial', 'role_comptable';
GRANT EXECUTE ON PROCEDURE factures_devis.enregistrer_reglement TO 'role_comptable';
GRANT EXECUTE ON PROCEDURE factures_devis.creer_avoir TO 'role_comptable';

-- ============ Compte du serveur limité à localhost ============
DROP PROCEDURE IF EXISTS _compte;
DELIMITER $$
CREATE PROCEDURE _compte()
BEGIN
  IF EXISTS (SELECT 1 FROM mysql.user WHERE user='app_factures' AND host='%') THEN
    IF EXISTS (SELECT 1 FROM mysql.user WHERE user='app_factures' AND host='localhost') THEN
      DROP USER 'app_factures'@'%';
    ELSE
      RENAME USER 'app_factures'@'%' TO 'app_factures'@'localhost';
    END IF;
  END IF;
END$$
DELIMITER ;
CALL _compte();
DROP PROCEDURE _compte;

-- ============ Unités : liste fermée (RG-5) ============
UPDATE UNITE SET libelle_unite=CONCAT('ancien ',code_unite) WHERE code_unite NOT IN ('U','ml','m2','RQ','FF','kg','h','j');
INSERT IGNORE INTO UNITE VALUES ('U','Unité'),('ml','Mètre linéaire'),('m2','Mètre carré'),('RQ','RQ'),('FF','Forfait'),('kg','Kilogramme'),('h','Heure'),('j','Jour');
UPDATE ARTICLE SET code_unite=CASE code_unite WHEN 'JR' THEN 'j' WHEN 'M' THEN 'ml' ELSE 'FF' END
 WHERE code_unite NOT IN ('U','ml','m2','RQ','FF','kg','h','j');
DELETE FROM UNITE WHERE code_unite NOT IN ('U','ml','m2','RQ','FF','kg','h','j');

-- ============ Montants en francs entiers (EBD-04) ============
ALTER TABLE `DOCUMENT` MODIFY montant_remise DECIMAL(14,0) DEFAULT 0;
ALTER TABLE ARTICLE MODIFY prix_catalogue_ht DECIMAL(14,0) NOT NULL;
ALTER TABLE LIGNE MODIFY pu_applique_ht DECIMAL(14,0) NOT NULL;
ALTER TABLE REGLEMENT MODIFY montant DECIMAL(14,0) NOT NULL;
