package org.aspose.pdf.facades;

import org.aspose.pdf.Document;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PdfFileInfoVersionTest {
    @Test
    void reportsVersionOfBoundDocument() throws Exception {
        try (PdfFileInfo info = new PdfFileInfo(); Document document = new Document()) {
            assertNull(info.getPdfVersion());
            info.bindPdf(document);
            assertEquals(document.getVersion(), info.getPdfVersion());
        }
    }
}
