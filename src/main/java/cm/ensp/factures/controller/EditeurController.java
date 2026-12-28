package cm.ensp.factures.controller;

import cm.ensp.factures.config.Droits;
import cm.ensp.factures.service.EditeurService;
import cm.ensp.factures.service.EditeurService.Brouillon;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Controller
@RequestMapping("/editeur")
public class EditeurController {
    private final JdbcTemplate jdbc;
    private final EditeurService editeur;

    public EditeurController(JdbcTemplate jdbc, EditeurService editeur) {
        this.jdbc = jdbc;
        this.editeur = editeur;
    }

    @GetMapping
    public String page(@RequestParam(defaultValue = "DEVIS") String type, @RequestParam(required = false) Integer id,
                       HttpSession session, Model model) {
        droit(session, type);
        model.addAttribute("type", "FACTURE".equals(type) ? "FACTURE" : "DEVIS");
        model.addAttribute("id", id);
        model.addAttribute("clients", jdbc.queryForList("SELECT code_client, nom_client FROM CLIENT WHERE archive = 0 ORDER BY nom_client"));
        model.addAttribute("articles", jdbc.queryForList(
                "SELECT ref_article, designation, nature_article, prix_catalogue_ht FROM ARTICLE WHERE archive = 0 ORDER BY designation"));
        model.addAttribute("taux", jdbc.queryForList("SELECT code_taux, libelle_taux FROM TAUX_TVA ORDER BY taux DESC"));
        return "editeur";
    }

    @GetMapping("/{id}/donnees")
    @ResponseBody
    public Map<String, Object> donnees(@PathVariable int id, HttpSession session) {
        Droits.exiger(session);
        Map<String, Object> d = jdbc.queryForMap(
                "SELECT d.type_document AS type, d.statut, d.code_client AS codeClient, d.code_taux AS codeTaux, d.taux_remise AS tauxRemise, "
                        + "d.montant_remise AS montantRemise, d.exonere, d.motif_exoneration AS motifExoneration, v.duree_validite_jours AS dureeValidite, "
                        + "CAST(f.date_echeance AS CHAR) AS echeance FROM `DOCUMENT` d LEFT JOIN DEVIS v ON v.id_document = d.id_document "
                        + "LEFT JOIN FACTURE f ON f.id_document = d.id_document WHERE d.id_document = ?", id);
        droit(session, (String) d.get("type"));
        if (!"BROUILLON".equals(d.get("statut"))) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Document déjà émis.");
        List<Map<String, Object>> sections = new ArrayList<>();
        for (var s : jdbc.queryForList("SELECT num_section, titre_section AS titre FROM SECTION WHERE id_document = ? ORDER BY num_section", id)) {
            Map<String, Object> section = new HashMap<>();
            section.put("titre", s.get("titre"));
            section.put("lignes", jdbc.queryForList(
                    "SELECT ref_article AS refArticle, libelle_ligne AS libelle, quantite, nb_jours AS nbJours, nb_personnes AS nbPersonnes, "
                            + "pu_applique_ht AS pu FROM LIGNE WHERE id_document = ? AND num_section = ? ORDER BY num_ligne", id, s.get("num_section")));
            sections.add(section);
        }
        Map<String, Object> resultat = new HashMap<>(d);
        resultat.put("sections", sections);
        return resultat;
    }

    @PostMapping("/apercu")
    @ResponseBody
    public EditeurService.Apercu apercu(@RequestBody Brouillon b, HttpSession session) {
        return editeur.apercu(b, droit(session, b.type()));
    }

    @PostMapping("/enregistrer")
    @ResponseBody
    public Map<String, Integer> enregistrer(@RequestBody Brouillon b, HttpSession session) {
        return Map.of("id", editeur.enregistrer(b, droit(session, b.type())));
    }

    private int droit(HttpSession session, String type) {
        return Droits.exiger(session, "FACTURE".equals(type) ? "COMPTABLE" : "COMMERCIAL").id();
    }
}
