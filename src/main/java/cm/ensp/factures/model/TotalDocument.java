package cm.ensp.factures.model;

import java.math.BigDecimal;

public record TotalDocument(int idDocument, String numero, String typeDocument, String statut,
                            BigDecimal totalHtBrut, BigDecimal remise, BigDecimal netHt,
                            BigDecimal tauxTva, BigDecimal montantTva, BigDecimal totalTtc) {}
