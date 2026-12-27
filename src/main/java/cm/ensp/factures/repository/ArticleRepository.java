package cm.ensp.factures.repository;

import cm.ensp.factures.model.Article;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ArticleRepository {
    private final JdbcTemplate jdbc;
    public ArticleRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Article> rechercher(String texte) {
        String q = "%" + (texte == null ? "" : texte.trim()) + "%";
        return jdbc.query("""
                SELECT ref_article, designation, nature_article, prix_catalogue_ht, code_unite, code_famille
                FROM ARTICLE WHERE ref_article LIKE ? OR designation LIKE ? ORDER BY designation""",
                (rs, n) -> new Article(rs.getString(1), rs.getString(2), rs.getString(3), rs.getBigDecimal(4), rs.getString(5), rs.getString(6)), q, q);
    }
}
