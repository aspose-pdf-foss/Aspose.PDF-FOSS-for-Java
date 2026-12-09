package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.aspose.pdf.PageSize;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PdfFileEditorTryMakeNUpTest {
    @Test
    void createsOutputAndReportsErrors() throws Exception {
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            document.getPages().add();
            document.getPages().add();
            document.save(input);
        }
        PdfFileEditor editor = new PdfFileEditor();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertTrue(editor.tryMakeNUp(new ByteArrayInputStream(input.toByteArray()), output, 1, 2, PageSize.A4));
        assertNull(editor.getLastException());
        try (Document result = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals(1, result.getPages().getCount());
        }
        assertFalse(editor.tryMakeNUp(new ByteArrayInputStream(new byte[0]), new ByteArrayOutputStream(), 1, 2));
        assertNotNull(editor.getLastException());
    }
}
