-- Identité d'Etherio SARL (rapport R1, 12 éléments). À exécuter APRÈS evolution_r4_r5.sql.
-- Peut être relancé sans erreur. Remplace les valeurs actuelles de l'entreprise.
SET NAMES utf8mb4;
USE factures_devis;

DROP PROCEDURE IF EXISTS _identite;
DELIMITER $$
CREATE PROCEDURE _identite()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='ENTREPRISE' AND column_name='forme_juridique') THEN
    ALTER TABLE ENTREPRISE ADD COLUMN forme_juridique VARCHAR(150);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='ENTREPRISE' AND column_name='slogan') THEN
    ALTER TABLE ENTREPRISE ADD COLUMN slogan VARCHAR(200);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='ENTREPRISE' AND column_name='site_web') THEN
    ALTER TABLE ENTREPRISE ADD COLUMN site_web VARCHAR(150);
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='ENTREPRISE' AND column_name='signataire') THEN
    ALTER TABLE ENTREPRISE ADD COLUMN signataire VARCHAR(100);
  END IF;
END$$
DELIMITER ;
CALL _identite();
DROP PROCEDURE _identite;

UPDATE ENTREPRISE SET
  raison_sociale = 'ETHERIO SARL',
  sigle = 'ETHERIO',
  forme_juridique = 'Société à responsabilité limitée (SARL) au capital de 1 000 000 FCFA',
  slogan = 'Unir les mondes et réinventer les liens – intégration de réseaux et services télécoms',
  coordonnees = 'Quartier Ngoa-Ekélé, Yaoundé – B.P. 0000 Yaoundé, Cameroun',
  telephone = '+237 690 00 00 00 / +237 670 00 00 00',
  email = 'contact@etherio.example',
  site_web = 'www.etherio.example',
  niu = 'S012345678901M (fictif)',
  rccm = 'RC/YDE/2026/M/000 (fictif)',
  banque_et_rib = 'Banque Exemple du Cameroun (fictive) – RIB : 10000 00000 00000000000 00 (fictif) ; Mobile Money : +237 690 00 00 00 (fictif)',
  conditions = CONCAT_WS(CHAR(10),
    '',
    '(1) Devis valable 30 jours à compter de sa date d''émission.',
    '(2) Délai d''exécution : à convenir, à compter de l''acceptation du devis signé et du versement de l''acompte.',
    '(3) Acompte de 50 % à la commande, solde à la livraison, à 30 jours maximum.',
    '(4) Paiement par virement, chèque, espèces ou Mobile Money.',
    '(5) Tout retard de paiement entraîne une pénalité de 1,5 % par mois de retard.'),
  logo = 'uploads/logo.png',
  cachet = 'uploads/cachet.png',
  signature = 'uploads/signature.png',
  signataire = 'M. Alain Mevoungou, Gérant'
ORDER BY id_entreprise LIMIT 1;
