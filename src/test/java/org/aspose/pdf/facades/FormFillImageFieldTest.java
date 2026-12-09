package org.aspose.pdf.facades;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.aspose.pdf.Document;
import org.aspose.pdf.ImagePlacementAbsorber;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.forms.TextBoxField;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Verifies image appearances survive saving and flattening. */
class FormFillImageFieldTest {
    @Test
    void streamImageIsEmbeddedAndCallerKeepsStreamOwnership() throws Exception {
        BufferedImage pixels = new BufferedImage(20, 10, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 10; y++) for (int x = 0; x < 20; x++) pixels.setRGB(x, y, 0x80ff0000);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(pixels, "png", png));
        class CallerStream extends ByteArrayInputStream {
            boolean closed;
            CallerStream(byte[] bytes) { super(bytes); }
            @Override public void close() { closed = true; }
        }
        CallerStream image = new CallerStream(png.toByteArray());
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            TextBoxField field = new TextBoxField(page, new Rectangle(30, 30, 130, 80));
            field.setPartialName("image");
            doc.getForm().add(field);
            Form facade = new Form(doc);
            assertFalse(facade.fillImageField("missing", new ByteArrayInputStream(png.toByteArray())));
            assertFalse(facade.fillImageField("image", new ByteArrayInputStream(new byte[] {1, 2, 3})));
            assertTrue(facade.fillImageField("image", image));
            assertFalse(image.closed, "caller-owned image stream must stay open");
            assertTrue(facade.flattenAllFields());
            assertTrue(facade.save(saved));
        }
        try (Document reopened = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            assertEquals(0, reopened.getForm().getCount());
            ImagePlacementAbsorber images = new ImagePlacementAbsorber();
            reopened.getPages().get(1).accept(images);
            assertEquals(1, images.getImagePlacements().size());
            Rectangle rect = images.getImagePlacements().get(0).getRectangle();
            assertEquals(100, rect.getWidth(), 0.01);
            assertEquals(50, rect.getHeight(), 0.01);
        }
    }
}
