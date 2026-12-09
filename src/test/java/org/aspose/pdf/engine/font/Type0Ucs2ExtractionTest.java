package org.aspose.pdf.engine.font;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.text.TextAbsorber;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests predefined UCS-2 CMaps and extraction from form XObjects. */
class Type0Ucs2ExtractionTest {
    private static PdfDictionary font(String encoding) {
        PdfDictionary font = new PdfDictionary();
        font.set(PdfName.of("Type"), PdfName.of("Font"));
        font.set(PdfName.of("Subtype"), PdfName.of("Type0"));
        font.set(PdfName.of("BaseFont"), PdfName.of("SimSun"));
        font.set(PdfName.of("Encoding"), PdfName.of(encoding));
        PdfDictionary descendant = new PdfDictionary();
        descendant.set(PdfName.of("Subtype"), PdfName.of("CIDFontType2"));
        PdfArray descendants = new PdfArray();
        descendants.add(descendant);
        font.set(PdfName.of("DescendantFonts"), descendants);
        return font;
    }

    @Test
    void predefinedUcs2DecodesUnicodeAndMalformedTail() throws Exception {
        Type0Font font = new Type0Font(font("UniGB-UCS2-H"), null);
        byte[] source = {0x66, (byte) 0xf4, 0x59, 0x1a, 0x20, (byte) 0xff, 0x1a};
        assertEquals("\u66f4\u591a \uff1a", font.decode(source));
        assertEquals("\u66f4\ufffd", font.decode(new byte[]{0x66, (byte) 0xf4, 0x11}));
        assertEquals("\u66f4\u591a", new Type0Font(font("UniJIS-UCS2-HW-V"), null)
                .decode(new byte[]{0x66, (byte) 0xf4, 0x59, 0x1a}));
    }

    @Test
    void toUnicodeOverridesPredefinedUcs2Code() throws Exception {
        PdfDictionary dictionary = font("UniGB-UCS2-H");
        dictionary.set(PdfName.of("ToUnicode"), new PdfStream(
                "1 beginbfchar\n<66F4> <0041>\nendbfchar".getBytes(StandardCharsets.US_ASCII)));
        assertEquals("A\u591a", new Type0Font(dictionary, null)
                .decode(new byte[]{0x66, (byte) 0xf4, 0x59, 0x1a}));
    }

    @Test
    void predefinedUniGbWidthUsesMappedCid() throws Exception {
        PdfDictionary dictionary = font("UniGB-UCS2-H");
        PdfDictionary descendant = dictionary.getArray("DescendantFonts").getDictionary(0);
        PdfArray widths = new PdfArray();
        widths.add(PdfInteger.valueOf(1783));
        PdfArray values = new PdfArray();
        values.add(PdfInteger.valueOf(735));
        widths.add(values);
        descendant.set(PdfName.of("W"), widths);
        Type0Font font = new Type0Font(dictionary, null);
        assertEquals(735, font.getWidth(0x66f4));
        assertEquals(1000, font.getWidth(0x66f5));
    }

    @Test
    void koreanEucUsesMixedLengthCodesAndMappedCidWidths() throws Exception {
        PdfDictionary dictionary = font("KSC-EUC-H");
        PdfDictionary descendant = dictionary.getArray("DescendantFonts").getDictionary(0);
        PdfArray widths = new PdfArray();
        widths.add(PdfInteger.valueOf(8127)); // ASCII A
        PdfArray asciiWidth = new PdfArray(); asciiWidth.add(PdfInteger.valueOf(500));
        widths.add(asciiWidth);
        widths.add(PdfInteger.valueOf(1086)); // EUC-KR B0A1 = 가
        PdfArray koreanWidth = new PdfArray(); koreanWidth.add(PdfInteger.valueOf(900));
        widths.add(koreanWidth);
        descendant.set("W", widths);
        Type0Font font = new Type0Font(dictionary, null);
        byte[] source = {65, (byte) 0xb0, (byte) 0xa1, 66};
        assertEquals("A가B", font.decode(source));
        assertEquals(1, font.getCharacterCodeLength(source, 0));
        assertEquals(2, font.getCharacterCodeLength(source, 1));
        assertEquals(500, font.getWidth(65));
        assertEquals(900, font.getWidth(0xb0a1));
    }

    @Test
    void koreanEucExtractsMixedAsciiAndHangul() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font("KSC-EUC-H"));
            page.getResources().getPdfDictionary().set("Font", fonts);
            page.appendToContentStream("BT /F1 14 Tf 10 20 Td <41B0A142> Tj ET"
                    .getBytes(StandardCharsets.US_ASCII));
            TextAbsorber absorber = new TextAbsorber();
            absorber.visit(page);
            assertTrue(absorber.getText().contains("A가B"), absorber.getText());
        }
    }

    @Test
    void extractUcs2FromSavedForm() throws Exception {
        byte[] pdf;
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            PdfDictionary fonts = new PdfDictionary();
            fonts.set(PdfName.of("F1"), font("UniGB-UCS2-H"));
            PdfDictionary resources = new PdfDictionary();
            resources.set(PdfName.of("Font"), fonts);
            PdfStream form = new PdfStream("BT /F1 14 Tf 10 20 Td [<66F4591A20FF1A>] TJ ET"
                    .getBytes(StandardCharsets.US_ASCII));
            form.set(PdfName.of("Subtype"), PdfName.of("Form"));
            form.set(PdfName.of("BBox"), new org.aspose.pdf.Rectangle(0, 0, 200, 100).toPdfArray());
            form.set(PdfName.of("Resources"), resources);
            PdfDictionary objects = new PdfDictionary();
            objects.set(PdfName.of("Fm1"), form);
            PdfDictionary pageResources = new PdfDictionary();
            pageResources.set(PdfName.of("XObject"), objects);
            page.getPdfDictionary().set(PdfName.of("Resources"), pageResources);
            page.appendToContentStream("/Fm1 Do".getBytes(StandardCharsets.US_ASCII));
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            pdf = output.toByteArray();
        }
        try (Document reopened = new Document(new ByteArrayInputStream(pdf))) {
            TextAbsorber absorber = new TextAbsorber();
            absorber.visit(reopened.getPages().get(1));
            assertTrue(absorber.getText().contains("\u66f4\u591a \uff1a"), absorber.getText());
        }
    }
}
