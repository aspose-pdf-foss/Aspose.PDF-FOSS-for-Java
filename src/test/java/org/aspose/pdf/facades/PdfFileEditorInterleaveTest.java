package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PdfFileEditorInterleaveTest {
    private byte[] document(double... widths) throws Exception {
        try (Document document = new Document(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (double width : widths) document.getPages().add().setPageSize(width, 200);
            document.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void interleavesAndRepeatsReplacementForExhaustedInput() throws Exception {
        byte[] first = document(101, 102, 103);
        byte[] second = document(201);
        byte[] replacement = document(301);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertTrue(new PdfFileEditor().concatenate(new ByteArrayInputStream(first),
                new ByteArrayInputStream(second), new ByteArrayInputStream(replacement), output));
        try (Document result = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals(6, result.getPages().getCount());
            double[] expected = {101, 201, 102, 301, 103, 301};
            for (int i = 0; i < expected.length; i++) {
                assertEquals(expected[i], result.getPages().get(i + 1).getRect().getWidth(), 0.001);
            }
        }
    }
}
