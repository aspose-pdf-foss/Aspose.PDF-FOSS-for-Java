package org.aspose.pdf;

import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ImageFilterTypeTest {
    @Test
    void identifiesImageEncodingInFilterChains() {
        PdfStream stream = new PdfStream();
        XImage image = new XImage(stream, "test", null);
        assertNull(image.getFilterType());
        stream.set("Filter", PdfName.of("DCTDecode"));
        assertEquals(ImageFilterType.Jpeg, image.getFilterType());
        PdfArray chain = new PdfArray();
        chain.add(PdfName.of("ASCII85Decode"));
        chain.add(PdfName.of("FlateDecode"));
        stream.set("Filter", chain);
        assertEquals(ImageFilterType.Flate, image.getFilterType());
        stream.set("Filter", PdfName.of("CCITTFaxDecode"));
        assertEquals(ImageFilterType.CCITTFax, image.getFilterType());
        assertEquals(ImageFilterType.Jpeg2000, ImageFilterType.getByValue(0));
        assertThrows(IllegalArgumentException.class, () -> ImageFilterType.getByValue(-1));
    }
}
