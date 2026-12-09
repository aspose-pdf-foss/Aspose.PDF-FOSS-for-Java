package org.aspose.pdf;

import java.awt.image.BufferedImage;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class XImageGrayscaleTest {
    @Test
    void convertsColorPixelsWithoutChangingDimensions() throws Exception {
        PdfStream stream = new PdfStream(new byte[]{(byte) 255, 0, 0, 0, (byte) 255, 0});
        stream.set("Width", PdfInteger.valueOf(2));
        stream.set("Height", PdfInteger.valueOf(1));
        stream.set("BitsPerComponent", PdfInteger.valueOf(8));
        stream.set("ColorSpace", PdfName.of("DeviceRGB"));
        BufferedImage gray = new XImage(stream, "test", null).getGrayscaled();
        assertEquals(2, gray.getWidth());
        assertEquals(1, gray.getHeight());
        for (int x = 0; x < 2; x++) {
            int pixel = gray.getRGB(x, 0);
            assertEquals((pixel >>> 16) & 255, (pixel >>> 8) & 255);
            assertEquals((pixel >>> 8) & 255, pixel & 255);
        }
    }

    @Test
    void absorberFindsInlineImageWithoutXObjectResources() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            org.aspose.pdf.engine.pdfobjects.PdfDictionary dictionary = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            dictionary.set("W", PdfInteger.valueOf(1));
            dictionary.set("H", PdfInteger.valueOf(1));
            dictionary.set("BPC", PdfInteger.valueOf(8));
            dictionary.set("CS", PdfName.of("G"));
            page.getContents().add(new org.aspose.pdf.operators.BI(java.util.Arrays.asList(
                    dictionary, new org.aspose.pdf.engine.pdfobjects.PdfString(new byte[]{127}))));
            ImagePlacementAbsorber absorber = new ImagePlacementAbsorber();
            absorber.visit(page);
            assertEquals(1, absorber.getImagePlacements().size());
            BufferedImage image = absorber.getImagePlacements().get(0).getImage().getGrayscaled();
            assertEquals(1, image.getWidth());
            assertEquals(1, image.getHeight());
            ImagePlacementAbsorber documentAbsorber = new ImagePlacementAbsorber();
            documentAbsorber.visit(document);
            assertEquals(1, documentAbsorber.getImagePlacements().size());
        }
    }
}
