package org.aspose.pdf;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ImageScaleTest {
    @Test
    void scaledImageHasScaledDimensionsInSavedDocument() throws Exception {
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "png", imageBytes);
        ByteArrayOutputStream pdfBytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Image image = new Image();
            image.setImageStream(new ByteArrayInputStream(imageBytes.toByteArray()));
            image.setFixWidth(100);
            image.setFixHeight(80);
            image.setImageScale(0.5);
            document.getPages().add().getParagraphs().add(image);
            document.save(pdfBytes);
        }
        try (Document document = new Document(new ByteArrayInputStream(pdfBytes.toByteArray()))) {
            ImagePlacementAbsorber absorber = new ImagePlacementAbsorber();
            document.getPages().get(1).accept(absorber);
            assertEquals(1, absorber.getImagePlacements().size());
            Rectangle bounds = absorber.getImagePlacements().get(0).getRectangle();
            assertEquals(50, bounds.getWidth(), 0.01);
            assertEquals(40, bounds.getHeight(), 0.01);
        }
    }

    @Test
    void scaledImageInTableCellUsesTheSameDimensions() throws Exception {
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "png", imageBytes);
        ByteArrayOutputStream pdfBytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Image image = new Image();
            image.setImageStream(new ByteArrayInputStream(imageBytes.toByteArray()));
            image.setFixWidth(100);
            image.setFixHeight(80);
            image.setImageScale(0.5);
            Table table = new Table();
            table.setColumnWidths("200");
            table.getRows().add().getCells().add().getParagraphs().add(image);
            document.getPages().add().getParagraphs().add(table);
            document.save(pdfBytes);
        }
        try (Document document = new Document(new ByteArrayInputStream(pdfBytes.toByteArray()))) {
            ImagePlacementAbsorber absorber = new ImagePlacementAbsorber();
            document.getPages().get(1).accept(absorber);
            assertEquals(1, absorber.getImagePlacements().size());
            Rectangle bounds = absorber.getImagePlacements().get(0).getRectangle();
            assertEquals(50, bounds.getWidth(), 0.01);
            assertEquals(40, bounds.getHeight(), 0.01);
        }
    }
}
