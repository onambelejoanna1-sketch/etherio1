package cm.ensp.factures.service;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.*;

/** Enregistrement des brouillons de devis et de facture (EF-04, EF-05). */
@Service
public class EditeurService {
    public record Ligne(String refArticle, String libelle, BigDecimal quantite, BigDecimal nbJours,
                        Integer nbPersonnes, BigDecimal pu) {}
    public record Section(String titre, List<Ligne> lignes) {}
    public record Brouillon(Integer id, String type, String codeClient, String codeTaux, BigDecimal tauxRemise,
                            BigDecimal montantRemise, boolean exonere, String motifExoneration,
                            Integer dureeValidite, LocalDate echeance, List<Section> sections) {}
    public record Apercu(Map<String, Object> totaux, List<BigDecimal> sousTotaux, List<List<BigDecimal>> montants) {}

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;

    public EditeurService(JdbcTemplate jdbc, TransactionTemplate transaction) {
        this.jdbc = jdbc;
        this.transaction = transaction;
    }

    public int enregistrer(Brouillon b, int user) {
        return transaction.execute(t -> ecrire(b, user, b.id()));
    }

    /**
     * Totaux en direct : on écrit un brouillon temporaire, on lit les vues SQL puis on annule.
     * Les montants affichés sont donc exactement ceux de la base.
     */
    public Apercu apercu(Brouillon b, int user) {
        return transaction.execute(t -> {
            int id = ecrire(b, user, null);
            Map<String, Object> totaux = jdbc.queryForMap("SELECT * FROM v_totaux_document WHERE id_document = ?", id);
            List<BigDecimal> sous = jdbc.queryForList(
                    "SELECT sous_total_ht FROM v_totaux_section WHERE id_document = ? ORDER BY num_section", BigDecimal.class, id);
            List<List<BigDecimal>> montants = new ArrayList<>();
            for (int s = 1; s <= b.sections().size(); s++)
                montants.add(jdbc.queryForList(
                        "SELECT montant_ht FROM v_lignes_montant WHERE id_document = ? AND num_section = ? ORDER BY num_ligne",
                        BigDecimal.class, id, s));
            t.setRollbackOnly();
            return new Apercu(totaux, sous, montants);
        });
    }

    private int ecrire(Brouillon b, int user, Integer id) {
        if (!"DEVIS".equals(b.type()) && !"FACTURE".equals(b.type())) throw refus("Type de document invalide.");
        if (b.sections() == null) throw refus("Le document ne contient aucune section.");
        boolean devis = "DEVIS".equals(b.type());
        BigDecimal taux = zero(b.tauxRemise());
        BigDecimal montant = zero(b.montantRemise());
        if (b.exonere() && (b.motifExoneration() == null || b.motifExoneration().isBlank()))
            throw refus("Indiquez le motif d'exonération.");

        if (id == null) {
            var cle = new GeneratedKeyHolder();
            jdbc.update(c -> {
                PreparedStatement p = c.prepareStatement("INSERT INTO `DOCUMENT`(type_document, id_utilisateur, code_taux, code_client, "
                        + "taux_remise, montant_remise, exonere, motif_exoneration) VALUES (?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS);
                p.setString(1, b.type());
                p.setInt(2, user);
                p.setString(3, b.codeTaux());
                p.setString(4, b.codeClient());
                p.setBigDecimal(5, taux);
                p.setBigDecimal(6, montant);
                p.setBoolean(7, b.exonere());
                p.setString(8, b.motifExoneration());
                return p;
            }, cle);
            id = cle.getKey().intValue();
        } else {
            List<String> etat = jdbc.queryForList(
                    "SELECT CONCAT(type_document, '/', statut) FROM `DOCUMENT` WHERE id_document = ? FOR UPDATE", String.class, id);
            if (etat.isEmpty() || !etat.get(0).equals(b.type() + "/BROUILLON")) throw refus("Ce document n'est plus modifiable.");
            jdbc.update("UPDATE `DOCUMENT` SET id_adresse_facturation=IF(code_client=?, id_adresse_facturation, NULL), "
                    + "id_adresse_execution=IF(code_client=?, id_adresse_execution, NULL), code_taux=?, code_client=?, taux_remise=?, montant_remise=?, exonere=?, motif_exoneration=? WHERE id_document=?",
                    b.codeClient(), b.codeClient(), b.codeTaux(), b.codeClient(), taux, montant, b.exonere(), b.motifExoneration(), id);
            jdbc.update("DELETE FROM LIGNE WHERE id_document = ?", id);
            jdbc.update("DELETE FROM SECTION WHERE id_document = ?", id);
        }

        if (devis) {
            int duree = b.dureeValidite() == null ? 30 : b.dureeValidite();
            jdbc.update("INSERT INTO DEVIS(id_document, duree_validite_jours) VALUES (?, ?) ON DUPLICATE KEY UPDATE duree_validite_jours = ?",
                    id, duree, duree);
        } else {
            LocalDate fin = b.echeance() == null ? LocalDate.now().plusDays(30) : b.echeance();
            jdbc.update("INSERT INTO FACTURE(id_document, date_echeance) VALUES (?, ?) ON DUPLICATE KEY UPDATE date_echeance = ?",
                    id, fin, fin);
        }

        // Adresse du client sur le document : facturation en priorité, sinon siège, sinon la première.
        jdbc.update("UPDATE `DOCUMENT` SET id_adresse_facturation = COALESCE(id_adresse_facturation, "
                + "(SELECT id_adresse FROM ADRESSE WHERE code_client = ? "
                + "ORDER BY FIELD(nature_adresse,'FACTURATION','SIEGE') = 0, FIELD(nature_adresse,'FACTURATION','SIEGE'), id_adresse LIMIT 1)) "
                + "WHERE id_document = ?", b.codeClient(), id);

        int s = 0;
        for (Section section : b.sections()) {
            s++;
            String titre = section.titre() == null || section.titre().isBlank() ? "Section " + s : section.titre().trim();
            jdbc.update("INSERT INTO SECTION(id_document, num_section, titre_section) VALUES (?, ?, ?)", id, s, titre);
            int n = 0;
            for (Ligne l : section.lignes()) {
                if (l.refArticle() == null || l.refArticle().isBlank()) continue;
                Map<String, Object> article = jdbc.queryForMap(
                        "SELECT designation, nature_article, prix_catalogue_ht FROM ARTICLE WHERE ref_article = ?", l.refArticle());
                boolean mainOeuvre = "MAIN_OEUVRE".equals(article.get("nature_article"));
                jdbc.update("INSERT INTO LIGNE(id_document, num_section, num_ligne, libelle_ligne, quantite, nb_jours, nb_personnes, pu_applique_ht, ref_article) "
                                + "VALUES (?,?,?,?,?,?,?,?,?)", id, s, ++n,
                        l.libelle() == null || l.libelle().isBlank() ? article.get("designation") : l.libelle().trim(),
                        mainOeuvre || l.quantite() == null ? BigDecimal.ONE : l.quantite(),
                        mainOeuvre ? (l.nbJours() == null ? BigDecimal.ONE : l.nbJours()) : null,
                        mainOeuvre ? (l.nbPersonnes() == null ? 1 : l.nbPersonnes()) : null,
                        l.pu() == null ? article.get("prix_catalogue_ht") : l.pu(), l.refArticle());
            }
        }
        return id;
    }

    private static BigDecimal zero(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }

    private static ResponseStatusException refus(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
