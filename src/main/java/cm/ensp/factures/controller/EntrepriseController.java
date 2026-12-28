package cm.ensp.factures.controller;

import cm.ensp.factures.config.Droits;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Paramétrage de l'entreprise (EF-01) : les 12 éléments du rapport R1, modifiables. Réservé à l'administrateur. */
@Controller
@RequestMapping("/entreprise")
public class EntrepriseController {
    private static final List<String> TEXTES = List.of("raison_sociale", "sigle", "niu", "rccm", "coordonnees",
            "telephone", "email", "banque_et_rib", "conditions", "conditions_facture",
            "forme_juridique", "slogan", "site_web", "signataire");
    private static final List<String> IMAGES = List.of("logo", "cachet", "signature");
    private final JdbcTemplate jdbc;

    public EntrepriseController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping
    public String page(HttpSession session, Model model) {
        Droits.exiger(session, "ADMIN");
        model.addAttribute("e", jdbc.queryForMap("SELECT * FROM ENTREPRISE ORDER BY id_entreprise LIMIT 1"));
        return "entreprise";
    }

    @PostMapping
    public String enregistrer(@RequestParam Map<String, String> champs,
                              @RequestParam(required = false) MultipartFile logo,
                              @RequestParam(required = false) MultipartFile cachet,
                              @RequestParam(required = false) MultipartFile signature,
                              HttpSession session) throws IOException {
        Droits.exiger(session, "ADMIN");
        Integer id = jdbc.queryForObject("SELECT MIN(id_entreprise) FROM ENTREPRISE", Integer.class);
        if (champs.getOrDefault("raison_sociale", "").isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La raison sociale est obligatoire.");
        // Les noms de colonnes viennent des listes fixes ci-dessus, jamais de la requête.
        for (String colonne : TEXTES)
            jdbc.update("UPDATE ENTREPRISE SET " + colonne + " = ? WHERE id_entreprise = ?", champs.get(colonne), id);
        MultipartFile[] fichiers = {logo, cachet, signature};
        for (int i = 0; i < fichiers.length; i++) {
            if (fichiers[i] == null || fichiers[i].isEmpty()) continue;
            jdbc.update("UPDATE ENTREPRISE SET " + IMAGES.get(i) + " = ? WHERE id_entreprise = ?",
                    sauver(fichiers[i], IMAGES.get(i)), id);
        }
        return "redirect:/entreprise";
    }

    /** Vérifie que le fichier est une image et la réduit à 600 px pour garder des PDF de moins de 1 Mo. */
    private String sauver(MultipartFile fichier, String nom) throws IOException {
        BufferedImage source;
        try (InputStream in = fichier.getInputStream()) { source = ImageIO.read(in); }
        if (source == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image PNG ou JPEG attendue.");
        double echelle = Math.min(1.0, 600.0 / Math.max(source.getWidth(), source.getHeight()));
        int l = Math.max(1, (int) (source.getWidth() * echelle));
        int h = Math.max(1, (int) (source.getHeight() * echelle));
        BufferedImage cible = new BufferedImage(l, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = cible.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, 0, 0, l, h, null);
        g.dispose();
        Path dossier = Path.of("uploads");
        Files.createDirectories(dossier);
        Path chemin = dossier.resolve(nom + ".png");
        ImageIO.write(cible, "png", chemin.toFile());
        return chemin.toString();
    }
}
