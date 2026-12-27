package cm.ensp.factures.controller;

import cm.ensp.factures.model.Client;
import cm.ensp.factures.repository.ClientRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/clients")
public class ClientController {
    private final ClientRepository clients;
    public ClientController(ClientRepository clients) { this.clients = clients; }

    private boolean nonConnecte(HttpSession session) { return session.getAttribute("utilisateur") == null; }

    @GetMapping
    public String liste(@RequestParam(defaultValue = "") String recherche, HttpSession session, Model model) {
        if (nonConnecte(session)) return "redirect:/connexion";
        model.addAttribute("clients", clients.rechercher(recherche));
        model.addAttribute("recherche", recherche);
        return "clients";
    }

    @GetMapping("/nouveau")
    public String nouveau(HttpSession session) {
        return nonConnecte(session) ? "redirect:/connexion" : "client-form";
    }

    @PostMapping
    public String creer(@RequestParam String codeClient, @RequestParam String typeClient,
                        @RequestParam String nomClient, @RequestParam(required = false) String niuClient,
                        @RequestParam(required = false) String telephone, @RequestParam(required = false) String email,
                        HttpSession session) {
        if (nonConnecte(session)) return "redirect:/connexion";
        clients.creer(new Client(codeClient, typeClient, nomClient, niuClient, telephone, email, false));
        return "redirect:/clients";
    }

    @PostMapping("/{code}/archiver")
    public String archiver(@PathVariable String code, HttpSession session) {
        if (nonConnecte(session)) return "redirect:/connexion";
        clients.archiver(code);
        return "redirect:/clients";
    }
}
