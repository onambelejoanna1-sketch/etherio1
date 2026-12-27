package cm.ensp.factures.controller;

import cm.ensp.factures.repository.DocumentRepository;
import cm.ensp.factures.service.DocumentService;
import cm.ensp.factures.pdf.PdfService;
import cm.ensp.factures.model.Utilisateur;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

@Controller
@RequestMapping("/documents")
public class DocumentController {
    private final DocumentRepository documents;
    private final DocumentService service;
    private final PdfService pdf;
    public DocumentController(DocumentRepository documents, DocumentService service, PdfService pdf) {
        this.documents = documents;
        this.service = service;
        this.pdf = pdf;
    }

    @GetMapping
    public String liste(HttpSession session, Model model) {
        if (session.getAttribute("utilisateur") == null) return "redirect:/connexion";
        model.addAttribute("documents", documents.derniers());
        return "documents";
    }

    @GetMapping("/{id}/totaux")
    public String totaux(@PathVariable int id, HttpSession session, Model model) {
        if (session.getAttribute("utilisateur") == null) return "redirect:/connexion";
        model.addAttribute("document", documents.totaux(id));
        return "document-totaux";
    }

    @PostMapping("/{id}/emettre")
    public String emettre(@PathVariable int id, HttpSession session) {
        if (session.getAttribute("utilisateur") == null) return "redirect:/connexion";
        Utilisateur user = (Utilisateur) session.getAttribute("utilisateur");
        service.emettre(id, user.id());
        return "redirect:/documents/" + id + "/totaux";
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable int id, HttpSession session) {
        if (session.getAttribute("utilisateur") == null) return ResponseEntity.status(302).build();
        var document = documents.totaux(id);
        if (document == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("document-" + id + ".pdf").build().toString())
                .body(pdf.document(document));
    }
}
