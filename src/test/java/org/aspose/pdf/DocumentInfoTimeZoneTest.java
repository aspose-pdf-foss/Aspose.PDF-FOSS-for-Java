package org.aspose.pdf;

import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DocumentInfoTimeZoneTest {
    @Test
    void readsSignedAndFractionalModificationOffsets() {
        PdfDictionary dictionary = new PdfDictionary();
        DocumentInfo info = new DocumentInfo(dictionary);
        dictionary.setString("ModDate", "D:20110401190739+04'30'");
        assertEquals(270 * 60000, info.getModTimeZone());
        dictionary.setString("ModDate", "D:20080220105346-07'00'");
        assertEquals(-7 * 3600000, info.getModTimeZone());
    }

    @Test
    void preservesAnOffsetSetBeforeTheDate() {
        DocumentInfo info = new DocumentInfo(new PdfDictionary());
        info.setModTimeZone(-330 * 60000.0);
        info.setModDate(new java.util.Date(0));
        assertTrue(info.getPdfDictionary().getString("ModDate").endsWith("-05'30'"));
        assertEquals(-330 * 60000, info.getModTimeZone());
    }
}
