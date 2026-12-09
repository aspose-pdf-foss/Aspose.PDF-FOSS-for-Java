package org.aspose.pdf.engine.text;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests word gaps and regular letter tracking in TJ arrays. */
class TextExtractorWordGapTest {
    @Test void recognisesWordGapAmongSmallKerningAdjustments() throws Exception {
        assertEquals("Install the", extract("[(I) -2 (n) 1 (s) -2 (t) 0 (a) 0 (l) 0 (l) -268 (t) 0 (h) 0 (e)] TJ"));
    }

    @Test void regularCharacterTrackingDoesNotCreateSpaces() throws Exception {
        assertEquals("ABCDE", extract("[(A) -250 (B) -250 (C) -250 (D) -250 (E)] TJ"));
    }

    @Test void repeatedSmallGapsBetweenWordChunksAreRecognised() throws Exception {
        assertEquals("one two three four", extract("[(one) -198 (two) -198 (three) -198 (four)] TJ"));
    }

    private String extract(String operation) throws Exception {
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            PdfDictionary font = new PdfDictionary();
            font.set("Type", PdfName.of("Font")); font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            PdfDictionary fonts = new PdfDictionary(); fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary(); resources.set("Font", fonts);
            page.getPdfDictionary().set(PdfName.RESOURCES, resources);
            String stream = "BT /F1 12 Tf 1 0 0 1 50 700 Tm " + operation + " ET";
            page.getPdfDictionary().set(PdfName.CONTENTS, new PdfStream(stream.getBytes(StandardCharsets.US_ASCII)));
            doc.save(saved);
        }
        try (Document doc = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            absorber.visit(doc.getPages().get(1));
            return absorber.getTextFragments().get(1).getText();
        }
    }
}
