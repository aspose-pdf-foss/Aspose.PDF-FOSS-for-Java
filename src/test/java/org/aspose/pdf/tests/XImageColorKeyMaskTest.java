package org.aspose.pdf.tests;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;

import org.aspose.pdf.XImage;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Exercises colour-key transparency on the original packed image samples. */
class XImageColorKeyMaskTest {
    @Test
    void packedSamplesRespectRowPadding() throws Exception {
        // Each three-pixel scanline is padded to a byte: 010 and 101.
        PdfStream stream = image(3, 2, 1, "DeviceGray", new byte[]{0x40, (byte) 0xa0});
        stream.set(PdfName.of("Mask"), array(0, 0));
        BufferedImage actual = saveAndRead(stream);
        assertEquals(0, actual.getRGB(0, 0) >>> 24);
        assertEquals(255, actual.getRGB(1, 0) >>> 24);
        assertEquals(0, actual.getRGB(2, 0) >>> 24);
        assertEquals(255, actual.getRGB(0, 1) >>> 24);
        assertEquals(0, actual.getRGB(1, 1) >>> 24);
        assertEquals(255, actual.getRGB(2, 1) >>> 24);
    }

    @Test
    void rgbRangesMustMatchAllComponents() throws Exception {
        PdfStream stream = image(3, 1, 8, "DeviceRGB",
                new byte[]{10, 20, 30, 10, 21, 30, 11, 20, 30});
        stream.set(PdfName.of("Mask"), array(10, 10, 20, 20, 30, 30));
        BufferedImage actual = saveAndRead(stream);
        assertEquals(0, actual.getRGB(0, 0) >>> 24);
        assertEquals(255, actual.getRGB(1, 0) >>> 24);
        assertEquals(255, actual.getRGB(2, 0) >>> 24);
    }

    private static PdfStream image(int width, int height, int bits, String color, byte[] samples) {
        PdfStream stream = new PdfStream(samples);
        stream.set(PdfName.of("Subtype"), PdfName.of("Image"));
        stream.set(PdfName.of("Width"), PdfInteger.valueOf(width));
        stream.set(PdfName.of("Height"), PdfInteger.valueOf(height));
        stream.set(PdfName.of("BitsPerComponent"), PdfInteger.valueOf(bits));
        stream.set(PdfName.of("ColorSpace"), PdfName.of(color));
        return stream;
    }

    private static PdfArray array(int... values) {
        PdfArray array = new PdfArray();
        for (int value : values) array.add(PdfInteger.valueOf(value));
        return array;
    }

    private static BufferedImage saveAndRead(PdfStream stream) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new XImage(stream, "Im1", null).save(bytes);
        return ImageIO.read(new ByteArrayInputStream(bytes.toByteArray()));
    }
}
