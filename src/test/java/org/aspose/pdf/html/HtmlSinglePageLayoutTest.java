package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.devices.PngDevice;
import org.aspose.pdf.devices.Resolution;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exercises single-page HTML layout through save and reopen. */
class HtmlSinglePageLayoutTest {
    @Test
    void singlePageGrowsAndRetainsAllTextAfterSave() throws Exception {
        StringBuilder html = new StringBuilder("<html><body>");
        for (int i = 0; i < 120; i++) {
            if (i == 60) html.append("<span style='page-break-before:always'>");
            html.append("<p>Row").append(String.format(java.util.Locale.ROOT, "%03d", i)).append("</p>");
        }
        html.append("</span></body></html>");
        byte[] bytes = html.toString().getBytes(StandardCharsets.UTF_8);
        try (Document normal = new Document(new ByteArrayInputStream(bytes), new HtmlLoadOptions())) {
            assertTrue(normal.getPages().size() > 1, "fixture must require pagination");
        }

        HtmlLoadOptions options = new HtmlLoadOptions();
        options.setRenderToSinglePage(true);
        double width = options.getPageInfo().getWidth();
        double oldHeight = options.getPageInfo().getHeight();
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(bytes), options)) {
            doc.save(saved);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            assertEquals(1, reopened.getPages().size());
            Rectangle page = reopened.getPages().get(1).getPageRect(true);
            assertEquals(width, page.getWidth(), 0.01);
            assertTrue(page.getHeight() > oldHeight, "page must expand to fit the content");
            assertTrue(page.getHeight() <= 14400, "page must fit the PDF page-size limit");
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            absorber.visit(reopened.getPages().get(1));
            StringBuilder text = new StringBuilder();
            for (TextFragment fragment : absorber.getTextFragments()) {
                text.append(fragment.getText()).append('\n');
                Rectangle bounds = fragment.getRectangle();
                assertTrue(bounds.getLLY() >= 0 && bounds.getURY() <= page.getHeight(),
                        "text must remain inside the saved page");
            }
            for (int i = 0; i < 120; i++) {
                assertTrue(text.toString().contains(String.format(java.util.Locale.ROOT, "Row%03d", i)),
                        "missing row " + i);
            }
        }
    }

    @Test
    void oversizedSinglePageUsesUserUnitAndRetainsContent() throws Exception {
        StringBuilder html = new StringBuilder("<html><body>");
        for (int i = 0; i < 1200; i++) {
            html.append("<p>Line").append(String.format(java.util.Locale.ROOT, "%04d", i)).append("</p>");
        }
        html.append("<p><a href='https://example.com'>LastLink</a></p>");
        html.append("</body></html>");
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.setRenderToSinglePage(true);
        double expectedWidth = options.getPageInfo().getWidth();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document(
                new ByteArrayInputStream(html.toString().getBytes(StandardCharsets.UTF_8)), options)) {
            document.save(output);
        }
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals(1, document.getPages().size());
            org.aspose.pdf.Page page = document.getPages().get(1);
            double unit = page.getPdfDictionary().getFloat("UserUnit", 1);
            Rectangle box = page.getPageRect(true);
            assertTrue(unit > 1, "oversized pages require a larger user unit");
            assertTrue(box.getHeight() <= 14400, "page box stays within the PDF size recommendation");
            assertTrue(box.getHeight() * unit > 14400, "physical height must contain the long document");
            assertEquals(expectedWidth, box.getWidth() * unit, 0.02);
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            absorber.visit(page);
            StringBuilder extracted = new StringBuilder();
            for (TextFragment fragment : absorber.getTextFragments()) {
                extracted.append(fragment.getText()).append('\n');
                Rectangle bounds = fragment.getRectangle();
                assertTrue(bounds.getLLY() >= -0.1 && bounds.getURY() <= box.getHeight() + 0.1,
                        "text must remain inside the saved page");
            }
            for (int i = 0; i < 1200; i++) {
                assertTrue(extracted.toString().contains(String.format(java.util.Locale.ROOT, "Line%04d", i)),
                        "missing line " + i);
            }
            assertEquals(1, page.getAnnotations().size());
            Rectangle link = page.getAnnotations().get(1).getRect();
            assertTrue(link.getLLY() >= 0 && link.getURY() <= box.getHeight(),
                    "the link rectangle must use the scaled page coordinates");
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            new PngDevice(new Resolution(6)).process(page, png);
            BufferedImage rendered = ImageIO.read(new ByteArrayInputStream(png.toByteArray()));
            assertEquals((int) Math.floor(box.getWidth() * unit * 6 / 72 + 0.5), rendered.getWidth());
            assertEquals((int) Math.floor(box.getHeight() * unit * 6 / 72 + 0.5), rendered.getHeight());
        }
    }
}
