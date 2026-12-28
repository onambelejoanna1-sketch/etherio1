package cm.ensp.factures.service;

import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Date;
import java.sql.Types;
import java.time.LocalDate;

/** Appels des procédures stockées : les règles métier restent dans la base. */
@Service
public class DocumentService {
    private final JdbcTemplate jdbc;

    public DocumentService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public String emettre(int id, int user) {
        return jdbc.execute((ConnectionCallback<String>) c -> {
            try (CallableStatement s = c.prepareCall("{call emettre_document(?,?,?)}")) {
                s.setInt(1, id);
                s.setInt(2, user);
                s.registerOutParameter(3, Types.VARCHAR);
                s.execute();
                return s.getString(3);
            }
        });
    }

    public int dupliquer(int devis, int user) {
        return jdbc.execute((ConnectionCallback<Integer>) c -> {
            try (CallableStatement s = c.prepareCall("{call dupliquer_devis(?,?,?)}")) {
                s.setInt(1, devis);
                s.setInt(2, user);
                s.registerOutParameter(3, Types.INTEGER);
                s.execute();
                return s.getInt(3);
            }
        });
    }

    public int convertir(int devis, int user, LocalDate echeance, java.math.BigDecimal pourcentage) {
        return jdbc.execute((ConnectionCallback<Integer>) c -> {
            try (CallableStatement s = c.prepareCall("{call convertir_devis(?,?,?,?,?)}")) {
                s.setInt(1, devis);
                s.setInt(2, user);
                s.setDate(3, Date.valueOf(echeance));
                s.setBigDecimal(4, pourcentage);
                s.registerOutParameter(5, Types.INTEGER);
                s.execute();
                return s.getInt(5);
            }
        });
    }

    public void statutDevis(int devis, String statut, int user) {
        jdbc.update("CALL changer_statut_devis(?,?,?)", devis, statut, user);
    }

    public void regler(int facture, BigDecimal montant, String mode, String reference, int user) {
        jdbc.execute((ConnectionCallback<Void>) c -> {
            try (CallableStatement s = c.prepareCall("{call enregistrer_reglement(?,?,?,?,?,?)}")) {
                s.setInt(1, facture);
                s.setBigDecimal(2, montant);
                s.setString(3, mode);
                s.setString(4, reference);
                s.setInt(5, user);
                s.registerOutParameter(6, Types.VARCHAR);
                s.execute();
                return null;
            }
        });
    }

    public int avoir(int facture, String motif, int user) {
        return jdbc.execute((ConnectionCallback<Integer>) c -> {
            try (CallableStatement s = c.prepareCall("{call creer_avoir(?,?,?,?,?)}")) {
                s.setInt(1, facture);
                s.setString(2, motif);
                s.setInt(3, user);
                s.registerOutParameter(4, Types.INTEGER);
                s.registerOutParameter(5, Types.VARCHAR);
                s.execute();
                return s.getInt(4);
            }
        });
    }

    /** Expiration automatique : chaque heure, et au démarrage. */
    @Scheduled(initialDelay = 5_000, fixedDelay = 3_600_000)
    public void expirer() {
        jdbc.update("CALL expirer_devis()");
    }
}
