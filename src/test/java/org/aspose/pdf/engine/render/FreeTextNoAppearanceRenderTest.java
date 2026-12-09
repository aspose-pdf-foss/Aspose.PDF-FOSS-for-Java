package org.aspose.pdf.engine.render;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.aspose.pdf.Color;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.annotations.Border;
import org.aspose.pdf.annotations.DefaultAppearance;
import org.aspose.pdf.annotations.FreeTextAnnotation;
import org.aspose.pdf.devices.PngDevice;
import org.aspose.pdf.devices.Resolution;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FreeTextNoAppearanceRenderTest {
    private static Page page(Document document) throws Exception {
        Page page = document.getPages().add();
        page.getPageInfo().setWidth(200);
        page.getPageInfo().setHeight(200);
        return page;
    }

    private static FreeTextAnnotation annotation(Page page) {
        FreeTextAnnotation a = new FreeTextAnnotation(page, new Rectangle(50, 50, 150, 100),
                new DefaultAppearance("Arial", 12, Color.RED));
        a.setBorder(new Border(a));
        return a;
    }

    private static BufferedImage render(Page page) throws Exception {
        ByteArrayOutputStream image = new ByteArrayOutputStream();
        new PngDevice(new Resolution(72)).process(page, image);
        return ImageIO.read(new ByteArrayInputStream(image.toByteArray()));
    }

    private static void assertRedBorderAndTransparentCenter(BufferedImage image) {
        int border = image.getRGB(50, image.getHeight() - 75) & 0xffffff;
        assertTrue((border >> 16 & 255) > 200 && (border >> 8 & 255) < 70, Integer.toHexString(border));
        assertEquals(0xffffff, image.getRGB(100, image.getHeight() - 75) & 0xffffff);
    }

    @Test
    void transparentBackgroundAndBorderSurviveSaveAndReopen() throws Exception {
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = page(document);
            FreeTextAnnotation a = annotation(page);
            a.setColor(Color.TRANSPARENT);
            page.getAnnotations().add(a);
            assertRedBorderAndTransparentCenter(render(page));
            document.save(pdf);
        }
        try (Document document = new Document(new ByteArrayInputStream(pdf.toByteArray()))) {
            assertRedBorderAndTransparentCenter(render(document.getPages().get(1)));
        }
    }

    @Test
    void zeroWidthHidesBorderAndColorFillsBackground() throws Exception {
        try (Document document = new Document()) {
            Page page = page(document);
            FreeTextAnnotation a = annotation(page);
            a.getBorder().setWidth(0);
            a.setColor(Color.fromRgb(0, 1, 0));
            page.getAnnotations().add(a);
            BufferedImage image = render(page);
            assertEquals(0x00ff00, image.getRGB(100, image.getHeight() - 75) & 0xffffff);
            assertEquals(0x00ff00, image.getRGB(50, image.getHeight() - 75) & 0xffffff);
        }
    }

    @Test
    void existingAppearanceTakesPrecedenceOverFallback() throws Exception {
        try (Document document = new Document()) {
            Page page = page(document);
            FreeTextAnnotation a = annotation(page);
            PdfStream stream = new PdfStream();
            stream.setDecodedData("0 0 1 rg 0 0 100 50 re f".getBytes(StandardCharsets.US_ASCII));
            stream.set(PdfName.of("BBox"), new Rectangle(0, 0, 100, 50).toPdfArray());
            PdfDictionary ap = new PdfDictionary();
            ap.set(PdfName.of("N"), stream);
            a.getPdfDictionary().set(PdfName.of("AP"), ap);
            page.getAnnotations().add(a);
            BufferedImage image = render(page);
            assertEquals(0x0000ff, image.getRGB(100, image.getHeight() - 75) & 0xffffff);
            assertEquals(0x0000ff, image.getRGB(50, image.getHeight() - 75) & 0xffffff);
        }
    }

    @Test
    void hiddenAnnotationIsNotRendered() throws Exception {
        try (Document document = new Document()) {
            Page page = page(document);
            FreeTextAnnotation a = annotation(page);
            a.setFlags(2);
            page.getAnnotations().add(a);
            BufferedImage image = render(page);
            assertEquals(0xffffff, image.getRGB(50, image.getHeight() - 75) & 0xffffff);
        }
    }
}
