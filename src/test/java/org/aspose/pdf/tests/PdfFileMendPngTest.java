package org.aspose.pdf.tests;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.aspose.pdf.Document;
import org.aspose.pdf.ImagePlacementAbsorber;
import org.aspose.pdf.facades.PdfFileMend;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks PNG image and soft-mask preservation in the facade. */
class PdfFileMendPngTest {
    @Test
    void pngWithTransparencySurvivesSaveAndReopen() throws Exception {
        BufferedImage image = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0x40ff0000);
        image.setRGB(1, 0, 0xff00ff00);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "PNG", png);
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();

        try (Document document = new Document(); PdfFileMend mend = new PdfFileMend(document)) {
            document.getPages().add();
            assertTrue(mend.addImage(new ByteArrayInputStream(png.toByteArray()), 1, 0, 0, 40, 20));
            assertTrue(mend.save(pdf));
        }
        try (Document document = new Document(new ByteArrayInputStream(pdf.toByteArray()))) {
            ImagePlacementAbsorber absorber = new ImagePlacementAbsorber();
            document.getPages().get(1).accept(absorber);
            assertEquals(1, absorber.getImagePlacements().size());
            ByteArrayOutputStream extracted = new ByteArrayOutputStream();
            absorber.getImagePlacements().get(0).getImage().save(extracted);
            BufferedImage actual = ImageIO.read(new ByteArrayInputStream(extracted.toByteArray()));
            assertEquals(image.getRGB(0, 0), actual.getRGB(0, 0));
            assertEquals(image.getRGB(1, 0), actual.getRGB(1, 0));
        }
    }
}
