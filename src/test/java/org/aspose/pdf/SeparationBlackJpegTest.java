package org.aspose.pdf;

import org.aspose.pdf.engine.pdfobjects.*;
import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeparationBlackJpegTest {
    @Test
    void adobeMarkerDoesNotInvertBlackSeparationTint() throws Exception {
        BufferedImage source = new BufferedImage(16, 8, BufferedImage.TYPE_BYTE_GRAY);
        for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++)
            source.getRaster().setSample(x, y, 0, x < 8 ? 0 : 255);
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(source, "jpeg", encoded);
        byte[] jpeg = encoded.toByteArray();
        byte[] marker = {(byte) 0xff, (byte) 0xee, 0, 14, 'A', 'd', 'o', 'b', 'e', 0, 100, 0, 0, 0, 0, 0};
        ByteArrayOutputStream withMarker = new ByteArrayOutputStream();
        withMarker.write(jpeg, 0, 2);
        withMarker.write(marker);
        withMarker.write(jpeg, 2, jpeg.length - 2);

        PdfDictionary function = new PdfDictionary();
        function.setInt("FunctionType", 2);
        function.set("Domain", numbers(0, 1));
        function.set("C0", numbers(1));
        function.set("C1", numbers(0));
        function.setInt("N", 1);
        PdfArray colorSpace = new PdfArray();
        colorSpace.add(PdfName.of("Separation"));
        colorSpace.add(PdfName.of("Black"));
        colorSpace.add(PdfName.of("DeviceGray"));
        colorSpace.add(function);
        PdfStream stream = new PdfStream(withMarker.toByteArray());
        stream.setInt("Width", 16);
        stream.setInt("Height", 8);
        stream.setInt("BitsPerComponent", 8);
        stream.set("ColorSpace", colorSpace);
        stream.set("Filter", PdfName.of("DCTDecode"));
        BufferedImage actual = new XImage(stream, "test", null).toBufferedImage();
        int light = actual.getRGB(2, 4) & 255;
        int dark = actual.getRGB(13, 4) & 255;
        assertTrue(light > 230 && dark < 25, "Tint zero must be white and tint one black");
    }

    private static PdfArray numbers(int... values) {
        PdfArray result = new PdfArray();
        for (int value : values) result.add(PdfInteger.valueOf(value));
        return result;
    }
}
