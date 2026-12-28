package cm.ensp.factures.controller;

import cm.ensp.factures.config.Droits;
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
    public String nouveau(HttpSession session, Model model) {
        Droits.exiger(session, "COMMERCIAL");
        model.addAttribute("client", new Client("", "PERSONNE_MORALE", "", "", "", "", false));
        model.addAttribute("edition", false);
        return "client-form";
    }

    @GetMapping("/{code}/modifier")
    public String modifier(@PathVariable String code, HttpSession session, Model model) {
        Droits.exiger(session, "COMMERCIAL");
        model.addAttribute("client", clients.trouver(code));
        model.addAttribute("edition", true);
        return "client-form";
    }

    @PostMapping("/{code}/modifier")
    public String enregistrer(@PathVariable String code, @RequestParam String typeClient,
                              @RequestParam String nomClient, @RequestParam(required = false) String niuClient,
                              @RequestParam(required = false) String telephone, @RequestParam(required = false) String email,
                              HttpSession session) {
        Droits.exiger(session, "COMMERCIAL");
        clients.modifier(new Client(code, typeClient, nomClient, niuClient, telephone, email, false));
        return "redirect:/clients";
    }

    @PostMapping
    public String creer(@RequestParam String codeClient, @RequestParam String typeClient,
                        @RequestParam String nomClient, @RequestParam(required = false) String niuClient,
                        @RequestParam(required = false) String telephone, @RequestParam(required = false) String email,
                        HttpSession session) {
        Droits.exiger(session, "COMMERCIAL");
        clients.creer(new Client(codeClient, typeClient, nomClient, niuClient, telephone, email, false));
        return "redirect:/clients";
    }

    @PostMapping("/{code}/archiver")
    public String archiver(@PathVariable String code, HttpSession session) {
        Droits.exiger(session, "COMMERCIAL");
        clients.archiver(code);
        return "redirect:/clients";
    }
}
