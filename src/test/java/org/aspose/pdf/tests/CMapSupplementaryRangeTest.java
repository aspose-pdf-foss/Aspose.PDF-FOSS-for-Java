package org.aspose.pdf.tests;

import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.engine.font.cmap.CMapParser;
import org.aspose.pdf.engine.font.cmap.ToUnicodeCMap;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.engine.text.TextExtractor;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CMapSupplementaryRangeTest {
    @Test
    void supplementaryAndMultiCharacterDestinations() throws Exception {
        String input = "2 beginbfrange\n<16> <18> <D835DC34>\n<20> <21> <00660069>\nendbfrange";
        ToUnicodeCMap map = CMapParser.parseToUnicode(input.getBytes(StandardCharsets.US_ASCII));
        assertEquals("\uD835\uDC34", map.lookup(0x16));
        assertEquals("\uD835\uDC35", map.lookup(0x17));
        assertEquals("\uD835\uDC36", map.lookup(0x18));
        assertEquals("fi", map.lookup(0x20));
        assertEquals("fj", map.lookup(0x21));
    }

    @Test
    void invalidDestinationDoesNotConsumeFollowingRange() throws Exception {
        String input = "2 beginbfrange\n<10> <11> <ZZZZ>\n<20> <21> <0061>\nendbfrange";
        ToUnicodeCMap map = CMapParser.parseToUnicode(input.getBytes(StandardCharsets.US_ASCII));
        assertNull(map.lookup(0x10));
        assertEquals("a", map.lookup(0x20));
        assertEquals("b", map.lookup(0x21));
    }

    @Test
    void pageTextUsesSupplementaryRange() throws Exception {
        PdfDictionary font = new PdfDictionary();
        font.set(PdfName.TYPE, PdfName.of("Font"));
        font.set(PdfName.of("Subtype"), PdfName.of("Type1"));
        font.set(PdfName.of("BaseFont"), PdfName.of("Helvetica"));
        font.set(PdfName.of("ToUnicode"), new PdfStream(
                "1 beginbfrange\n<16> <18> <D835DC34>\nendbfrange".getBytes(StandardCharsets.US_ASCII)));
        PdfDictionary fonts = new PdfDictionary();
        fonts.set(PdfName.of("F1"), font);
        PdfDictionary resources = new PdfDictionary();
        resources.set(PdfName.of("Font"), fonts);
        PdfDictionary page = new PdfDictionary();
        page.set(PdfName.TYPE, PdfName.PAGE);
        page.set(PdfName.MEDIABOX, new Rectangle(0, 0, 595, 842).toPdfArray());
        page.set(PdfName.RESOURCES, resources);
        page.set(PdfName.CONTENTS, new PdfStream(
                "BT /F1 12 Tf 100 700 Td <161718> Tj ET".getBytes(StandardCharsets.US_ASCII)));
        assertEquals("\uD835\uDC34\uD835\uDC35\uD835\uDC36",
                new TextExtractor(null).extractText(new Page(page, null)));
    }
}
