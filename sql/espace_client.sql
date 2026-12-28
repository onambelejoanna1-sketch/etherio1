USE factures_devis;
CREATE TABLE IF NOT EXISTS COMPTE_CLIENT (
  code_client VARCHAR(30) PRIMARY KEY,
  hash_mot_de_passe VARCHAR(100) NOT NULL,
  FOREIGN KEY (code_client) REFERENCES CLIENT(code_client)
) ENGINE=InnoDB;
