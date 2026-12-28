-- Conditions propres aux factures. À exécuter APRÈS identite_etherio.sql. Relançable.
SET NAMES utf8mb4;
USE factures_devis;
DROP PROCEDURE IF EXISTS _cf;
DELIMITER $$
CREATE PROCEDURE _cf()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='ENTREPRISE' AND column_name='conditions_facture') THEN
    ALTER TABLE ENTREPRISE ADD COLUMN conditions_facture TEXT;
  END IF;
END$$
DELIMITER ;
CALL _cf();
DROP PROCEDURE _cf;
UPDATE ENTREPRISE SET conditions_facture = CONCAT_WS(CHAR(10),
  '',
  '(1) Facture payable au plus tard à la date d''échéance indiquée.',
  '(2) Tout acompte versé est déduit du solde à payer.',
  '(3) Paiement par virement, chèque, espèces ou Mobile Money.',
  '(4) Tout retard de paiement entraîne une pénalité de 1,5 % par mois de retard.')
WHERE conditions_facture IS NULL;
