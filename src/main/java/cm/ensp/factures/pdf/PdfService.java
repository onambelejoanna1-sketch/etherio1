package cm.ensp.factures.pdf;

import cm.ensp.factures.model.TotalDocument;
import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;

@Service
public class PdfService {
    public byte[] document(TotalDocument d) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document();
            PdfWriter.getInstance(document, out);
            document.open();
            document.add(new Paragraph("Etherio — " + value(d.numero()), new Font(Font.HELVETICA, 18, Font.BOLD)));
            document.add(new Paragraph("Type : " + value(d.typeDocument()) + " | Statut : " + value(d.statut())));
            PdfPTable table = new PdfPTable(2);
            add(table, "Total HT brut", d.totalHtBrut());
            add(table, "Remise", d.remise());
            add(table, "Net HT", d.netHt());
            add(table, "TVA", d.montantTva());
            add(table, "Total TTC", d.totalTtc());
            document.add(table);
            document.add(new Paragraph("Document pédagogique Etherio."));
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Impossible de générer le PDF", e);
        }
    }

    private void add(PdfPTable table, String label, Object value) {
        table.addCell(new Phrase(label));
        table.addCell(new Phrase(String.valueOf(value) + " FCFA"));
    }

    private String value(Object value) { return value == null ? "Brouillon" : value.toString(); }
}
