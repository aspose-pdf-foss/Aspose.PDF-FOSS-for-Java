package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.aspose.pdf.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PdfFileEditorTryAppendTest {
    @Test
    void appendsSelectedPagesFromEachStream() throws Exception {
        byte[] base = pdf(1), source = pdf(3);
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        PdfFileEditor editor = new PdfFileEditor();
        assertTrue(editor.tryAppend(new ByteArrayInputStream(base),
                new InputStream[] {new ByteArrayInputStream(source), new ByteArrayInputStream(source)}, 2, 3, result));
        assertNull(editor.getLastException());
        try (Document document = new Document(new ByteArrayInputStream(result.toByteArray()))) {
            assertEquals(5, document.getPages().getCount());
        }
        assertFalse(editor.tryAppend(new ByteArrayInputStream(new byte[0]), new InputStream[0],
                1, 1, new ByteArrayOutputStream()));
        assertNotNull(editor.getLastException());
    }

    @Test
    void appendsSelectedPagesFromEachFile(@TempDir Path temp) throws Exception {
        Path base = temp.resolve("base.pdf"), source = temp.resolve("source.pdf"), output = temp.resolve("output.pdf");
        Files.write(base, pdf(1));
        Files.write(source, pdf(2));
        assertTrue(new PdfFileEditor().tryAppend(base.toString(),
                new String[] {source.toString(), source.toString()}, 2, 2, output.toString()));
        try (Document document = new Document(output.toString())) {
            assertEquals(3, document.getPages().getCount());
        }
    }

    private byte[] pdf(int pageCount) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            for (int i = 0; i < pageCount; i++) document.getPages().add();
            document.save(out);
        }
        return out.toByteArray();
    }
}
