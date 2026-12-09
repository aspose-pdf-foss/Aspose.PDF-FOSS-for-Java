package org.aspose.pdf.tests.devices;

import org.aspose.pdf.devices.*;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for {@link TiffDevice}.
 */
public class TiffDeviceTest {

    @Test
    public void defaultSettingsAreMutableAndPersistent() {
        TiffDevice device = new TiffDevice();
        TiffSettings settings = device.getSettings();
        assertNotNull(settings);
        settings.setDepth(ColorDepth.Format24bpp);
        assertSame(settings, device.getSettings());
        assertEquals(ColorDepth.Format24bpp, device.getSettings().getDepth());
    }

    @Test
    public void explicitColorDepthAppliesToDocumentAndSinglePage() throws Exception {
        try (org.aspose.pdf.Document document = new org.aspose.pdf.Document()) {
            org.aspose.pdf.Page page = document.getPages().add();
            page.setPageSize(48, 48);
            for (ColorDepth depth : new ColorDepth[] {ColorDepth.Format1bpp, ColorDepth.Format24bpp, ColorDepth.Format32bpp}) {
                TiffDevice device = new TiffDevice(new Resolution(72), new TiffSettings(depth));
                for (boolean wholeDocument : new boolean[] {false, true}) {
                    java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                    if (wholeDocument) device.process(document, bytes); else device.process(page, bytes);
                    java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes.toByteArray()));
                    assertNotNull(image);
                    int expected = depth == ColorDepth.Format1bpp ? 1 : depth == ColorDepth.Format24bpp ? 24 : 32;
                    assertEquals(expected, image.getColorModel().getPixelSize(), depth + " document=" + wholeDocument);
                }
            }
        }
    }

    @Test
    public void nullResolutionThrows() {
        assertThrows(IllegalArgumentException.class, () -> new TiffDevice((Resolution) null));
    }

    @Test
    public void resolutionAccessor() {
        Resolution r = new Resolution(300);
        TiffDevice device = new TiffDevice(r);
        assertSame(r, device.getResolution());
    }

    @Test
    public void nullDocumentThrows() {
        TiffDevice device = new TiffDevice(new Resolution(72));
        assertThrows(IllegalArgumentException.class,
                () -> device.process((org.aspose.pdf.Document) null,
                        new java.io.ByteArrayOutputStream()));
    }

    @Test
    public void nullPageThrows() {
        TiffDevice device = new TiffDevice(new Resolution(72));
        assertThrows(IllegalArgumentException.class,
                () -> device.process((org.aspose.pdf.Page) null,
                        new java.io.ByteArrayOutputStream()));
    }

    @Test
    public void nullOutputThrowsForPage() {
        TiffDevice device = new TiffDevice(new Resolution(72));
        org.aspose.pdf.engine.pdfobjects.PdfDictionary pageDict =
                new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
        pageDict.set(org.aspose.pdf.engine.pdfobjects.PdfName.of("Type"),
                org.aspose.pdf.engine.pdfobjects.PdfName.of("Page"));
        org.aspose.pdf.engine.pdfobjects.PdfArray mediaBox =
                new org.aspose.pdf.engine.pdfobjects.PdfArray(4);
        mediaBox.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(0));
        mediaBox.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(0));
        mediaBox.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(100));
        mediaBox.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(100));
        pageDict.set(org.aspose.pdf.engine.pdfobjects.PdfName.of("MediaBox"), mediaBox);

        org.aspose.pdf.Page page = new org.aspose.pdf.Page(pageDict, null);
        assertThrows(IllegalArgumentException.class,
                () -> device.process(page, null));
    }
}
