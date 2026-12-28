package cm.ensp.factures.pdf;

import cm.ensp.factures.util.MontantEnLettres;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

/** PDF des devis, factures et avoirs (EF-08). L'en-tête vient entièrement de la table ENTREPRISE. */
@Service
public class PdfService {
    private static final Logger LOG = LoggerFactory.getLogger(PdfService.class);
    private static final Font TITRE = new Font(Font.HELVETICA, 15, Font.BOLD);
    private static final Font GRAS = new Font(Font.HELVETICA, 9, Font.BOLD);
    private static final Font NORMAL = new Font(Font.HELVETICA, 9);
    private final JdbcTemplate jdbc;

    public PdfService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public byte[] document(int id) {
        long debut = System.nanoTime();
        Map<String, Object> e = jdbc.queryForMap("SELECT * FROM ENTREPRISE ORDER BY id_entreprise LIMIT 1");
        Map<String, Object> d = jdbc.queryForMap(
                "SELECT d.numero, d.type_document, d.statut, d.date_emission, d.motif_exoneration, d.exonere, c.code_client, c.nom_client, "
                        + "c.niu_client, c.telephone, c.email, f.date_echeance, v.duree_validite_jours, a.motif_avoir, src.numero AS facture_origine, CONCAT_WS(', ', adr.rue, adr.quartier, adr.ville, adr.boite_postale) AS adresse "
                        + "FROM `DOCUMENT` d JOIN CLIENT c ON c.code_client = d.code_client "
                        + "LEFT JOIN FACTURE f ON f.id_document = d.id_document LEFT JOIN DEVIS v ON v.id_document = d.id_document "
                        + "LEFT JOIN AVOIR a ON a.id_document = d.id_document LEFT JOIN `DOCUMENT` src ON src.id_document = a.id_document_facture "
                        + "LEFT JOIN ADRESSE adr ON adr.id_adresse = d.id_adresse_facturation "
                        + "WHERE d.id_document = ?", id);
        Map<String, Object> t = jdbc.queryForMap("SELECT * FROM v_totaux_document WHERE id_document = ?", id);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document pdf = new Document(PageSize.A4, 36, 36, 36, 48);
            PdfWriter writer = PdfWriter.getInstance(pdf, out);
            writer.setPageEvent(new PdfPageEventHelper() {
                @Override
                public void onEndPage(PdfWriter w, Document doc) {
                    ColumnText.showTextAligned(w.getDirectContent(), Element.ALIGN_RIGHT,
                            new Phrase("Page " + w.getPageNumber(), NORMAL), doc.right(), 28, 0);
                    ColumnText.showTextAligned(w.getDirectContent(), Element.ALIGN_LEFT,
                            new Phrase("Document généré dans le cadre d'un projet pédagogique ENSPY – sans valeur commerciale ni fiscale",
                                    new Font(Font.HELVETICA, 7)), doc.left(), 28, 0);
                }
            });
            pdf.open();

            image(pdf, e.get("logo"), 90, 45, Element.ALIGN_LEFT);
            ligne(pdf, e.get("raison_sociale"), TITRE);
            champ(pdf, "", joindre(e.get("forme_juridique"), e.get("slogan")));
            champ(pdf, "", e.get("coordonnees"));
            champ(pdf, "", joindre(prefixe("Tél. : ", e.get("telephone")), prefixe("Email : ", e.get("email")), prefixe("Web : ", e.get("site_web"))));
            champ(pdf, "", joindre(prefixe("NIU : ", e.get("niu")), prefixe("RCCM : ", e.get("rccm"))));

            String type = (String) d.get("type_document");
            String titre = switch (type) { case "DEVIS" -> "DEVIS"; case "FACTURE" -> "FACTURE"; default -> "FACTURE D'AVOIR"; };
            Paragraph p = new Paragraph(titre + " " + (d.get("numero") == null ? "(BROUILLON)" : d.get("numero")), TITRE);
            p.setSpacingBefore(6);
            pdf.add(p);
            champ(pdf, "Date d'émission : ", date(d.get("date_emission")));
            champ(pdf, "Échéance : ", date(d.get("date_echeance")));
            champ(pdf, "Validité (jours) : ", d.get("duree_validite_jours"));
            champ(pdf, "Sur la facture : ", d.get("facture_origine"));
            champ(pdf, "Motif : ", d.get("motif_avoir"));
            ligne(pdf, "Client : " + d.get("nom_client") + " (" + d.get("code_client") + ")", GRAS);
            champ(pdf, "Adresse : ", d.get("adresse"));
            champ(pdf, "", joindre(prefixe("NIU client : ", d.get("niu_client")), prefixe("Tél. : ", d.get("telephone")), prefixe("Email : ", d.get("email"))));

            PdfPTable table = new PdfPTable(new float[]{5, 2, 2, 2});
            table.setWidthPercentage(100);
            table.setSpacingBefore(6);
            table.setHeaderRows(1);
            for (String h : new String[]{"Désignation", "Quantité", "PU HT", "Montant HT"}) cellule(table, h, GRAS, Element.ALIGN_CENTER);
            for (var s : jdbc.queryForList("SELECT num_section, titre_section, sous_total_ht FROM v_totaux_section WHERE id_document = ? ORDER BY num_section", id)) {
                PdfPCell titreSection = new PdfPCell(new Phrase(String.valueOf(s.get("titre_section")), GRAS));
                titreSection.setColspan(4);
                table.addCell(titreSection);
                for (var l : jdbc.queryForList(
                        "SELECT l.libelle_ligne, l.quantite, l.nb_jours, l.nb_personnes, l.pu_applique_ht, m.montant_ht FROM LIGNE l "
                                + "JOIN v_lignes_montant m USING (id_document, num_section, num_ligne) "
                                + "WHERE l.id_document = ? AND l.num_section = ? ORDER BY l.num_ligne", id, s.get("num_section"))) {
                    cellule(table, String.valueOf(l.get("libelle_ligne")), NORMAL, Element.ALIGN_LEFT);
                    String quantite = l.get("nb_jours") == null ? nombre(l.get("quantite"))
                            : nombre(l.get("nb_jours")) + " j × " + l.get("nb_personnes") + " pers.";
                    cellule(table, quantite, NORMAL, Element.ALIGN_RIGHT);
                    cellule(table, nombre(l.get("pu_applique_ht")), NORMAL, Element.ALIGN_RIGHT);
                    cellule(table, nombre(l.get("montant_ht")), NORMAL, Element.ALIGN_RIGHT);
                }
                total(table, "Sous-total", s.get("sous_total_ht"));
            }
            total(table, "Total HT brut", t.get("total_ht_brut"));
            total(table, "Remise", t.get("remise"));
            total(table, "Net HT", t.get("net_ht"));
            total(table, "TVA (" + (Boolean.TRUE.equals(vrai(d.get("exonere"))) ? "exonéré" : nombre(t.get("taux_tva_applique")) + " %") + ")", t.get("montant_tva"));
            total(table, "TOTAL TTC (FCFA)", t.get("total_ttc"));
            pdf.add(table);

            ligne(pdf, "Arrêté à la somme de : " + MontantEnLettres.enFrancsCfa(((BigDecimal) t.get("total_ttc")).longValue()) + ".", GRAS);
            champ(pdf, "Exonération : ", d.get("motif_exoneration"));
            champ(pdf, "Banque et RIB : ", e.get("banque_et_rib"));
            // Devis et factures ont leurs propres conditions ; un avoir n'en a pas.
            if (!"AVOIR".equals(type))
                champ(pdf, "Conditions : ", e.get("FACTURE".equals(type) ? "conditions_facture" : "conditions"));
            // Cachet et signature côte à côte, pour gagner de la hauteur.
            PdfPTable pied = new PdfPTable(2);
            pied.setWidthPercentage(100);
            pied.setSpacingBefore(6);
            pied.setKeepTogether(true);
            PdfPCell gauche = new PdfPCell();
            gauche.setBorder(Rectangle.NO_BORDER);
            Image cachet = charger(e.get("cachet"), 70, 60);
            if (cachet != null) gauche.addElement(cachet);
            PdfPCell droite = new PdfPCell();
            droite.setBorder(Rectangle.NO_BORDER);
            Image signature = charger(e.get("signature"), 90, 38);
            if (signature != null) {
                signature.setAlignment(Element.ALIGN_RIGHT);
                droite.addElement(signature);
            }
            if (e.get("signataire") != null) {
                Paragraph signataire = new Paragraph(String.valueOf(e.get("signataire")), NORMAL);
                signataire.setAlignment(Element.ALIGN_RIGHT);
                droite.addElement(signataire);
            }
            pied.addCell(gauche);
            pied.addCell(droite);
            pdf.add(pied);
            pdf.close();
            byte[] octets = out.toByteArray();
            LOG.info("PDF du document {} : {} ms, {} Ko", id, (System.nanoTime() - debut) / 1_000_000, octets.length / 1024);
            return octets;
        } catch (Exception ex) {
            throw new IllegalStateException("Impossible de générer le PDF", ex);
        }
    }

    private static String date(Object v) {
        if (v == null) return null;
        LocalDate jour = v instanceof java.sql.Date d ? d.toLocalDate() : LocalDate.parse(v.toString());
        return jour.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    private static String prefixe(String libelle, Object valeur) {
        return valeur == null || valeur.toString().isBlank() ? "" : libelle + valeur;
    }

    /** Réunit sur une même ligne les valeurs renseignées. */
    private static String joindre(Object... valeurs) {
        StringBuilder texte = new StringBuilder();
        for (Object v : valeurs) {
            if (v == null || v.toString().isBlank()) continue;
            if (texte.length() > 0) texte.append("  |  ");
            texte.append(v);
        }
        return texte.toString();
    }

    private static Boolean vrai(Object v) {
        return v instanceof Boolean b ? b : v instanceof Number n && n.intValue() != 0;
    }

    private static void image(Document pdf, Object chemin, float largeur, float hauteur, int alignement) throws Exception {
        Image image = charger(chemin, largeur, hauteur);
        if (image == null) return;
        image.setAlignment(alignement);
        pdf.add(image);
    }

    private static Image charger(Object chemin, float largeur, float hauteur) throws Exception {
        if (chemin == null || chemin.toString().isBlank()) return null;
        Path fichier = Path.of(chemin.toString());
        if (!Files.isRegularFile(fichier)) return null;
        Image image = Image.getInstance(Files.readAllBytes(fichier));
        image.scaleToFit(largeur, hauteur);
        return image;
    }

    private static void ligne(Document pdf, Object texte, Font police) throws DocumentException {
        pdf.add(new Paragraph(String.valueOf(texte), police));
    }

    private static void champ(Document pdf, String libelle, Object valeur) throws DocumentException {
        if (valeur != null && !valeur.toString().isBlank()) pdf.add(new Paragraph(libelle + valeur, NORMAL));
    }

    private static void cellule(PdfPTable table, String texte, Font police, int alignement) {
        PdfPCell c = new PdfPCell(new Phrase(texte, police));
        c.setHorizontalAlignment(alignement);
        c.setPadding(2);
        c.setPaddingBottom(4);
        table.addCell(c);
    }

    private static void total(PdfPTable table, String libelle, Object montant) {
        PdfPCell c = new PdfPCell(new Phrase(libelle, GRAS));
        c.setColspan(3);
        c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(c);
        cellule(table, nombre(montant), GRAS, Element.ALIGN_RIGHT);
    }

    private static String nombre(Object v) {
        DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.FRANCE);
        s.setGroupingSeparator(' ');
        return v == null ? "" : new DecimalFormat("#,##0.##", s).format(v);
    }
}
