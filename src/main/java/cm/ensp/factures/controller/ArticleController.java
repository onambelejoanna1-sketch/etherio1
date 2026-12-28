package cm.ensp.factures.controller;

import cm.ensp.factures.config.Droits;
import cm.ensp.factures.model.Article;
import cm.ensp.factures.repository.ArticleRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@Controller
@RequestMapping("/articles")
public class ArticleController {
    private final ArticleRepository articles;
    public ArticleController(ArticleRepository articles) { this.articles = articles; }

    @GetMapping
    public String liste(@RequestParam(defaultValue = "") String recherche, Model model) {
        model.addAttribute("articles", articles.rechercher(recherche));
        model.addAttribute("recherche", recherche);
        return "articles";
    }

    @GetMapping("/nouveau")
    public String nouveau(HttpSession session, Model model) {
        Droits.exiger(session, "COMMERCIAL");
        return formulaire(model, new Article("", "", "FOURNITURE", null, "U", null), false);
    }

    @GetMapping("/{ref}/modifier")
    public String modifier(@PathVariable String ref, HttpSession session, Model model) {
        Droits.exiger(session, "COMMERCIAL");
        return formulaire(model, articles.trouver(ref), true);
    }

    @PostMapping
    public String creer(@RequestParam String refArticle, @RequestParam String designation, @RequestParam String natureArticle,
                        @RequestParam BigDecimal prixCatalogueHt, @RequestParam String codeUnite, @RequestParam String codeFamille,
                        HttpSession session) {
        Droits.exiger(session, "COMMERCIAL");
        articles.creer(new Article(refArticle, designation, natureArticle, prixCatalogueHt, codeUnite, codeFamille));
        return "redirect:/articles";
    }

    @PostMapping("/{ref}/modifier")
    public String enregistrer(@PathVariable String ref, @RequestParam String designation, @RequestParam String natureArticle,
                              @RequestParam BigDecimal prixCatalogueHt, @RequestParam String codeUnite, @RequestParam String codeFamille,
                              HttpSession session) {
        Droits.exiger(session, "COMMERCIAL");
        articles.modifier(new Article(ref, designation, natureArticle, prixCatalogueHt, codeUnite, codeFamille));
        return "redirect:/articles";
    }

    @PostMapping("/{ref}/archiver")
    public String archiver(@PathVariable String ref, HttpSession session) {
        Droits.exiger(session, "COMMERCIAL");
        articles.archiver(ref);
        return "redirect:/articles";
    }

    private String formulaire(Model model, Article article, boolean edition) {
        model.addAttribute("article", article);
        model.addAttribute("edition", edition);
        model.addAttribute("unites", articles.unites());
        model.addAttribute("familles", articles.familles());
        return "article-form";
    }
}
