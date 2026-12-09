package org.aspose.pdf.text;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SharedFormDocumentVisitTest {
    @Test
    void documentVisitProcessesSharedFormOnceButPageVisitsRemainIndependent() throws Exception {
        byte[] source;
        try (Document document = new Document(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfDictionary font = new PdfDictionary();
            font.set("Type", PdfName.of("Font"));
            font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            PdfStream form = new PdfStream();
            form.set("Type", PdfName.of("XObject"));
            form.set("Subtype", PdfName.of("Form"));
            PdfArray bounds = new PdfArray();
            for (int n : new int[]{0, 0, 200, 30}) bounds.add(PdfInteger.valueOf(n));
            form.set("BBox", bounds);
            form.set("Resources", resources);
            form.setDecodedData("BT /F1 12 Tf (Shared header) Tj ET".getBytes(StandardCharsets.US_ASCII));
            PdfBase reference = document.registerImportedObject(form);
            for (int i = 0; i < 3; i++) {
                Page page = document.getPages().add();
                PdfDictionary xobjects = new PdfDictionary();
                xobjects.set("Fm", reference);
                PdfDictionary pageResources = new PdfDictionary();
                pageResources.set("Font", fonts);
                pageResources.set("XObject", xobjects);
                page.getPdfDictionary().set("Resources", pageResources);
                page.appendToContentStream(("q 1 0 0 1 " + (40 + i * 20)
                        + " 700 cm /Fm Do Q BT /F1 12 Tf 40 600 Td (Page " + (i + 1) + ") Tj ET")
                        .getBytes(StandardCharsets.US_ASCII));
            }
            document.save(out);
            source = out.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber all = new TextFragmentAbsorber();
            all.visit(document);
            assertEquals(4, all.getTextFragments().size());
            for (int i = 1; i <= 3; i++) {
                TextFragmentAbsorber page = new TextFragmentAbsorber();
                page.visit(document.getPages().get(i));
                assertEquals(2, page.getTextFragments().size());
            }
        }
    }
}
