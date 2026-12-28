package cm.ensp.factures;

import cm.ensp.factures.util.MontantEnLettres;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** CT-02 : 14 cas. Remplacer par ceux du cahier des charges s'ils diffèrent. */
class MontantEnLettresTest {
    @ParameterizedTest
    @CsvSource({
            "0, zéro",
            "1, un",
            "21, vingt et un",
            "71, soixante et onze",
            "80, quatre-vingts",
            "81, quatre-vingt-un",
            "91, quatre-vingt-onze",
            "200, deux cents",
            "201, deux cent un",
            "1000, mille",
            "80000, quatre-vingt mille",
            "200000, deux cent mille",
            "1000000, un million",
            "894017, huit cent quatre-vingt-quatorze mille dix-sept"
    })
    void montant(long nombre, String attendu) {
        assertEquals(attendu, MontantEnLettres.convertir(nombre));
    }
}
