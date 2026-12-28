-- EBD-13 : requêtes métier commentées.
USE factures_devis;

-- 1. Chiffre d'affaires TTC facturé par mois (hors factures annulées par avoir).
SELECT DATE_FORMAT(d.date_emission,'%Y-%m') AS mois, SUM(t.total_ttc) AS ca_ttc
FROM `DOCUMENT` d JOIN v_totaux_document t ON t.id_document=d.id_document
WHERE d.type_document='FACTURE' AND d.statut IN ('EMISE','PART_PAYEE','PAYEE')
GROUP BY mois ORDER BY mois;

-- 2. Factures impayées et en retard, les plus anciennes d'abord.
SELECT numero, code_client, reste_a_payer, date_echeance, DATEDIFF(CURDATE(),date_echeance) AS jours_retard
FROM v_reste_a_payer WHERE statut IN ('EMISE','PART_PAYEE') AND date_echeance < CURDATE() ORDER BY date_echeance;

-- 3. Encours (reste à encaisser) par client.
SELECT c.code_client, c.nom_client, SUM(r.reste_a_payer) AS encours
FROM v_reste_a_payer r JOIN CLIENT c ON c.code_client=r.code_client
WHERE r.statut IN ('EMISE','PART_PAYEE') GROUP BY c.code_client, c.nom_client ORDER BY encours DESC;

-- 4. Cinq meilleurs clients par montant facturé.
SELECT c.nom_client, SUM(t.total_ttc) AS total
FROM `DOCUMENT` d JOIN v_totaux_document t ON t.id_document=d.id_document JOIN CLIENT c ON c.code_client=d.code_client
WHERE d.type_document='FACTURE' AND d.statut IN ('EMISE','PART_PAYEE','PAYEE')
GROUP BY c.code_client, c.nom_client ORDER BY total DESC LIMIT 5;

-- 5. Taux de transformation : part des devis émis qui ont donné une facture.
SELECT COUNT(f.id_document) AS convertis, COUNT(*) AS emis, ROUND(100*COUNT(f.id_document)/NULLIF(COUNT(*),0),1) AS taux_pct
FROM `DOCUMENT` d LEFT JOIN FACTURE f ON f.id_document_devis=d.id_document
WHERE d.type_document='DEVIS' AND d.statut<>'BROUILLON';

-- 6. Articles les plus vendus (montant HT sur factures non annulées).
SELECT l.ref_article, a.designation, SUM(l.montant_ht) AS montant_ht
FROM v_lignes_montant l JOIN ARTICLE a ON a.ref_article=l.ref_article JOIN `DOCUMENT` d ON d.id_document=l.id_document
WHERE d.type_document='FACTURE' AND d.statut IN ('EMISE','PART_PAYEE','PAYEE')
GROUP BY l.ref_article, a.designation ORDER BY montant_ht DESC;

-- 7. Encaissements par mode de paiement.
SELECT mode_paiement, COUNT(*) AS nombre, SUM(montant) AS total FROM REGLEMENT GROUP BY mode_paiement ORDER BY total DESC;

-- 8. Devis envoyés qui expirent dans les 7 jours.
SELECT d.numero, d.code_client, DATE_ADD(d.date_emission, INTERVAL v.duree_validite_jours DAY) AS expire_le
FROM `DOCUMENT` d JOIN DEVIS v ON v.id_document=d.id_document
WHERE d.statut='ENVOYE' AND DATE_ADD(d.date_emission, INTERVAL v.duree_validite_jours DAY) BETWEEN CURDATE() AND CURDATE()+INTERVAL 7 DAY;

-- 9. Contrôle devis / facture convertie : doit renvoyer 0 différence.
SELECT COUNT(*) AS differences
FROM FACTURE f
JOIN v_totaux_document a ON a.id_document=f.id_document_devis
JOIN v_totaux_document b ON b.id_document=f.id_document
WHERE f.pourcentage=100 AND (a.total_ht_brut<>b.total_ht_brut OR a.remise<>b.remise OR a.montant_tva<>b.montant_tva OR a.total_ttc<>b.total_ttc
   OR (SELECT COUNT(*) FROM LIGNE WHERE id_document=f.id_document_devis) <> (SELECT COUNT(*) FROM LIGNE WHERE id_document=f.id_document));

-- 10. Contrôle de la numérotation : manquants par type et année (doit être 0).
SELECT type_document, YEAR(date_emission) AS annee,
       MAX(CAST(SUBSTRING_INDEX(numero,'-',-1) AS UNSIGNED)) - COUNT(*) AS numeros_manquants
FROM `DOCUMENT` WHERE numero REGEXP '^(DEV|FAC|AV)-[0-9]{4}-[0-9]+$' GROUP BY type_document, annee;
