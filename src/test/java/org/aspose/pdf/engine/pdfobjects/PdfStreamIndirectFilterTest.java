package org.aspose.pdf.engine.pdfobjects;

import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.util.zip.DeflaterOutputStream;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class PdfStreamIndirectFilterTest {
    private static PdfObjectReference ref(PdfBase object) {
        return new PdfObjectReference(new PdfObjectKey(12, 0), key -> object);
    }

    @Test
    void resolvesIndirectFilterArrayAndDecodeParameters() throws Exception {
        byte[] source = {2, 10, 20, 2, 1, 1};
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (DeflaterOutputStream deflater = new DeflaterOutputStream(compressed)) { deflater.write(source); }
        PdfDictionary params = new PdfDictionary();
        params.setInt("Predictor", 12);
        params.setInt("Columns", 2);
        PdfArray filters = new PdfArray(); filters.add(ref(PdfName.FLATE_DECODE));
        PdfArray parameters = new PdfArray(); parameters.add(ref(params));
        PdfStream stream = new PdfStream(compressed.toByteArray());
        stream.set("Filter", ref(filters));
        stream.set("DecodeParms", ref(parameters));
        assertArrayEquals(new byte[]{10, 20, 11, 21}, stream.getDecodedData());
    }
}
