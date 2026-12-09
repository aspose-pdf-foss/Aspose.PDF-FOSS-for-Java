package org.aspose.pdf.engine.text;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.font.ttf.MinimalTtf;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TextExtractorRawMetricsTest {
    @Test
    void positiveRawDescentIsScaledOnlyWhenFontProgramConfirmsIt() throws Exception {
        assertEquals(697.0, textBottom(1800, 500), 0.001);
        assertEquals(697.6, textBottom(1799, 500), 0.001);
    }

    private double textBottom(int ascent, int descent) throws Exception {
        byte[] ttf = MinimalTtf.build("MetricFixture", Collections.singletonMap('A', 500));
        ByteBuffer b = ByteBuffer.wrap(ttf);
        int tables = b.getShort(4) & 0xffff;
        for (int i = 0; i < tables; i++) {
            int entry = 12 + i * 16;
            String tag = new String(ttf, entry, 4, StandardCharsets.US_ASCII);
            int offset = b.getInt(entry + 8);
            if ("head".equals(tag)) b.putShort(offset + 18, (short) 2000);
            if ("hhea".equals(tag)) {
                b.putShort(offset + 4, (short) 1800);
                b.putShort(offset + 6, (short) -500);
            }
        }
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            PdfDictionary descriptor = new PdfDictionary();
            descriptor.set("Ascent", PdfInteger.valueOf(ascent));
            descriptor.set("Descent", PdfInteger.valueOf(descent));
            descriptor.set("FontFile2", new PdfStream(ttf));
            PdfDictionary font = new PdfDictionary();
            font.set("Type", PdfName.of("Font"));
            font.set("Subtype", PdfName.of("TrueType"));
            font.set("BaseFont", PdfName.of("MetricFixture"));
            font.set("FontDescriptor", descriptor);
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream("BT /F1 12 Tf 72 700 Td (A) Tj ET"
                    .getBytes(StandardCharsets.US_ASCII));
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            page.accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            double before = absorber.getTextFragments().get(1).getRectangle().getLLY();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            document.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                TextFragmentAbsorber reloaded = new TextFragmentAbsorber();
                reopened.getPages().get(1).accept(reloaded);
                assertEquals(1, reloaded.getTextFragments().size());
                assertEquals(before, reloaded.getTextFragments().get(1).getRectangle().getLLY(), 0.001);
            }
            return before;
        }
    }
}
