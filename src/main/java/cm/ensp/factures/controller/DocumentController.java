package cm.ensp.factures.controller;

import cm.ensp.factures.config.Droits;
import cm.ensp.factures.model.Utilisateur;
import cm.ensp.factures.pdf.PdfService;
import cm.ensp.factures.repository.DocumentRepository;
import cm.ensp.factures.service.DocumentService;
import cm.ensp.factures.util.MontantEnLettres;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;

@Controller
@RequestMapping("/documents")
public class DocumentController {
    private final DocumentRepository documents;
    private final DocumentService service;
    private final PdfService pdf;
    private final JdbcTemplate jdbc;

    public DocumentController(DocumentRepository documents, DocumentService service, PdfService pdf, JdbcTemplate jdbc) {
        this.documents = documents;
        this.service = service;
        this.pdf = pdf;
        this.jdbc = jdbc;
    }

    @GetMapping
    public String liste(Model model) {
        service.expirer();
        model.addAttribute("documents", documents.derniers());
        return "documents";
    }

    @GetMapping("/{id}/totaux")
    public String totaux(@PathVariable int id, HttpSession session, Model model) {
        Utilisateur u = Droits.exiger(session);
        var d = documents.totaux(id);
        if (d == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        boolean admin = "ADMIN".equals(u.role());
        model.addAttribute("document", d);
        model.addAttribute("lettres", MontantEnLettres.enFrancsCfa(d.totalTtc().longValue()));
        model.addAttribute("commercial", admin || "COMMERCIAL".equals(u.role()));
        model.addAttribute("comptable", admin || "COMPTABLE".equals(u.role()));
        model.addAttribute("echeanceParDefaut", LocalDate.now().plusDays(30).toString());
        if ("FACTURE".equals(d.typeDocument())) {
            model.addAttribute("solde", jdbc.queryForMap("SELECT total_regle, reste_a_payer FROM v_reste_a_payer WHERE id_document_facture = ?", id));
            model.addAttribute("reglements", jdbc.queryForList(
                    "SELECT num_reglement, date_reglement, montant, mode_paiement, reference_paiement FROM REGLEMENT WHERE id_document_facture = ? ORDER BY num_reglement", id));
        }
        return "document-totaux";
    }

    @PostMapping("/{id}/emettre")
    public String emettre(@PathVariable int id, HttpSession session) {
        var d = documents.totaux(id);
        if (d == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        Utilisateur u = Droits.exiger(session, "DEVIS".equals(d.typeDocument()) ? "COMMERCIAL" : "COMPTABLE");
        service.emettre(id, u.id());
        return voir(id);
    }

    @PostMapping("/{id}/statut")
    public String statut(@PathVariable int id, @RequestParam String statut, HttpSession session) {
        service.statutDevis(id, statut, Droits.exiger(session, "COMMERCIAL").id());
        return voir(id);
    }

    @PostMapping("/{id}/dupliquer")
    public String dupliquer(@PathVariable int id, HttpSession session) {
        return voir(service.dupliquer(id, Droits.exiger(session, "COMMERCIAL").id()));
    }

    @PostMapping("/{id}/convertir")
    public String convertir(@PathVariable int id, @RequestParam LocalDate echeance,
                            @RequestParam(defaultValue = "100") BigDecimal pourcentage, HttpSession session) {
        return voir(service.convertir(id, Droits.exiger(session, "COMMERCIAL", "COMPTABLE").id(), echeance, pourcentage));
    }

    @PostMapping("/{id}/reglements")
    public String regler(@PathVariable int id, @RequestParam BigDecimal montant, @RequestParam String mode,
                         @RequestParam(required = false) String reference, HttpSession session) {
        service.regler(id, montant, mode, reference, Droits.exiger(session, "COMPTABLE").id());
        return voir(id);
    }

    @PostMapping("/{id}/avoir")
    public String avoir(@PathVariable int id, @RequestParam String motif, HttpSession session) {
        return voir(service.avoir(id, motif, Droits.exiger(session, "COMPTABLE").id()));
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable int id, HttpSession session) {
        Droits.exiger(session);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("document-" + id + ".pdf").build().toString())
                .body(pdf.document(id));
    }

    private String voir(int id) { return "redirect:/documents/" + id + "/totaux"; }
}
