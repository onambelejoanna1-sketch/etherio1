package cm.ensp.factures.config;

import cm.ensp.factures.model.Utilisateur;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;

/** Contrôle des trois rôles applicatifs (EF-14). ADMIN a tous les droits. */
public final class Droits {
    private Droits() {}

    public static Utilisateur exiger(HttpSession session, String... roles) {
        if (!(session.getAttribute("utilisateur") instanceof Utilisateur u))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Connexion requise.");
        if (!"ADMIN".equals(u.role()) && roles.length > 0 && !Arrays.asList(roles).contains(u.role()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès refusé pour le rôle " + u.role() + ".");
        return u;
    }
}
