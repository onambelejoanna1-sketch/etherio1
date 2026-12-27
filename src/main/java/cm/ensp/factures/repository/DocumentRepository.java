package cm.ensp.factures.repository;

import cm.ensp.factures.model.TotalDocument;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class DocumentRepository {
    private final JdbcTemplate jdbc;
    public DocumentRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<TotalDocument> derniers() {
        return jdbc.query("SELECT id_document, numero, type_document, statut, total_ht_brut, remise, net_ht, taux_tva_applique, montant_tva, total_ttc FROM v_totaux_document ORDER BY id_document DESC LIMIT 30",
                (rs, n) -> lire(rs));
    }

    public TotalDocument totaux(int id) {
        return jdbc.query("SELECT id_document, numero, type_document, statut, total_ht_brut, remise, net_ht, taux_tva_applique, montant_tva, total_ttc FROM v_totaux_document WHERE id_document = ?",
                rs -> rs.next() ? lire(rs) : null, id);
    }

    private TotalDocument lire(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new TotalDocument(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getBigDecimal(5), rs.getBigDecimal(6), rs.getBigDecimal(7), rs.getBigDecimal(8), rs.getBigDecimal(9), rs.getBigDecimal(10));
    }
}
