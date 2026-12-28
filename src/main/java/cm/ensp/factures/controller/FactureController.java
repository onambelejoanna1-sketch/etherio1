package cm.ensp.factures.controller;

import cm.ensp.factures.model.Utilisateur;
import cm.ensp.factures.service.DocumentService;
import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequestMapping("/factures/nouvelle")
public class FactureController {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final DocumentService service;

    public FactureController(JdbcTemplate jdbc, TransactionTemplate transaction, DocumentService service) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.service = service;
    }

    @GetMapping
    public String formulaire(HttpSession session, Model model) {
        if (session.getAttribute("utilisateur") == null) return "redirect:/connexion";
        model.addAttribute("clients", jdbc.queryForList("SELECT code_client, nom_client FROM CLIENT WHERE archive = 0 ORDER BY nom_client"));
        model.addAttribute("articles", jdbc.queryForList("SELECT ref_article, designation, prix_catalogue_ht FROM ARTICLE ORDER BY designation"));
        return "facture-form";
    }

    @PostMapping
    public String creer(@RequestParam String codeClient, @RequestParam String echeance,
                        @RequestParam List<String> article, @RequestParam List<String> quantite,
                        HttpSession session) {
        if (!(session.getAttribute("utilisateur") instanceof Utilisateur user)) return "redirect:/connexion";
        if (article.stream().allMatch(String::isBlank)) return "redirect:/factures/nouvelle";

        Integer id = transaction.execute(statut -> {
            jdbc.update("INSERT INTO `DOCUMENT`(type_document, id_utilisateur, code_taux, code_client) VALUES ('FACTURE', ?, 'TVA_19_25', ?)",
                    user.id(), codeClient);
            Integer doc = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
            jdbc.update("INSERT INTO FACTURE(id_document, date_echeance) VALUES (?, ?)", doc, echeance);
            jdbc.update("INSERT INTO SECTION VALUES (?, 1, 'Prestations')", doc);
            int n = 0;
            for (int i = 0; i < article.size(); i++) {
                if (article.get(i).isBlank()) continue;
                jdbc.update("INSERT INTO LIGNE(id_document, num_section, num_ligne, libelle_ligne, quantite, nb_jours, nb_personnes, pu_applique_ht, ref_article) "
                                + "SELECT ?, 1, ?, designation, ?, NULL, NULL, prix_catalogue_ht, ref_article FROM ARTICLE WHERE ref_article = ?",
                        doc, ++n, new BigDecimal(quantite.get(i)), article.get(i));
            }
            return doc;
        });
        // La procédure SQL attribue le numéro officiel et passe la facture à EMISE
        service.emettre(id, user.id());
        return "redirect:/documents/" + id + "/totaux";
    }
}
