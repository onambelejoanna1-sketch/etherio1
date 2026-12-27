package cm.ensp.factures.controller;

import cm.ensp.factures.repository.DocumentRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {
    private final DocumentRepository documents;
    public DashboardController(DocumentRepository documents) { this.documents = documents; }

    @GetMapping("/tableau-de-bord")
    public String dashboard(HttpSession session, Model model) {
        if (session.getAttribute("utilisateur") == null) return "redirect:/connexion";
        model.addAttribute("documents", documents.derniers());
        model.addAttribute("utilisateur", session.getAttribute("utilisateur"));
        return "dashboard";
    }
}
