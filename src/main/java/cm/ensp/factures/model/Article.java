package cm.ensp.factures.model;

import java.math.BigDecimal;

public record Article(String refArticle, String designation, String natureArticle,
                      BigDecimal prixCatalogueHt, String codeUnite, String codeFamille) {}
