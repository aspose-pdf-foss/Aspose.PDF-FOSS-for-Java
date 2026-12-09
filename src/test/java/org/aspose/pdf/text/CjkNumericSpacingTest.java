package org.aspose.pdf.text;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CjkNumericSpacingTest {
    private static String extract(double numberX, double afterNumberX) throws Exception {
        byte[] bytes;
        try (Document document = new Document(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Page page = document.getPages().add();
            String cmap = "/CIDInit /ProcSet findresource begin\n12 dict begin\nbegincmap\n"
                    + "1 begincodespacerange\n<00> <FF>\nendcodespacerange\n"
                    + "1 beginbfchar\n<01> <4E00>\nendbfchar\nendcmap\n"
                    + "CMapName currentdict /CMap defineresource pop\nend\nend\n";
            PdfDictionary hanFont = new PdfDictionary();
            hanFont.set("Type", PdfName.of("Font"));
            hanFont.set("Subtype", PdfName.of("Type1"));
            hanFont.set("BaseFont", PdfName.of("Helvetica"));
            hanFont.set("ToUnicode", new PdfStream(cmap.getBytes(StandardCharsets.US_ASCII)));
            hanFont.set("FirstChar", PdfInteger.valueOf(1));
            PdfArray widths = new PdfArray();
            widths.add(PdfInteger.valueOf(1000));
            hanFont.set("Widths", widths);
            PdfDictionary latinFont = new PdfDictionary();
            latinFont.set("Type", PdfName.of("Font"));
            latinFont.set("Subtype", PdfName.of("Type1"));
            latinFont.set("BaseFont", PdfName.of("Helvetica"));
            latinFont.set("Encoding", PdfName.of("WinAnsiEncoding"));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", hanFont);
            fonts.set("F2", latinFont);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            String content = "BT /F1 10 Tf 1 0 0 1 100 700 Tm <01> Tj /F2 10 Tf 1 0 0 1 "
                    + numberX + " 700 Tm (1000) Tj /F1 10 Tf 1 0 0 1 "
                    + afterNumberX + " 700 Tm <01> Tj ET";
            page.appendToContentStream(content.getBytes(StandardCharsets.US_ASCII));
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
    void extractsVisibleGapsAroundNumericRun() throws Exception {
        assertEquals("\u4e00 1000 \u4e00", extract(112, 136.24));
    }

    @Test
    void keepsAdjacentNumericRunTogether() throws Exception {
        assertEquals("\u4e001000\u4e00", extract(110, 132.24));
    }
}
