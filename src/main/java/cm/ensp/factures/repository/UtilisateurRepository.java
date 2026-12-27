package cm.ensp.factures.repository;

import cm.ensp.factures.model.Utilisateur;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class UtilisateurRepository {
    private final JdbcTemplate jdbc;
    public UtilisateurRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Optional<Utilisateur> trouver(String login) {
        return jdbc.query("SELECT id_utilisateur, login, nom_utilisateur, role, actif FROM UTILISATEUR WHERE login = ?",
                rs -> rs.next() ? Optional.of(new Utilisateur(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getBoolean(5))) : Optional.empty(), login);
    }

    public String hash(String login) {
        return jdbc.query("SELECT hash_mot_de_passe FROM UTILISATEUR WHERE login = ?", rs -> rs.next() ? rs.getString(1) : null, login);
    }
}
