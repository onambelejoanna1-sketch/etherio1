package cm.ensp.factures.repository;

import cm.ensp.factures.model.Client;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ClientRepository {
    private final JdbcTemplate jdbc;
    public ClientRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Client> rechercher(String texte) {
        String q = "%" + (texte == null ? "" : texte.trim()) + "%";
        return jdbc.query("""
                SELECT code_client, type_client, nom_client, niu_client, telephone, email, archive
                FROM CLIENT WHERE code_client LIKE ? OR nom_client LIKE ? OR telephone LIKE ?
                ORDER BY nom_client""", (rs, n) -> new Client(rs.getString(1), rs.getString(2), rs.getString(3),
                rs.getString(4), rs.getString(5), rs.getString(6), rs.getBoolean(7)), q, q, q);
    }

    public void creer(Client c) {
        jdbc.update("INSERT INTO CLIENT(code_client,type_client,nom_client,niu_client,telephone,email) VALUES(?,?,?,?,?,?)",
                c.codeClient(), c.typeClient(), c.nomClient(), c.niuClient(), c.telephone(), c.email());
    }

    public void archiver(String code) {
        jdbc.update("UPDATE CLIENT SET archive = 1 WHERE code_client = ?", code);
    }
}
