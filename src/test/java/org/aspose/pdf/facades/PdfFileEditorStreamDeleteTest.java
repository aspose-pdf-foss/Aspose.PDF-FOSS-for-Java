package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PdfFileEditorStreamDeleteTest {
    @Test
    void deletesUniquePagesWithoutShiftingLaterIndexes() throws Exception {
        ByteArrayOutputStream source = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            for (int width : new int[] {100, 200, 300, 400}) document.getPages().add().setPageSize(width, 500);
            document.save(source);
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertTrue(new PdfFileEditor().delete(new ByteArrayInputStream(source.toByteArray()), new int[] {3, 1, 1}, output));
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals(2, document.getPages().getCount());
            assertEquals(200, document.getPages().get(1).getRect().getWidth(), 0.01);
            assertEquals(400, document.getPages().get(2).getRect().getWidth(), 0.01);
        }
    }
}
