package cm.ensp.factures.repository;

import cm.ensp.factures.model.Article;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ArticleRepository {
    private static final String COLONNES = "ref_article, designation, nature_article, prix_catalogue_ht, code_unite, code_famille";
    private final JdbcTemplate jdbc;
    public ArticleRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Article> rechercher(String texte) {
        String q = "%" + (texte == null ? "" : texte.trim()) + "%";
        return jdbc.query("SELECT " + COLONNES + " FROM ARTICLE WHERE archive = 0 AND (ref_article LIKE ? OR designation LIKE ?) ORDER BY designation",
                (rs, n) -> lire(rs), q, q);
    }

    public Article trouver(String ref) {
        return jdbc.queryForObject("SELECT " + COLONNES + " FROM ARTICLE WHERE ref_article = ?", (rs, n) -> lire(rs), ref);
    }

    public void creer(Article a) {
        jdbc.update("INSERT INTO ARTICLE(ref_article,designation,nature_article,prix_catalogue_ht,code_unite,code_famille) VALUES(?,?,?,?,?,?)",
                a.refArticle().trim(), a.designation().trim(), a.natureArticle(), a.prixCatalogueHt(), a.codeUnite(), a.codeFamille());
    }

    public void modifier(Article a) {
        jdbc.update("UPDATE ARTICLE SET designation=?, nature_article=?, prix_catalogue_ht=?, code_unite=?, code_famille=? WHERE ref_article=?",
                a.designation().trim(), a.natureArticle(), a.prixCatalogueHt(), a.codeUnite(), a.codeFamille(), a.refArticle());
    }

    public void archiver(String ref) {
        jdbc.update("UPDATE ARTICLE SET archive = 1 WHERE ref_article = ?", ref);
    }

    public List<String> unites() { return jdbc.queryForList("SELECT code_unite FROM UNITE ORDER BY code_unite", String.class); }

    public List<String> familles() { return jdbc.queryForList("SELECT code_famille FROM FAMILLE ORDER BY code_famille", String.class); }

    private static Article lire(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Article(rs.getString(1), rs.getString(2), rs.getString(3), rs.getBigDecimal(4), rs.getString(5), rs.getString(6));
    }
}
