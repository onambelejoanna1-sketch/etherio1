package cm.ensp.factures.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlOutParameter;
import org.springframework.jdbc.core.SqlParameter;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.stereotype.Service;

import java.sql.Types;

@Service
public class DocumentService {
    private final JdbcTemplate jdbc;

    public DocumentService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public String emettre(int idDocument, int idUtilisateur) {
        SimpleJdbcCall call = new SimpleJdbcCall(jdbc)
                .withProcedureName("emettre_document")
                .declareParameters(new SqlParameter("p_id_document", Types.INTEGER),
                        new SqlParameter("p_id_utilisateur", Types.INTEGER),
                        new SqlOutParameter("p_numero", Types.VARCHAR));
        Object numero = call.execute(idDocument, idUtilisateur).get("p_numero");
        return numero == null ? "" : numero.toString();
    }
}
