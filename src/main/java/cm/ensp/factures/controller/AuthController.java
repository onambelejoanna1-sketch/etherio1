package cm.ensp.factures.controller;

import cm.ensp.factures.model.Utilisateur;
import cm.ensp.factures.repository.UtilisateurRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class AuthController {
    private final UtilisateurRepository users;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthController(UtilisateurRepository users) { this.users = users; }

    @GetMapping({"/", "/connexion"})
    public String connexion(HttpSession session) {
        return session.getAttribute("utilisateur") == null ? "connexion" : "redirect:/tableau-de-bord";
    }

    @PostMapping("/connexion")
    public String connecter(@RequestParam String login, @RequestParam String motDePasse,
                            HttpSession session, Model model) {
        var user = users.trouver(login);
        String hash = users.hash(login);
        if (user.isEmpty() || !user.get().actif() || hash == null || !encoder.matches(motDePasse, hash)) {
            model.addAttribute("erreur", "Identifiant ou mot de passe incorrect.");
            return "connexion";
        }
        session.setAttribute("utilisateur", user.get());
        return "redirect:/tableau-de-bord";
    }

    @PostMapping("/deconnexion")
    public String deconnecter(HttpSession session) {
        session.invalidate();
        return "redirect:/connexion";
    }
}
