package org.aspose.pdf.text;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfFloat;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class UnnamedType3FontTest {
    @Test
    void unnamedFontsKeepDistinctNamesWhenReused() throws Exception {
        byte[] bytes;
        try (Document document = new Document(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Page page = document.getPages().add();
            PdfDictionary fonts = new PdfDictionary();
            for (String name : new String[]{"A", "B", "C"}) {
                PdfDictionary font = new PdfDictionary();
                font.set("Type", PdfName.of("Font"));
                font.set("Subtype", PdfName.of("Type3"));
                font.set("Encoding", PdfName.of("WinAnsiEncoding"));
                PdfArray matrix = new PdfArray();
                for (double value : new double[]{0.001, 0, 0, 0.001, 0, 0}) {
                    matrix.add(new PdfFloat(value));
                }
                font.set("FontMatrix", matrix);
                PdfArray bbox = new PdfArray();
                for (int value : new int[]{0, 0, 500, 700}) {
                    bbox.add(PdfInteger.valueOf(value));
                }
                font.set("FontBBox", bbox);
                font.set("FirstChar", PdfInteger.valueOf(32));
                font.set("LastChar", PdfInteger.valueOf(126));
                PdfArray widths = new PdfArray();
                for (int code = 32; code <= 126; code++) {
                    widths.add(PdfInteger.valueOf(500));
                }
                font.set("Widths", widths);
                PdfDictionary charProcs = new PdfDictionary();
                for (String glyph : new String[]{".notdef", "f", "i", "r", "s", "t", "e", "c",
                        "o", "n", "d", "a", "g", "m"}) {
                    charProcs.set(glyph, new PdfStream("500 0 d0\n".getBytes(StandardCharsets.US_ASCII)));
                }
                font.set("CharProcs", charProcs);
                if ("C".equals(name)) {
                    font.set("BaseFont", PdfName.of("NamedType3"));
                }
                fonts.set(name, font);
            }
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream(("BT 1 0 0 1 100 700 Tm /A 12 Tf (first) Tj "
                    + "/B 12 Tf (second) Tj /A 12 Tf (again) Tj /C 12 Tf (named) Tj ET")
                    .getBytes(StandardCharsets.US_ASCII));
            document.save(output);
            bytes = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(bytes))) {
            for (String[] expected : new String[][]{
                    {"first", "T3Font_0"}, {"second", "T3Font_1"}, {"again", "T3Font_0"},
                    {"named", "NamedType3"}}) {
                TextFragmentAbsorber absorber = new TextFragmentAbsorber(expected[0]);
                document.getPages().get(1).accept(absorber);
                assertEquals(expected[1], absorber.getTextFragments().get(1).getTextState().getFont().getName());
            }
        }
    }
}
