package cm.ensp.factures.controller;

import cm.ensp.factures.repository.ArticleRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/articles")
public class ArticleController {
    private final ArticleRepository articles;
    public ArticleController(ArticleRepository articles) { this.articles = articles; }

    @GetMapping
    public String liste(@RequestParam(defaultValue = "") String recherche, HttpSession session, Model model) {
        if (session.getAttribute("utilisateur") == null) return "redirect:/connexion";
        model.addAttribute("articles", articles.rechercher(recherche));
        model.addAttribute("recherche", recherche);
        return "articles";
    }
}
