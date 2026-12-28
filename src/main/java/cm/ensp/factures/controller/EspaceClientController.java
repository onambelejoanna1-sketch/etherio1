package cm.ensp.factures.controller;

import cm.ensp.factures.model.Utilisateur;
import cm.ensp.factures.pdf.PdfService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class EspaceClientController {
    private final JdbcTemplate jdbc;
    private final PdfService pdf;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public EspaceClientController(JdbcTemplate jdbc, PdfService pdf) {
        this.jdbc = jdbc;
        this.pdf = pdf;
    }

    @GetMapping("/client/connexion")
    public String page() { return "client-connexion"; }

    @PostMapping("/client/connexion")
    public String connecter(@RequestParam String codeClient, @RequestParam String motDePasse,
                            HttpServletRequest request, Model model) {
        var comptes = jdbc.queryForList(
                "SELECT c.code_client, a.hash_mot_de_passe FROM COMPTE_CLIENT a JOIN CLIENT c ON c.code_client = a.code_client WHERE c.code_client = ? AND c.archive = 0",
                codeClient.trim());
        if (comptes.isEmpty() || !encoder.matches(motDePasse, (String) comptes.get(0).get("hash_mot_de_passe"))) {
            model.addAttribute("erreur", "Code client ou mot de passe incorrect.");
            return "client-connexion";
        }
        request.getSession().invalidate();
        request.getSession(true).setAttribute("codeClient", comptes.get(0).get("code_client"));
        return "redirect:/client/factures";
    }

    @GetMapping("/client/factures")
    public String factures(HttpSession session, Model model) {
        Object code = session.getAttribute("codeClient");
        if (code == null) return "redirect:/client/connexion";
        model.addAttribute("factures", jdbc.queryForList(
                "SELECT * FROM v_reste_a_payer WHERE code_client = ? AND statut <> 'BROUILLON' ORDER BY id_document_facture DESC",
                code));
        return "client-factures";
    }

    @GetMapping("/client/factures/{id}/pdf")
    public ResponseEntity<byte[]> telecharger(@PathVariable int id, HttpSession session) {
        Object code = session.getAttribute("codeClient");
        if (code == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        // Un client ne peut télécharger que ses propres factures émises
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM v_reste_a_payer WHERE id_document_facture = ? AND code_client = ? AND statut <> 'BROUILLON'",
                Integer.class, id, code);
        if (n == null || n == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=facture-" + id + ".pdf")
                .body(pdf.document(id));
    }

    @PostMapping("/client/deconnexion")
    public String deconnecter(HttpSession session) {
        session.invalidate();
        return "redirect:/client/connexion";
    }

    // Réservé à l'administrateur : créer ou changer l'accès d'un client
    @GetMapping("/acces-clients")
    public String acces(HttpSession session) {
        return admin(session) ? "acces-clients" : "redirect:/connexion";
    }

    @PostMapping("/acces-clients")
    public String enregistrer(@RequestParam String codeClient, @RequestParam String motDePasse,
                              HttpSession session, Model model) {
        if (!admin(session)) return "redirect:/connexion";
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM CLIENT WHERE code_client = ?", Integer.class, codeClient.trim());
        if (n == null || n == 0 || motDePasse.length() < 8) {
            model.addAttribute("message", "Client introuvable ou mot de passe de moins de 8 caractères.");
        } else {
            jdbc.update("REPLACE INTO COMPTE_CLIENT(code_client, hash_mot_de_passe) VALUES (?, ?)",
                    codeClient.trim(), encoder.encode(motDePasse));
            model.addAttribute("message", "Accès enregistré.");
        }
        return "acces-clients";
    }

    private boolean admin(HttpSession session) {
        return session.getAttribute("utilisateur") instanceof Utilisateur u && "ADMIN".equals(u.role());
    }
}
