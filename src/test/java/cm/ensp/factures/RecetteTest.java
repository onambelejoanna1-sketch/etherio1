package cm.ensp.factures;

import cm.ensp.factures.util.MontantEnLettres;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Recette CT-01 à CT-06 sur une base de TEST (les documents émis par CT-06 ne peuvent pas être supprimés).
 * Variables : RECETTE_URL, RECETTE_USER, RECETTE_PASSWORD.
 */
@EnabledIfEnvironmentVariable(named = "RECETTE_URL", matches = ".+")
class RecetteTest {
    private static Connection connexion() throws SQLException {
        return DriverManager.getConnection(System.getenv("RECETTE_URL"), System.getenv("RECETTE_USER"), System.getenv("RECETTE_PASSWORD"));
    }

    private static long nombre(Connection c, String sql) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            assertTrue(r.next());
            return r.getLong(1);
        }
    }

    private static int brouillon(Connection c) throws SQLException {
        try (Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO `DOCUMENT`(type_document,id_utilisateur,code_taux,code_client) VALUES('FACTURE',1,'TVA_19_25','CLI-0007')");
            int id = (int) nombre(c, "SELECT LAST_INSERT_ID()");
            s.executeUpdate("INSERT INTO FACTURE(id_document,date_echeance) VALUES(" + id + ", CURDATE())");
            s.executeUpdate("INSERT INTO SECTION VALUES(" + id + ",1,'Recette')");
            s.executeUpdate("INSERT INTO LIGNE VALUES(" + id + ",1,1,'Recette',1,NULL,NULL,1000,'ART-001')");
            return id;
        }
    }

    private static String emettre(Connection c, int id) throws SQLException {
        try (CallableStatement s = c.prepareCall("{call emettre_document(?,1,?)}")) {
            s.setInt(1, id);
            s.registerOutParameter(2, Types.VARCHAR);
            s.execute();
            return s.getString(2);
        }
    }

    private static void refuse(Connection c, String sql) {
        assertThrows(SQLException.class, () -> {
            try (Statement s = c.createStatement()) { s.executeUpdate(sql); }
        }, sql);
    }

    @Test
    void ct01TotalDeReference() throws SQLException {
        try (Connection c = connexion()) {
            assertEquals(894017, nombre(c, "SELECT total_ttc FROM v_totaux_document WHERE id_document = 1"));
        }
    }

    @Test
    void ct02MontantEnLettres() {
        assertEquals("huit cent quatre-vingt-quatorze mille dix-sept", MontantEnLettres.convertir(894017));
    }

    @Test
    void ct03PrixEtQuantiteInvalides() throws SQLException {
        try (Connection c = connexion()) {
            int id = brouillon(c);
            refuse(c, "UPDATE LIGNE SET quantite = 0 WHERE id_document = " + id);
            refuse(c, "UPDATE LIGNE SET pu_applique_ht = -1 WHERE id_document = " + id);
        }
    }

    @Test
    void ct04DesignationEnDouble() throws SQLException {
        try (Connection c = connexion()) {
            refuse(c, "INSERT INTO ARTICLE(ref_article,designation,nature_article,prix_catalogue_ht,code_unite,code_famille) "
                    + "SELECT 'ART-DOUBLON',designation,nature_article,prix_catalogue_ht,code_unite,code_famille FROM ARTICLE WHERE ref_article='ART-001'");
        }
    }

    @Test
    void ct05DocumentEmisImmuable() throws SQLException {
        try (Connection c = connexion()) {
            int id = brouillon(c);
            emettre(c, id);
            refuse(c, "UPDATE LIGNE SET quantite = 2 WHERE id_document = " + id);
            refuse(c, "UPDATE `DOCUMENT` SET taux_remise = 5 WHERE id_document = " + id);
            refuse(c, "DELETE FROM `DOCUMENT` WHERE id_document = " + id);
        }
    }

    @Test
    void ct06VingtEmissionsDepuisDeuxSessions() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try (Connection a = connexion(); Connection b = connexion()) {
            List<Callable<List<String>>> taches = new ArrayList<>();
            for (Connection c : List.of(a, b)) {
                List<Integer> ids = new ArrayList<>();
                for (int i = 0; i < 10; i++) ids.add(brouillon(c));
                taches.add(() -> {
                    List<String> numeros = new ArrayList<>();
                    for (int id : ids) numeros.add(emettre(c, id));
                    return numeros;
                });
            }
            SortedSet<Integer> suite = new TreeSet<>();
            for (var f : pool.invokeAll(taches))
                for (String n : f.get()) suite.add(Integer.parseInt(n.substring(n.lastIndexOf('-') + 1)));
            assertEquals(20, suite.size());
            assertEquals(19, suite.last() - suite.first());
        } finally {
            pool.shutdown();
        }
    }
}
