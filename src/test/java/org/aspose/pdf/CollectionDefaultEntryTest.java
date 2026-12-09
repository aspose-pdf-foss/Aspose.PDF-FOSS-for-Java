package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CollectionDefaultEntryTest {
    @Test
    void accessingExistingCollectionPreservesItsDictionary() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            document.getPages().add();
            PdfDictionary portfolio = new PdfDictionary();
            portfolio.setString("D", "example.pdf");
            portfolio.setString("Custom", "preserved");
            document.getCatalog().set("Collection", portfolio);
            document.save(out);
        }
        try (Document document = new Document(new ByteArrayInputStream(out.toByteArray()))) {
            assertEquals("example.pdf", document.getCollection().getDefaultEntry());
            PdfDictionary portfolio = (PdfDictionary) document.getCatalog().get("Collection");
            assertEquals("preserved", portfolio.getString("Custom"));
        }
    }
}
