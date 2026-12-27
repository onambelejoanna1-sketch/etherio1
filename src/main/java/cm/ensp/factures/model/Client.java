package cm.ensp.factures.model;

public record Client(String codeClient, String typeClient, String nomClient,
                     String niuClient, String telephone, String email, boolean archive) {}
