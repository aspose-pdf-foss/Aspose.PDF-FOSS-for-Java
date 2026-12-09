package org.aspose.pdf.text;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TjWordSpaceInferenceTest {
    private static String extract(String content) throws Exception {
        byte[] bytes;
        try (Document document = new Document(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Page page = document.getPages().add();
            PdfDictionary font = new PdfDictionary();
            font.set("Type", PdfName.of("Font"));
            font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            font.set("Encoding", PdfName.of("WinAnsiEncoding"));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream(("BT /F1 12 Tf 72 700 Td " + content + " ET")
                    .getBytes(StandardCharsets.US_ASCII));
            document.save(output);
            bytes = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(bytes))) {
            TextAbsorber absorber = new TextAbsorber(
                    new TextExtractionOptions(TextExtractionOptions.TextFormattingMode.Raw));
            document.getPages().get(1).accept(absorber);
            return absorber.getText();
        }
    }

    @Test
    void repeatedInterwordAdjustmentsInferSpaces() throws Exception {
        assertEquals("Advies van het voorstel",
                extract("[(Advies) -280 (van) -280 (het) -280 (voorstel)] TJ"));
    }

    @Test
    void isolatedKerningInsideWordIsPreserved() throws Exception {
        assertEquals("Hello", extract("[(Hel) -240 (lo)] TJ"));
    }
}
