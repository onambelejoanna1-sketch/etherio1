-- Factures & Devis - base de démonstration MySQL 8
-- Installation : mysql -u root -p < factures_devis_complet.sql
-- Les montants officiels sont calculés par les vues SQL, jamais par l'interface.

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;
DROP DATABASE IF EXISTS factures_devis;
CREATE DATABASE factures_devis CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE factures_devis;

CREATE TABLE ENTREPRISE (
  id_entreprise INT AUTO_INCREMENT PRIMARY KEY,
  raison_sociale VARCHAR(150) NOT NULL,
  sigle VARCHAR(50), niu VARCHAR(50), rccm VARCHAR(50),
  coordonnees TEXT, banque_et_rib VARCHAR(150), conditions TEXT,
  logo VARCHAR(255), cachet VARCHAR(255), signature VARCHAR(255)
) ENGINE=InnoDB;

CREATE TABLE UTILISATEUR (
  id_utilisateur INT AUTO_INCREMENT PRIMARY KEY,
  login VARCHAR(50) NOT NULL UNIQUE,
  nom_utilisateur VARCHAR(100) NOT NULL,
  hash_mot_de_passe VARCHAR(255) NOT NULL,
  role VARCHAR(50) NOT NULL,
  actif TINYINT(1) NOT NULL DEFAULT 1,
  CONSTRAINT ck_utilisateur_role CHECK (role IN ('ADMIN','COMMERCIAL','COMPTABLE')),
  CONSTRAINT ck_utilisateur_actif CHECK (actif IN (0,1))
) ENGINE=InnoDB;

CREATE TABLE TAUX_TVA (
  code_taux VARCHAR(20) PRIMARY KEY,
  libelle_taux VARCHAR(100) NOT NULL,
  taux DECIMAL(5,2) NOT NULL,
  date_effet DATE NOT NULL,
  CONSTRAINT ck_taux_tva CHECK (taux >= 0 AND taux <= 100)
) ENGINE=InnoDB;

CREATE TABLE CLIENT (
  code_client VARCHAR(30) PRIMARY KEY,
  type_client VARCHAR(30) NOT NULL,
  nom_client VARCHAR(150) NOT NULL,
  niu_client VARCHAR(50) UNIQUE,
  telephone VARCHAR(30), email VARCHAR(150),
  archive TINYINT(1) NOT NULL DEFAULT 0,
  CONSTRAINT ck_client_type CHECK (type_client IN ('PERSONNE_MORALE','PERSONNE_PHYSIQUE')),
  CONSTRAINT ck_client_archive CHECK (archive IN (0,1)),
  CONSTRAINT ck_client_niu CHECK (type_client = 'PERSONNE_PHYSIQUE' OR niu_client IS NOT NULL)
) ENGINE=InnoDB;

CREATE TABLE FAMILLE (
  code_famille VARCHAR(30) PRIMARY KEY,
  libelle_famille VARCHAR(100) NOT NULL UNIQUE
) ENGINE=InnoDB;

CREATE TABLE UNITE (
  code_unite VARCHAR(20) PRIMARY KEY,
  libelle_unite VARCHAR(50) NOT NULL UNIQUE
) ENGINE=InnoDB;

CREATE TABLE ADRESSE (
  id_adresse INT AUTO_INCREMENT PRIMARY KEY,
  nature_adresse VARCHAR(50) NOT NULL,
  rue VARCHAR(150), quartier VARCHAR(100), ville VARCHAR(100) NOT NULL,
  boite_postale VARCHAR(50), code_client VARCHAR(30) NOT NULL,
  CONSTRAINT fk_adresse_client FOREIGN KEY (code_client) REFERENCES CLIENT(code_client),
  CONSTRAINT ck_adresse_nature CHECK (nature_adresse IN ('SIEGE','FACTURATION','CHANTIER','AUTRE'))
) ENGINE=InnoDB;

CREATE TABLE ARTICLE (
  ref_article VARCHAR(50) PRIMARY KEY,
  designation VARCHAR(200) NOT NULL UNIQUE,
  nature_article VARCHAR(50) NOT NULL,
  prix_catalogue_ht DECIMAL(15,2) NOT NULL,
  code_unite VARCHAR(20) NOT NULL,
  code_famille VARCHAR(30) NOT NULL,
  CONSTRAINT fk_article_unite FOREIGN KEY (code_unite) REFERENCES UNITE(code_unite),
  CONSTRAINT fk_article_famille FOREIGN KEY (code_famille) REFERENCES FAMILLE(code_famille),
  CONSTRAINT ck_article_prix CHECK (prix_catalogue_ht > 0),
  CONSTRAINT ck_article_nature CHECK (nature_article IN ('FOURNITURE','MAIN_OEUVRE','SERVICE'))
) ENGINE=InnoDB;

CREATE TABLE `DOCUMENT` (
  id_document INT AUTO_INCREMENT PRIMARY KEY,
  numero VARCHAR(50) UNIQUE,
  type_document VARCHAR(20) NOT NULL,
  date_creation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  date_emission DATE,
  statut VARCHAR(30) NOT NULL DEFAULT 'BROUILLON',
  taux_remise DECIMAL(5,2) DEFAULT 0,
  montant_remise DECIMAL(15,2) DEFAULT 0,
  exonere TINYINT(1) NOT NULL DEFAULT 0,
  motif_exoneration VARCHAR(255),
  id_utilisateur INT NOT NULL,
  code_taux VARCHAR(20) NOT NULL,
  code_client VARCHAR(30) NOT NULL,
  id_adresse_facturation INT,
  id_adresse_execution INT,
  CONSTRAINT fk_document_user FOREIGN KEY (id_utilisateur) REFERENCES UTILISATEUR(id_utilisateur),
  CONSTRAINT fk_document_tva FOREIGN KEY (code_taux) REFERENCES TAUX_TVA(code_taux),
  CONSTRAINT fk_document_client FOREIGN KEY (code_client) REFERENCES CLIENT(code_client),
  CONSTRAINT fk_document_adr_fact FOREIGN KEY (id_adresse_facturation) REFERENCES ADRESSE(id_adresse),
  CONSTRAINT fk_document_adr_exec FOREIGN KEY (id_adresse_execution) REFERENCES ADRESSE(id_adresse),
  CONSTRAINT ck_document_type CHECK (type_document IN ('DEVIS','FACTURE','AVOIR')),
  CONSTRAINT ck_document_status CHECK (statut IN ('BROUILLON','ENVOYE','ACCEPTE','REFUSE','EXPIRE','EMISE','PART_PAYEE','PAYEE','ANNULEE_AVOIR','EMIS')),
  CONSTRAINT ck_document_remise CHECK (taux_remise >= 0 AND taux_remise <= 100 AND montant_remise >= 0),
  CONSTRAINT ck_document_emission CHECK ((statut = 'BROUILLON' AND numero IS NULL AND date_emission IS NULL) OR (statut <> 'BROUILLON' AND numero IS NOT NULL AND date_emission IS NOT NULL))
) ENGINE=InnoDB;

CREATE TABLE DEVIS (
  id_document INT PRIMARY KEY,
  duree_validite_jours INT NOT NULL,
  FOREIGN KEY (id_document) REFERENCES `DOCUMENT`(id_document) ON DELETE CASCADE,
  CONSTRAINT ck_devis_validite CHECK (duree_validite_jours > 0)
) ENGINE=InnoDB;

CREATE TABLE FACTURE (
  id_document INT PRIMARY KEY,
  date_echeance DATE NOT NULL,
  id_document_devis INT,
  FOREIGN KEY (id_document) REFERENCES `DOCUMENT`(id_document) ON DELETE CASCADE,
  FOREIGN KEY (id_document_devis) REFERENCES DEVIS(id_document)
) ENGINE=InnoDB;

CREATE TABLE AVOIR (
  id_document INT PRIMARY KEY,
  motif_avoir VARCHAR(255) NOT NULL,
  id_document_facture INT NOT NULL,
  FOREIGN KEY (id_document) REFERENCES `DOCUMENT`(id_document) ON DELETE CASCADE,
  FOREIGN KEY (id_document_facture) REFERENCES FACTURE(id_document)
) ENGINE=InnoDB;

CREATE TABLE SECTION (
  id_document INT NOT NULL,
  num_section INT NOT NULL,
  titre_section VARCHAR(150) NOT NULL,
  PRIMARY KEY (id_document, num_section),
  FOREIGN KEY (id_document) REFERENCES `DOCUMENT`(id_document) ON DELETE CASCADE,
  CONSTRAINT ck_section_num CHECK (num_section > 0)
) ENGINE=InnoDB;

CREATE TABLE LIGNE (
  id_document INT NOT NULL,
  num_section INT NOT NULL,
  num_ligne INT NOT NULL,
  libelle_ligne VARCHAR(255) NOT NULL,
  quantite DECIMAL(10,2) NOT NULL DEFAULT 1,
  nb_jours DECIMAL(10,2) DEFAULT 1,
  nb_personnes INT DEFAULT 1,
  pu_applique_ht DECIMAL(15,2) NOT NULL,
  ref_article VARCHAR(50) NOT NULL,
  PRIMARY KEY (id_document, num_section, num_ligne),
  FOREIGN KEY (id_document, num_section) REFERENCES SECTION(id_document, num_section) ON DELETE CASCADE,
  FOREIGN KEY (ref_article) REFERENCES ARTICLE(ref_article),
  CONSTRAINT ck_ligne_quantite CHECK (quantite > 0),
  CONSTRAINT ck_ligne_prix CHECK (pu_applique_ht > 0),
  CONSTRAINT ck_ligne_jours CHECK (nb_jours IS NULL OR nb_jours > 0),
  CONSTRAINT ck_ligne_personnes CHECK (nb_personnes IS NULL OR nb_personnes > 0)
) ENGINE=InnoDB;

CREATE TABLE REGLEMENT (
  num_reglement VARCHAR(50) PRIMARY KEY,
  date_reglement DATE NOT NULL,
  montant DECIMAL(15,2) NOT NULL,
  mode_paiement VARCHAR(50) NOT NULL,
  reference_paiement VARCHAR(100),
  id_document_facture INT NOT NULL,
  FOREIGN KEY (id_document_facture) REFERENCES FACTURE(id_document),
  CONSTRAINT ck_reglement_montant CHECK (montant > 0),
  CONSTRAINT ck_reglement_mode CHECK (mode_paiement IN ('ESPECES','VIREMENT','CHEQUE','MOBILE_MONEY','CARTE'))
) ENGINE=InnoDB;

CREATE TABLE JOURNAL (
  id_journal INT AUTO_INCREMENT PRIMARY KEY,
  horodatage DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  action VARCHAR(50) NOT NULL,
  table_cible VARCHAR(50) NOT NULL,
  id_cible VARCHAR(50) NOT NULL,
  detail TEXT,
  id_utilisateur INT NOT NULL,
  FOREIGN KEY (id_utilisateur) REFERENCES UTILISATEUR(id_utilisateur)
) ENGINE=InnoDB;

CREATE TABLE COMPTEUR (
  type_document VARCHAR(20) NOT NULL,
  annee INT NOT NULL,
  derniere_valeur INT NOT NULL DEFAULT 0,
  PRIMARY KEY(type_document, annee)
) ENGINE=InnoDB;

SET FOREIGN_KEY_CHECKS = 1;

-- Vues : la base calcule, l'application affiche.
CREATE OR REPLACE VIEW v_lignes_montant AS
SELECT l.id_document, l.num_section, l.num_ligne, l.libelle_ligne, l.ref_article,
       a.nature_article,
       CASE WHEN a.nature_article = 'MAIN_OEUVRE'
            THEN ROUND(COALESCE(l.nb_jours,1) * COALESCE(l.nb_personnes,1) * l.pu_applique_ht, 0)
            ELSE ROUND(l.quantite * l.pu_applique_ht, 0)
       END AS montant_ht
FROM LIGNE l JOIN ARTICLE a ON a.ref_article = l.ref_article;

CREATE OR REPLACE VIEW v_totaux_section AS
SELECT s.id_document, s.num_section, s.titre_section,
       COALESCE(SUM(m.montant_ht),0) AS sous_total_ht
FROM SECTION s LEFT JOIN v_lignes_montant m
  ON m.id_document=s.id_document AND m.num_section=s.num_section
GROUP BY s.id_document, s.num_section, s.titre_section;

CREATE OR REPLACE VIEW v_totaux_document AS
SELECT d.id_document, d.numero, d.type_document, d.statut,
       b.total_ht_brut,
       CASE WHEN d.taux_remise > 0 THEN ROUND(b.total_ht_brut*d.taux_remise/100,0)
            ELSE LEAST(d.montant_remise,b.total_ht_brut) END AS remise,
       b.total_ht_brut - CASE WHEN d.taux_remise > 0 THEN ROUND(b.total_ht_brut*d.taux_remise/100,0)
            ELSE LEAST(d.montant_remise,b.total_ht_brut) END AS net_ht,
       t.taux AS taux_tva_applique,
       IF(d.exonere=1,0,ROUND((b.total_ht_brut - CASE WHEN d.taux_remise > 0 THEN ROUND(b.total_ht_brut*d.taux_remise/100,0) ELSE LEAST(d.montant_remise,b.total_ht_brut) END)*t.taux/100,0)) AS montant_tva,
       (b.total_ht_brut - CASE WHEN d.taux_remise > 0 THEN ROUND(b.total_ht_brut*d.taux_remise/100,0) ELSE LEAST(d.montant_remise,b.total_ht_brut) END)
       + IF(d.exonere=1,0,ROUND((b.total_ht_brut - CASE WHEN d.taux_remise > 0 THEN ROUND(b.total_ht_brut*d.taux_remise/100,0) ELSE LEAST(d.montant_remise,b.total_ht_brut) END)*t.taux/100,0)) AS total_ttc
FROM `DOCUMENT` d JOIN TAUX_TVA t ON t.code_taux=d.code_taux
JOIN (SELECT d2.id_document, COALESCE(SUM(m.montant_ht),0) total_ht_brut
      FROM `DOCUMENT` d2 LEFT JOIN v_lignes_montant m ON m.id_document=d2.id_document
      GROUP BY d2.id_document) b ON b.id_document=d.id_document;

CREATE OR REPLACE VIEW v_reste_a_payer AS
SELECT f.id_document AS id_document_facture, d.numero, d.statut, d.code_client,
       t.total_ttc, COALESCE(SUM(r.montant),0) AS total_regle,
       GREATEST(t.total_ttc-COALESCE(SUM(r.montant),0),0) AS reste_a_payer,
       f.date_echeance
FROM FACTURE f JOIN `DOCUMENT` d ON d.id_document=f.id_document
JOIN v_totaux_document t ON t.id_document=f.id_document
LEFT JOIN REGLEMENT r ON r.id_document_facture=f.id_document
GROUP BY f.id_document,d.numero,d.statut,d.code_client,t.total_ttc,f.date_echeance;

DELIMITER $$

CREATE PROCEDURE emettre_document(IN p_id_document INT, IN p_id_utilisateur INT, OUT p_numero VARCHAR(50))
BEGIN
  DECLARE v_type VARCHAR(20); DECLARE v_statut VARCHAR(30); DECLARE v_annee INT; DECLARE v_n INT; DECLARE v_prefixe VARCHAR(3); DECLARE v_nb INT;
  START TRANSACTION;
  SELECT type_document, statut INTO v_type, v_statut FROM `DOCUMENT` WHERE id_document=p_id_document FOR UPDATE;
  IF v_type IS NULL THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Document introuvable.'; END IF;
  IF v_statut <> 'BROUILLON' THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Ce document est déjà émis.'; END IF;
  SELECT COUNT(*) INTO v_nb FROM LIGNE WHERE id_document=p_id_document;
  IF v_nb=0 THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Un document sans ligne ne peut pas être émis.'; END IF;
  SET v_annee=YEAR(CURDATE());
  SET v_prefixe=CASE v_type WHEN 'DEVIS' THEN 'DEV' WHEN 'FACTURE' THEN 'FAC' ELSE 'AV' END;
  INSERT IGNORE INTO COMPTEUR(type_document,annee,derniere_valeur) VALUES(v_type,v_annee,0);
  SELECT derniere_valeur INTO v_n FROM COMPTEUR WHERE type_document=v_type AND annee=v_annee FOR UPDATE;
  SET v_n=v_n+1;
  UPDATE COMPTEUR SET derniere_valeur=v_n WHERE type_document=v_type AND annee=v_annee;
  SET p_numero=CONCAT(v_prefixe,'-',v_annee,'-',LPAD(v_n,4,'0'));
  UPDATE `DOCUMENT` SET numero=p_numero,date_emission=CURDATE(),statut=CASE v_type WHEN 'DEVIS' THEN 'ENVOYE' WHEN 'FACTURE' THEN 'EMISE' ELSE 'EMIS' END WHERE id_document=p_id_document;
  INSERT INTO JOURNAL(action,table_cible,id_cible,detail,id_utilisateur) VALUES('EMISSION','DOCUMENT',p_numero,CONCAT('Emission de ',p_numero),p_id_utilisateur);
  COMMIT;
END$$

DELIMITER ;

-- Données de démonstration. Les hashes sont des exemples BCrypt.
INSERT INTO UTILISATEUR(id_utilisateur,login,nom_utilisateur,hash_mot_de_passe,role) VALUES
(1,'admin','Administrateur','$2b$10$Zw5FPYI5T4WTir0GUSAgXOsahl3BBwXNWfP5wMabJVWQ4agZLCfF2','ADMIN'),
(2,'commercial','M. Commercial','$2b$10$/HmDP0XPWoPzkgR2l/EAJ.bI7i6WPlRqqI5iCR89CIjkg.1/h0.zG','COMMERCIAL'),
(3,'comptable','Mme Comptable','$2b$10$UmyRxTtCaBWf7sAvfTW0m.5KnUT5FAMbma3AIpM8u9v8uk4LtqAGS','COMPTABLE');
INSERT INTO ENTREPRISE(raison_sociale,sigle,niu,rccm,coordonnees) VALUES('Etherio SARL','ETHERIO','NIU fictif','RCCM fictif','Yaoundé - Cameroun');
INSERT INTO TAUX_TVA VALUES ('TVA_19_25','TVA normale 19,25%',19.25,'2020-01-01'),('TVA_0','Exonération',0,'2020-01-01');
INSERT INTO UNITE VALUES ('U','Unité'),('JR','Jour'),('FF','Forfait');
INSERT INTO FAMILLE VALUES ('FAM-ELE','Électricité'),('FAM-MOE','Main-d’œuvre'),('FAM-SRV','Services');
INSERT INTO CLIENT VALUES ('CLI-0007','PERSONNE_MORALE','Société fictive SARL','M012600000007A','656 00 06 42','client@example.com',0),('CLI-0026','PERSONNE_PHYSIQUE','Client de démonstration',NULL,'699 00 00 00','demo@example.com',0);
INSERT INTO ADRESSE(nature_adresse,rue,quartier,ville,code_client) VALUES ('SIEGE','Rue 107','Bastos','Yaoundé','CLI-0007'),('CHANTIER','Chantier 1','Mendong','Yaoundé','CLI-0007');
INSERT INTO ARTICLE VALUES ('ART-001','Disjoncteur DPN 16A','FOURNITURE',4500,'U','FAM-ELE'),('ART-002','Câble TH 2,5 mm²','FOURNITURE',25000,'U','FAM-ELE'),('ART-003','Interrupteur va-et-vient','FOURNITURE',1500,'U','FAM-ELE'),('ART-004','Prise de courant 2P+T','FOURNITURE',1500,'U','FAM-ELE'),('ART-005','Piquet de terre 2 m','FOURNITURE',20000,'U','FAM-ELE'),('ART-006','Saignées et passage des gaines','MAIN_OEUVRE',10000,'JR','FAM-MOE'),('ART-007','Pose, câblage, mise en service','MAIN_OEUVRE',12500,'JR','FAM-MOE'),('ART-080','Transport et logistique','SERVICE',25000,'FF','FAM-SRV');

INSERT INTO `DOCUMENT`(id_document,type_document,statut,taux_remise,montant_remise,id_utilisateur,code_taux,code_client,id_adresse_facturation,id_adresse_execution)
VALUES (1,'DEVIS','BROUILLON',2,0,2,'TVA_19_25','CLI-0007',1,2);
INSERT INTO DEVIS VALUES (1,30);
INSERT INTO SECTION VALUES (1,1,'Section I - Fournitures'),(1,2,'Section II - Main-d''oeuvre');
INSERT INTO LIGNE VALUES
(1,1,1,'Disjoncteur DPN 16A',13,NULL,NULL,4500,'ART-001'),
(1,1,2,'Câble TH 2,5 mm²',9,NULL,NULL,25000,'ART-002'),
(1,1,3,'Interrupteur va-et-vient',23,NULL,NULL,1500,'ART-001'),
(1,1,4,'Prise de courant 2P+T',28,NULL,NULL,1500,'ART-001'),
(1,1,5,'Piquet de terre 2 m',4,NULL,NULL,20000,'ART-002'),
(1,2,1,'Saignées et passage des gaines',1,5,3,10000,'ART-006'),
(1,2,2,'Pose, câblage, mise en service',1,7,2,12500,'ART-007');

CREATE INDEX idx_document_type_statut_date ON `DOCUMENT`(type_document,statut,date_emission);
CREATE INDEX idx_client_nom ON CLIENT(nom_client);
CREATE INDEX idx_reglement_date ON REGLEMENT(date_reglement);

-- Compte de développement : à remplacer par un mot de passe hors Git en production.
CREATE USER IF NOT EXISTS 'app_factures'@'localhost' IDENTIFIED BY 'ChangeMe_2026!';
GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE ON factures_devis.* TO 'app_factures'@'localhost';
FLUSH PRIVILEGES;
