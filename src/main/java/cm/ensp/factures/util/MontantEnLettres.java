package cm.ensp.factures.util;

/** Montant entier en toutes lettres, en français (EF-06). */
public final class MontantEnLettres {
    private static final String[] UNITES = {"zéro", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf",
            "dix", "onze", "douze", "treize", "quatorze", "quinze", "seize", "dix-sept", "dix-huit", "dix-neuf"};
    private static final String[] DIZAINES = {"", "", "vingt", "trente", "quarante", "cinquante", "soixante"};

    private MontantEnLettres() {}

    public static String convertir(long n) {
        if (n < 0 || n > 999_999_999_999L) throw new IllegalArgumentException("Montant hors limites : " + n);
        if (n == 0) return UNITES[0];
        StringBuilder s = new StringBuilder();
        long milliards = n / 1_000_000_000;
        long millions = n / 1_000_000 % 1000;
        int milliers = (int) (n / 1000 % 1000);
        int reste = (int) (n % 1000);
        if (milliards > 0) ajouter(s, centaines((int) milliards, true) + (milliards > 1 ? " milliards" : " milliard"));
        if (millions > 0) ajouter(s, centaines((int) millions, true) + (millions > 1 ? " millions" : " million"));
        // « mille » est invariable et fait perdre le pluriel à « cent » et « quatre-vingt ».
        if (milliers > 0) ajouter(s, milliers == 1 ? "mille" : centaines(milliers, false) + " mille");
        if (reste > 0) ajouter(s, centaines(reste, true));
        return s.toString();
    }

    public static String enFrancsCfa(long n) {
        String lettres = convertir(n);
        String de = n >= 1_000_000 && n % 1_000_000 == 0 ? " de" : "";
        return lettres + de + (n > 1 ? " francs CFA" : " franc CFA");
    }

    private static void ajouter(StringBuilder s, String mot) {
        if (s.length() > 0) s.append(' ');
        s.append(mot);
    }

    private static String centaines(int n, boolean finale) {
        int c = n / 100;
        int r = n % 100;
        if (c == 0) return dizaines(r, finale);
        String tete = c == 1 ? "cent" : UNITES[c] + " cent";
        if (r == 0) return c > 1 && finale ? tete + "s" : tete;
        return tete + " " + dizaines(r, finale);
    }

    private static String dizaines(int n, boolean finale) {
        if (n < 20) return UNITES[n];
        if (n < 70) {
            int u = n % 10;
            String d = DIZAINES[n / 10];
            if (u == 0) return d;
            return u == 1 ? d + " et un" : d + "-" + UNITES[u];
        }
        if (n < 80) return n == 71 ? "soixante et onze" : "soixante-" + UNITES[n - 60];
        if (n == 80) return finale ? "quatre-vingts" : "quatre-vingt";
        return "quatre-vingt-" + UNITES[n - 80];
    }
}
