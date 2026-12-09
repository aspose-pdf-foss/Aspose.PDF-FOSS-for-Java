package org.aspose.pdf.text;

import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextAbsorberLayoutSpacingTest {
    @Test
    void detectedLineBreakSurvivesEmptyLeadingFragment() {
        MarkupParagraph paragraph = new MarkupParagraph();
        paragraph.addLine(java.util.Arrays.asList(new TextFragment("first")));
        paragraph.addLine(java.util.Arrays.asList(new TextFragment(""), new TextFragment("second")));
        assertEquals("first" + System.lineSeparator() + "second", paragraph.getText());
    }

    @Test
    void paragraphAbsorberKeepsOrdinaryLeadingAndBlankLineBoundaries() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            PdfDictionary font = new PdfDictionary();
            font.set("Type", PdfName.of("Font"));
            font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            PdfDictionary fonts = new PdfDictionary(); fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary(); resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            String content = "BT /F1 13 Tf 1 0 0 1 72 700 Tm (Heading) Tj "
                    + "/F1 12 Tf 1 0 0 1 72 685.4 Tm (First line contains a longer passage of text.) Tj "
                    + "1 0 0 1 72 670.8 Tm (Second line continues the same long passage.) Tj "
                    + "1 0 0 1 72 655.3 Tm ( ) Tj "
                    + "1 0 0 1 72 641.4 Tm (Third line starts another longer paragraph.) Tj "
                    + "1 0 0 1 72 626.8 Tm (Fourth line continues this second paragraph.) Tj ET";
            page.appendToContentStream(content.getBytes(StandardCharsets.US_ASCII));
            ParagraphAbsorber absorber = new ParagraphAbsorber();
            absorber.visit(page);
            java.util.List<MarkupParagraph> paragraphs = new java.util.ArrayList<>();
            for (PageMarkup markup : absorber.getPageMarkups())
                for (MarkupSection section : markup.getSections()) paragraphs.addAll(section.getParagraphs());
            assertEquals(3, paragraphs.size());
            assertEquals("Heading", paragraphs.get(0).getText());
            assertEquals("First line contains a longer passage of text." + System.lineSeparator()
                    + "Second line continues the same long passage.", paragraphs.get(1).getText());
            assertEquals("Third line starts another longer paragraph." + System.lineSeparator()
                    + "Fourth line continues this second paragraph.", paragraphs.get(2).getText());
        }
    }

    @Test
    void preservesLongRepeatedRunsInRealContentStreams() throws Exception {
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
            page.appendToContentStream(("BT /F1 10 Tf 10 700 Td "
                    + "(CXXXXXXXX XXXXXASSYXXXXXXXX) Tj ET").getBytes(StandardCharsets.US_ASCII));
            for (TextExtractionOptions.TextFormattingMode mode : new TextExtractionOptions.TextFormattingMode[] {
                    TextExtractionOptions.TextFormattingMode.Raw, TextExtractionOptions.TextFormattingMode.Pure}) {
                TextAbsorber absorber = new TextAbsorber(new TextExtractionOptions(mode));
                absorber.visit(page);
                assertTrue(absorber.getText().contains("CXXXXXXXX"), absorber.getText());
                assertTrue(absorber.getText().contains("XXXXXASSYXXXXXXXX"), absorber.getText());
            }
        }
    }

    @Test
    void pureModePreservesLargePositionedColumnGap() throws Exception {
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
            page.appendToContentStream(("BT /F1 10 Tf 10 700 Td (left) Tj "
                    + "1 0 0 1 410 700 Tm (right) Tj ET").getBytes(StandardCharsets.US_ASCII));
            TextAbsorber absorber = new TextAbsorber();
            absorber.visit(page);
            String text = absorber.getText();
            assertTrue(text.indexOf("right") - (text.indexOf("left") + 4) > 40, text);
        }
    }
}
