package org.aspose.pdf.tests;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.aspose.pdf.Document;
import org.aspose.pdf.HorizontalAlignment;
import org.aspose.pdf.ImagePlacement;
import org.aspose.pdf.ImagePlacementAbsorber;
import org.aspose.pdf.ImageStamp;
import org.aspose.pdf.Operator;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.Rotation;
import org.aspose.pdf.VerticalAlignment;
import org.aspose.pdf.devices.PngDevice;
import org.aspose.pdf.devices.Resolution;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.operators.GS;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageStampPlacementTest {
    @Test
    void centeredRotatedImageUsesNaturalSizeZoomAndOpacity() throws Exception {
        BufferedImage image = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", imageBytes);
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.setPageSize(612, 792);
            ImageStamp stamp = new ImageStamp(new ByteArrayInputStream(imageBytes.toByteArray()));
            stamp.setZoom(0.5);
            stamp.setRotate(Rotation.on90);
            stamp.setHorizontalAlignment(HorizontalAlignment.Center);
            stamp.setVerticalAlignment(VerticalAlignment.Center);
            stamp.setOpacity(0.5);
            stamp.setStampId(1234);
            page.addStamp(stamp);
            document.save(pdf);
        }
        try (Document document = new Document(new ByteArrayInputStream(pdf.toByteArray()))) {
            Page page = document.getPages().get(1);
            ImagePlacementAbsorber absorber = new ImagePlacementAbsorber();
            page.accept(absorber);
            assertEquals(1, absorber.getImagePlacements().size());
            ImagePlacement placement = absorber.getImagePlacements().get(0);
            Rectangle rect = placement.getRectangle();
            assertEquals(281, rect.getLLX(), 0.001);
            assertEquals(346, rect.getLLY(), 0.001);
            assertEquals(50, rect.getWidth(), 0.001);
            assertEquals(100, rect.getHeight(), 0.001);
            assertEquals(1234, placement.getImage().getPdfStream().getInt("StampId", 0));

            PdfDictionary alpha = null;
            for (Operator operator : page.getContents()) {
                if (operator instanceof GS) {
                    alpha = page.getResources().getExtGState().getDictionary(((GS) operator).getDictName());
                }
            }
            assertNotNull(alpha);
            assertEquals(0.5, alpha.getFloat("ca", -1), 0.001);

            ByteArrayOutputStream renderedBytes = new ByteArrayOutputStream();
            new PngDevice(new Resolution(72)).process(page, renderedBytes);
            BufferedImage rendered = ImageIO.read(new ByteArrayInputStream(renderedBytes.toByteArray()));
            int center = rendered.getRGB(306, 396) & 0xff;
            int outside = rendered.getRGB(20, 20) & 0xff;
            assertTrue(center < outside, "stamp should be visible at the page center");
        }
    }

    @Test
    void centeredStampKeepsItsCenterForAllRightAnglesAndShiftedPage() throws Exception {
        BufferedImage image = new BufferedImage(20, 10, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        for (Rotation rotation : Rotation.values()) {
            try (Document document = new Document()) {
                Page page = document.getPages().add();
                Rectangle box = new Rectangle(100, -200, 700, 600);
                page.setMediaBox(box);
                page.setCropBox(box);
                ImageStamp stamp = new ImageStamp(new ByteArrayInputStream(bytes.toByteArray()));
                stamp.setWidth(120);
                stamp.setHeight(40);
                stamp.setRotate(rotation);
                stamp.setHorizontalAlignment(HorizontalAlignment.Center);
                stamp.setVerticalAlignment(VerticalAlignment.Center);
                page.addStamp(stamp);
                ImagePlacementAbsorber absorber = new ImagePlacementAbsorber();
                page.accept(absorber);
                Rectangle rect = absorber.getImagePlacements().get(0).getRectangle();
                assertEquals(400, (rect.getLLX() + rect.getURX()) / 2, 0.001, rotation.toString());
                assertEquals(200, (rect.getLLY() + rect.getURY()) / 2, 0.001, rotation.toString());
            }
        }
    }
}
