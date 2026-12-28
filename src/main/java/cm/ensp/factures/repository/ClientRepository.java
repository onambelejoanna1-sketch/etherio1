package cm.ensp.factures.repository;

import cm.ensp.factures.model.Client;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ClientRepository {
    private static final String COLONNES = "code_client, type_client, nom_client, niu_client, telephone, email, archive";
    private final JdbcTemplate jdbc;
    public ClientRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Client> rechercher(String texte) {
        String q = "%" + (texte == null ? "" : texte.trim()) + "%";
        return jdbc.query("SELECT " + COLONNES + " FROM CLIENT WHERE code_client LIKE ? OR nom_client LIKE ? OR telephone LIKE ? ORDER BY nom_client",
                (rs, n) -> lire(rs), q, q, q);
    }

    public Client trouver(String code) {
        return jdbc.queryForObject("SELECT " + COLONNES + " FROM CLIENT WHERE code_client = ?", (rs, n) -> lire(rs), code);
    }

    public void creer(Client c) {
        jdbc.update("INSERT INTO CLIENT(code_client,type_client,nom_client,niu_client,telephone,email) VALUES(?,?,?,?,?,?)",
                c.codeClient(), c.typeClient(), c.nomClient(), vide(c.niuClient()), vide(c.telephone()), vide(c.email()));
    }

    public void modifier(Client c) {
        jdbc.update("UPDATE CLIENT SET type_client=?, nom_client=?, niu_client=?, telephone=?, email=? WHERE code_client=?",
                c.typeClient(), c.nomClient(), vide(c.niuClient()), vide(c.telephone()), vide(c.email()), c.codeClient());
    }

    public void archiver(String code) {
        jdbc.update("UPDATE CLIENT SET archive = 1 WHERE code_client = ?", code);
    }

    /** NIU est UNIQUE : un champ vide doit être NULL. */
    private static String vide(String v) { return v == null || v.isBlank() ? null : v.trim(); }

    private static Client lire(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Client(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6), rs.getBoolean(7));
    }
}
