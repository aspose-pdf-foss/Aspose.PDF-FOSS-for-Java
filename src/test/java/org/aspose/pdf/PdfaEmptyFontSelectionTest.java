package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.operators.SelectFont;
import org.aspose.pdf.text.TextAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfaEmptyFontSelectionTest {
    private static byte[] sourceDocument() throws Exception {
        return sourceDocument(false);
    }

    private static byte[] sourceDocument(boolean emptyNameDefined) throws Exception {
        try (Document document = new Document(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Page page = document.getPages().add();
            PdfDictionary font = new PdfDictionary();
            font.set("Type", PdfName.of("Font"));
            font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            if (emptyNameDefined) {
                fonts.set("", font);
            }
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream("BT / -1 Tf ET BT /F1 12 Tf 72 700 Td (Preserved) Tj ET"
                    .getBytes(StandardCharsets.US_ASCII));
            document.save(output);
            return output.toByteArray();
        }
    }

    @Test
    void conversionDeletesMalformedFontSelectionAndPreservesValidText() throws Exception {
        byte[] converted;
        try (Document document = new Document(new ByteArrayInputStream(sourceDocument()));
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.convert(new PdfFormatConversionOptions(PdfFormat.PDF_A_2U, ConvertErrorAction.Delete));
            document.save(output);
            converted = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(converted))) {
            Page page = document.getPages().get(1);
            int validSelections = 0;
            for (Operator operator : page.getContents()) {
                if (operator instanceof SelectFont) {
                    String name = ((SelectFont) operator).getFontName();
                    assertFalse(name == null || name.isEmpty());
                    if ("F1".equals(name)) validSelections++;
                }
            }
            assertEquals(1, validSelections);
            TextAbsorber absorber = new TextAbsorber();
            page.accept(absorber);
            assertTrue(absorber.getText().contains("Preserved"));
        }
    }

    @Test
    void conversionWithoutDeletionLeavesMalformedSelection() throws Exception {
        byte[] converted;
        try (Document document = new Document(new ByteArrayInputStream(sourceDocument()));
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.convert(new PdfFormatConversionOptions(PdfFormat.PDF_A_2U, ConvertErrorAction.None));
            document.save(output);
            converted = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(converted))) {
            boolean foundEmpty = false;
            for (Operator operator : document.getPages().get(1).getContents()) {
                if (operator instanceof SelectFont && ((SelectFont) operator).getFontName().isEmpty()) {
                    foundEmpty = true;
                }
            }
            assertTrue(foundEmpty);
        }
    }

    @Test
    void conversionWithDeleteAliasRemovesMalformedSelection() throws Exception {
        byte[] converted;
        try (Document document = new Document(new ByteArrayInputStream(sourceDocument()));
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.convert(new PdfFormatConversionOptions(PdfFormat.PDF_A_2U, ConvertErrorAction.Delcete));
            document.save(output);
            converted = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(converted))) {
            for (Operator operator : document.getPages().get(1).getContents()) {
                if (operator instanceof SelectFont) {
                    assertFalse(((SelectFont) operator).getFontName().isEmpty());
                }
            }
        }
    }

    @Test
    void conversionKeepsEmptyNameWhenItIsAnExistingFontResource() throws Exception {
        byte[] converted;
        try (Document document = new Document(new ByteArrayInputStream(sourceDocument(true)));
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.convert(new PdfFormatConversionOptions(PdfFormat.PDF_A_2U, ConvertErrorAction.Delete));
            document.save(output);
            converted = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(converted))) {
            boolean foundEmpty = false;
            for (Operator operator : document.getPages().get(1).getContents()) {
                if (operator instanceof SelectFont && ((SelectFont) operator).getFontName().isEmpty()) {
                    foundEmpty = true;
                }
            }
            assertTrue(foundEmpty);
        }
    }
}
