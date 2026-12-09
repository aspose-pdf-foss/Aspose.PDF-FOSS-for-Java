package org.aspose.pdf.engine.font;

import org.aspose.pdf.engine.pdfobjects.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class Type1EncodedWidthsTest {
    @Test
    void standardFontWidthFollowsGlyphNameInEncoding() throws Exception {
        PdfDictionary font = new PdfDictionary();
        font.set("Subtype", PdfName.of("Type1"));
        font.set("BaseFont", PdfName.of("Helvetica"));
        font.set("Encoding", PdfName.of("MacRomanEncoding"));
        Type1Font actual = new Type1Font(font, null);
        assertEquals("\u2013", actual.decode(new byte[]{(byte) 208}));
        assertEquals(556, actual.getWidth(208));
        assertEquals(667, actual.getWidth('A'));
    }

    @Test
    void explicitWidthsOverrideEncodedStandardMetrics() throws Exception {
        PdfDictionary font = new PdfDictionary();
        font.set("Subtype", PdfName.of("Type1"));
        font.set("BaseFont", PdfName.of("Helvetica"));
        font.set("Encoding", PdfName.of("MacRomanEncoding"));
        font.setInt("FirstChar", 208);
        PdfArray widths = new PdfArray(); widths.add(PdfInteger.valueOf(700));
        font.set("Widths", widths);
        assertEquals(700, new Type1Font(font, null).getWidth(208));
    }
}
