package org.aspose.pdf.html;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlSaveOptions;
import org.aspose.pdf.Page;
import org.aspose.pdf.SaveOptions;
import org.aspose.pdf.XImage;
import org.aspose.pdf.engine.parser.ContentStreamParser;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Tests the visual and state constraints for repeated raster tile merging. */
class HtmlAdjacentImageMergerTest {
    private static final String FIRST = "q 20 0 0 20 10 30 cm /Im Do Q ";
    private static final String SECOND = "q 20 0 0 20 30 30 cm /Im Do Q ";

    @Test void rejectsCompositeBuffersAboveMemoryBudget() {
        assertTrue(HtmlAdjacentImageMerger.withinLimit(4000, 4000));
        assertFalse(HtmlAdjacentImageMerger.withinLimit(4001, 4000));
        assertFalse(HtmlAdjacentImageMerger.withinLimit(Integer.MAX_VALUE, Integer.MAX_VALUE));
    }

    @Test void mergesRepeatedAdjacentTilesWithoutChangingTheirPixelsOrAlpha() throws Exception {
        try (Document doc = fixture(FIRST + SECOND, false)) {
            List<BufferedImage> separate = export(doc, false);
            List<BufferedImage> merged = export(doc, true);
            assertEquals(2, separate.size());
            assertEquals(1, merged.size());
            BufferedImage image = merged.get(0);
            assertEquals(separate.get(0).getWidth() * 2, image.getWidth());
            assertEquals(separate.get(0).getHeight(), image.getHeight());
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    BufferedImage original = separate.get(x / separate.get(0).getWidth());
                    assertEquals(original.getRGB(x % original.getWidth(), y), image.getRGB(x, y),
                            "all colour channels and alpha must remain unchanged");
                }
            }
        }
    }

    @Test void keepsTilesSeparateWhenClippedScaledOverlappedOrDifferent() throws Exception {
        String[] unsafe = {
            "q 0 0 40 40 re W n Q " + FIRST + SECOND,
            FIRST + "q 19 0 0 20 30 30 cm /Im Do Q ",
            FIRST + "q 20 0 0 20 29 30 cm /Im Do Q ",
            FIRST + "q 20 0 0 20 30 30 cm /Other Do Q ",
            FIRST + "q 0 20 -20 0 50 30 cm /Im Do Q "
        };
        for (String content : unsafe) {
            try (Document doc = fixture(content, true)) {
                assertEquals(2, export(doc, true).size(), content);
            }
        }
    }

    @Test void preservesVerticalTileOrderWhenFirstPaintedAtBottom() throws Exception {
        try (Document doc = fixture(FIRST + "q 20 0 0 20 10 50 cm /Im Do Q ", false)) {
            List<BufferedImage> separate = export(doc, false);
            BufferedImage combined = export(doc, true).get(0);
            assertEquals(2, separate.size());
            int tileHeight = separate.get(0).getHeight();
            assertEquals(tileHeight * 2, combined.getHeight());
            for (int y = 0; y < combined.getHeight(); y++) {
                for (int x = 0; x < combined.getWidth(); x++) {
                    BufferedImage original = separate.get(y < tileHeight ? 1 : 0);
                    assertEquals(original.getRGB(x, y % tileHeight), combined.getRGB(x, y));
                }
            }
        }
    }

    @Test void mergesIndirectRepeatedImageAfterPdfSaveAndReopen() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document original = fixture(FIRST + SECOND, false)) {
            original.save(bytes);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            List<BufferedImage> separate = export(reopened, false);
            List<BufferedImage> merged = export(reopened, true);
            assertEquals(2, separate.size());
            assertEquals(1, merged.size());
            BufferedImage image = merged.get(0);
            assertEquals(separate.get(0).getWidth() * 2, image.getWidth());
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    BufferedImage tile = separate.get(x / separate.get(0).getWidth());
                    assertEquals(tile.getRGB(x % tile.getWidth(), y), image.getRGB(x, y));
                }
            }
        }
    }

    private static List<BufferedImage> export(Document doc, boolean merge) throws Exception {
        HtmlSaveOptions options = new HtmlSaveOptions();
        options.setRasterizeVectorGraphics(false);
        options.setTryMergeAdjacentSameBackgroundImages(merge);
        List<BufferedImage> results = new ArrayList<>();
        options.setCustomResourceSavingStrategy(new HtmlSaveOptions.ResourceSavingStrategy() {
            @Override public String invoke(SaveOptions.ResourceSavingInfo info) {
                try { results.add(ImageIO.read(new ByteArrayInputStream(info.getContentStream()))); }
                catch (Exception e) { throw new IllegalStateException(e); }
                return info.getSupposedFileName();
            }
        });
        doc.save(new ByteArrayOutputStream(), options);
        assertFalse(results.contains(null));
        return results;
    }

    private static Document fixture(String commands, boolean secondImage) throws Exception {
        BufferedImage tile = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        tile.setRGB(0, 0, 0x80ff0000); tile.setRGB(1, 0, 0xff00ff00);
        tile.setRGB(0, 1, 0xff0000ff); tile.setRGB(1, 1, 0x4000ffff);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(tile, "png", bytes));
        PdfStream image = XImage.createImageStream(bytes.toByteArray());
        Document doc = new Document();
        Page page = doc.getPages().add();
        PdfDictionary objects = new PdfDictionary();
        objects.set(PdfName.of("Im"), image);
        if (secondImage) objects.set(PdfName.of("Other"), XImage.createImageStream(bytes.toByteArray()));
        page.getResources().getPdfDictionary().set(PdfName.of("XObject"), objects);
        page.setContents(ContentStreamParser.parseToCollection(commands.getBytes(StandardCharsets.ISO_8859_1)));
        return doc;
    }
}
