package org.aspose.pdf.text;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class TextFontPartialReplacementTest {
    @Test
    void changingTextAndEmbeddedFontKeepsNeighborAtItsOriginalPosition() throws Exception {
        checkTextAndFontReplacement(true);
        checkTextAndFontReplacement(false);
    }

    private void checkTextAndFontReplacement(boolean embed) throws Exception {
        Font verdana = FontRepository.findFont("Verdana");
        org.junit.jupiter.api.Assumptions.assumeTrue(verdana.hasGlyphs("LONGER"));
        byte[] source;
        try (Document document = new Document(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Page page = document.getPages().add();
            org.aspose.pdf.engine.pdfobjects.PdfDictionary font = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            font.set("Type", org.aspose.pdf.engine.pdfobjects.PdfName.of("Font"));
            font.set("Subtype", org.aspose.pdf.engine.pdfobjects.PdfName.of("Type1"));
            font.set("BaseFont", org.aspose.pdf.engine.pdfobjects.PdfName.of("Courier"));
            font.set("Encoding", org.aspose.pdf.engine.pdfobjects.PdfName.of("WinAnsiEncoding"));
            org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            fonts.set("F1", font);
            org.aspose.pdf.engine.pdfobjects.PdfDictionary resources = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream("BT /F1 12 Tf 72 700 Td [(AA ) -100 (B) 50 (B) -70] TJ /F1 12 Tf ( CC) Tj ET"
                    .getBytes(StandardCharsets.US_ASCII));
            document.save(out);
            source = out.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            Page page = document.getPages().get(1);
            TextFragmentAbsorber after = new TextFragmentAbsorber("CC"); after.visit(page);
            double originalX = after.getTextFragments().get(1).getPosition().getXIndent();
            TextFragmentAbsorber target = new TextFragmentAbsorber("BB"); target.visit(page);
            TextFragment fragment = target.getTextFragments().get(1);
            fragment.setText("LONGER");
            fragment.getTextState().setFont(verdana);
            fragment.getTextState().setFontSize(18);
            fragment.getTextState().setFontSize(22);
            if (!embed) verdana.setEmbedded(false);
            TextFragmentAbsorber inMemory = new TextFragmentAbsorber("LONGER"); inMemory.visit(page);
            assertEquals(22, inMemory.getTextFragments().get(1).getTextState().getFontSize(), 0.01);
            after = new TextFragmentAbsorber("CC"); after.visit(page);
            assertEquals(originalX, after.getTextFragments().get(1).getPosition().getXIndent(), 0.02);
            ByteArrayOutputStream out = new ByteArrayOutputStream(); document.save(out);
            try (Document reopened = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                Page result = reopened.getPages().get(1);
                target = new TextFragmentAbsorber("LONGER"); target.visit(result);
                assertEquals(1, target.getTextFragments().size());
                assertEquals("Verdana", target.getTextFragments().get(1).getTextState().getFont().getName());
                assertEquals(22, target.getTextFragments().get(1).getTextState().getFontSize(), 0.01);
                after = new TextFragmentAbsorber("CC"); after.visit(result);
                assertEquals(1, after.getTextFragments().size());
                assertEquals(originalX, after.getTextFragments().get(1).getPosition().getXIndent(), 0.02);
                TextFragmentAbsorber prefix = new TextFragmentAbsorber("AA"); prefix.visit(result);
                assertEquals(1, prefix.getTextFragments().size());
            }
            fragment.setText("NEXT");
            ByteArrayOutputStream second = new ByteArrayOutputStream(); document.save(second);
            try (Document reopened = new Document(new ByteArrayInputStream(second.toByteArray()))) {
                TextFragmentAbsorber changed = new TextFragmentAbsorber("NEXT"); changed.visit(reopened.getPages().get(1));
                assertEquals(1, changed.getTextFragments().size());
                after = new TextFragmentAbsorber("CC"); after.visit(reopened.getPages().get(1));
                assertEquals(originalX, after.getTextFragments().get(1).getPosition().getXIndent(), 0.02);
            }
        }
    }
    @Test
    void changingFontOfSubstringKeepsAdjacentTextAndPositioning() throws Exception {
        byte[] source;
        try (Document document = new Document(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Page page = document.getPages().add();
            org.aspose.pdf.engine.pdfobjects.PdfDictionary font = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            font.set("Type", org.aspose.pdf.engine.pdfobjects.PdfName.of("Font"));
            font.set("Subtype", org.aspose.pdf.engine.pdfobjects.PdfName.of("Type1"));
            font.set("BaseFont", org.aspose.pdf.engine.pdfobjects.PdfName.of("Courier"));
            font.set("Encoding", org.aspose.pdf.engine.pdfobjects.PdfName.of("WinAnsiEncoding"));
            org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            fonts.set("F1", font);
            org.aspose.pdf.engine.pdfobjects.PdfDictionary resources = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream("BT /F1 12 Tf 72 700 Td [(AA ) -100 (B) 50 (B) -70] TJ /F1 12 Tf ( CC) Tj ET"
                    .getBytes(StandardCharsets.US_ASCII));
            document.save(out);
            source = out.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            Page page = document.getPages().get(1);
            TextFragmentAbsorber after = new TextFragmentAbsorber("CC");
            after.visit(page);
            double originalX = after.getTextFragments().get(1).getPosition().getXIndent();
            TextFragmentAbsorber target = new TextFragmentAbsorber("BB");
            target.visit(page);
            assertEquals(1, target.getTextFragments().size());
            target.getTextFragments().get(1).getTextState().setFont(FontRepository.findFont("Helvetica"));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            try (Document reopened = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                Page result = reopened.getPages().get(1);
                TextFragmentAbsorber prefix = new TextFragmentAbsorber("AA"); prefix.visit(result);
                assertEquals(1, prefix.getTextFragments().size());
                assertEquals("Courier", prefix.getTextFragments().get(1).getTextState().getFont().getName());
                target = new TextFragmentAbsorber("BB"); target.visit(result);
                assertEquals(1, target.getTextFragments().size());
                assertEquals("Helvetica", target.getTextFragments().get(1).getTextState().getFont().getName());
                after = new TextFragmentAbsorber("CC"); after.visit(result);
                assertEquals(1, after.getTextFragments().size());
                assertEquals("Courier", after.getTextFragments().get(1).getTextState().getFont().getName());
                // Courier B=600, Helvetica B=667; original TJ has 50 units
                // of kerning inside BB, which no longer applies to Helvetica.
                assertEquals(originalX + (2 * (667 - 600) + 50) * 12.0 / 1000.0,
                        after.getTextFragments().get(1).getPosition().getXIndent(), 0.02);
            }
        }
    }
}
