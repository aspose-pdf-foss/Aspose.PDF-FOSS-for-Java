package org.aspose.pdf.engine.font;

import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.*;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class UndefinedSimpleFontCodeTest {
    @Test
    void isolatedUndefinedControlIsIgnoredButExplicitMappingsRemainSearchable() throws Exception {
        assertExtracted(null, "A", 1);
        String cmap = "1 beginbfchar\n<09> <0058>\nendbfchar";
        assertExtracted(cmap, "X", 2);
    }

    @Test
    void skippedCodeInsideArrayDoesNotExposeMisalignedCharacterOffsets() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            PdfDictionary font = new PdfDictionary();
            font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            font.set("Encoding", PdfName.of("WinAnsiEncoding"));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream("BT /F1 12 Tf 40 700 Td [(A) (\\011) (B)] TJ ET"
                    .getBytes(StandardCharsets.US_ASCII));
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            page.accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            assertEquals("AB", absorber.getTextFragments().get(1).getText());
            assertNull(absorber.getTextFragments().get(1).getCharXPositions());
        }
    }

    private void assertExtracted(String cmap, String expectedFirst, int count) throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            PdfDictionary font = new PdfDictionary();
            font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            font.set("Encoding", PdfName.of("WinAnsiEncoding"));
            if (cmap != null) font.set("ToUnicode", new PdfStream(cmap.getBytes(StandardCharsets.US_ASCII)));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream("BT /F1 12 Tf 40 700 Td (\\011) Tj (A) Tj ET"
                    .getBytes(StandardCharsets.US_ASCII));
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            page.accept(absorber);
            assertEquals(count, absorber.getTextFragments().size());
            assertEquals(expectedFirst, absorber.getTextFragments().get(1).getText());
        }
    }
}
