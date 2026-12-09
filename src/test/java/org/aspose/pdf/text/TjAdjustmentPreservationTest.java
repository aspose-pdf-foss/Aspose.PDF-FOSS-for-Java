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

class TjAdjustmentPreservationTest {

    @Test
    void positioningWithinOneTextShowingOperatorRemainsOneFragment() throws Exception {
        assertSingleFragment("[(le) 0 (ft) -23000 (right)]", 0, "left right");
        assertSingleFragment("[(one) 500 (two)]", 0, "onetwo");
        assertSingleFragment("[(1I) 492.5 (t) 447.4 (e) 480.3 (m)]", 0.4746, "1Item");
    }

    @Test
    void largeReverseColumnMovesRetainSearchableBoundaries() throws Exception {
        assertFragments("[(1293.3) 7000 (335) 8000 (163.1)]", 0, "1293.3", "335", "163.1");
    }

    private void assertSingleFragment(String array, double tracking, String expected) throws Exception {
        assertFragments(array, tracking, expected);
    }

    private void assertFragments(String array, double tracking, String... expected) throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            PdfDictionary font = new PdfDictionary();
            font.set("Type", PdfName.of("Font"));
            font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream(("BT /F1 10 Tf " + tracking + " Tc 40 700 Td " + array + " TJ ET")
                    .getBytes(StandardCharsets.US_ASCII));
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            page.accept(absorber);
            assertEquals(expected.length, absorber.getTextFragments().size());
            for (int i = 0; i < expected.length; i++) {
                assertEquals(expected[i], absorber.getTextFragments().get(i + 1).getText().trim());
            }
        }
    }

    @Test
    void replacementKeepsUnrelatedPositionAdjustments() throws Exception {
        byte[] source;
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
            page.appendToContentStream("BT /F1 12 Tf 72 700 Td [(iii) -5000 (bar)] TJ ET"
                    .getBytes(StandardCharsets.US_ASCII));
            document.save(output);
            source = output.toByteArray();
        }

        double originalX;
        byte[] updated;
        try (Document document = new Document(new ByteArrayInputStream(source));
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Page page = document.getPages().get(1);
            TextFragmentAbsorber tail = new TextFragmentAbsorber("bar");
            page.accept(tail);
            assertEquals(1, tail.getTextFragments().size());
            originalX = tail.getTextFragments().get(1).getPosition().getXIndent();

            TextFragmentAbsorber first = new TextFragmentAbsorber("iii");
            page.accept(first);
            assertEquals(1, first.getTextFragments().size());
            first.getTextFragments().get(1).setText("lll");
            document.save(output);
            updated = output.toByteArray();
        }

        try (Document document = new Document(new ByteArrayInputStream(updated))) {
            Page page = document.getPages().get(1);
            TextFragmentAbsorber tail = new TextFragmentAbsorber("bar");
            page.accept(tail);
            assertEquals(1, tail.getTextFragments().size());
            assertEquals(originalX, tail.getTextFragments().get(1).getPosition().getXIndent(), 0.05);

            TextFragmentAbsorber first = new TextFragmentAbsorber("lll");
            page.accept(first);
            assertEquals(1, first.getTextFragments().size());
        }
    }
}
