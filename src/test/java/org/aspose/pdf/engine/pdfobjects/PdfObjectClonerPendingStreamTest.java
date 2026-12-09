package org.aspose.pdf.engine.pdfobjects;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.DeflaterOutputStream;
import org.junit.jupiter.api.Test;

class PdfObjectClonerPendingStreamTest {
    @Test
    void clonePendingDecodedStream_preservesEditedBytesAndFilter() throws Exception {
        byte[] edited = "BT (Greetings) Tj ET".getBytes(StandardCharsets.US_ASCII);
        PdfStream source = new PdfStream();
        source.set(PdfName.of("Filter"), PdfName.of("FlateDecode"));
        source.setDecodedData(edited);

        PdfStream copy = (PdfStream) new PdfObjectCloner(value -> {
            throw new AssertionError("No indirect objects expected");
        }).cloneAny(source);

        assertArrayEquals(edited, copy.getDecodedData());
        assertTrue(copy.hasPendingDecodedData());
        assertTrue(source.hasPendingDecodedData(), "Cloning must not flush the source");
        copy.prepareEncodedData();
        PdfStream reopened = new PdfStream();
        reopened.set(PdfName.of("Filter"), PdfName.of("FlateDecode"));
        reopened.setEncodedData(copy.getEncodedData());
        assertArrayEquals(edited, reopened.getDecodedData());
    }

    @Test
    void cloneUnmodifiedEncodedStream_preservesOriginalBytes() throws Exception {
        byte[] plain = "unchanged payload".getBytes(StandardCharsets.US_ASCII);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (DeflaterOutputStream deflater = new DeflaterOutputStream(buffer)) {
            deflater.write(plain);
        }
        byte[] encoded = buffer.toByteArray();
        PdfStream source = new PdfStream();
        source.set(PdfName.of("Filter"), PdfName.of("FlateDecode"));
        source.setEncodedData(encoded);

        PdfStream copy = (PdfStream) new PdfObjectCloner(value -> {
            throw new AssertionError("No indirect objects expected");
        }).cloneAny(source);

        assertArrayEquals(encoded, copy.getEncodedData());
        assertArrayEquals(plain, copy.getDecodedData());
    }
}
