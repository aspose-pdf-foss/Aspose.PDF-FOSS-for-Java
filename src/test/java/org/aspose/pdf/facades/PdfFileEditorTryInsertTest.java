package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.aspose.pdf.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PdfFileEditorTryInsertTest {
    @Test
    void insertsSelectedPagesInOrderForStreamsAndFiles(@TempDir Path temp) throws Exception {
        byte[] base = pdf(200), source = pdf(300, 400);
        PdfFileEditor editor = new PdfFileEditor();
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        assertTrue(editor.tryInsert(new ByteArrayInputStream(base), 0,
                new ByteArrayInputStream(source), new int[] {2, 1}, result));
        assertPageWidths(result.toByteArray());

        Path basePath = temp.resolve("base.pdf"), sourcePath = temp.resolve("source.pdf"), output = temp.resolve("out.pdf");
        Files.write(basePath, base);
        Files.write(sourcePath, source);
        assertTrue(editor.tryInsert(basePath.toString(), 0, sourcePath.toString(), new int[] {2, 1}, output.toString()));
        assertPageWidths(Files.readAllBytes(output));
        ByteArrayOutputStream ordinaryOutput = new ByteArrayOutputStream();
        assertTrue(editor.insert(new ByteArrayInputStream(base), 0,
                new ByteArrayInputStream(source), new int[] {2, 1}, ordinaryOutput));
        assertPageWidths(ordinaryOutput.toByteArray());
        ByteArrayOutputStream afterFirst = new ByteArrayOutputStream();
        assertTrue(editor.tryInsert(new ByteArrayInputStream(base), 1,
                new ByteArrayInputStream(source), new int[] {2, 1}, afterFirst));
        try (Document document = new Document(new ByteArrayInputStream(afterFirst.toByteArray()))) {
            assertEquals(200, document.getPages().get(1).getRect().getWidth(), 0.01);
            assertEquals(400, document.getPages().get(2).getRect().getWidth(), 0.01);
            assertEquals(300, document.getPages().get(3).getRect().getWidth(), 0.01);
        }
        assertFalse(editor.tryInsert(new ByteArrayInputStream(new byte[0]), 0,
                new ByteArrayInputStream(source), new int[] {1}, new ByteArrayOutputStream()));
        assertNotNull(editor.getLastException());
    }

    private byte[] pdf(int... widths) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            for (int width : widths) document.getPages().add().setPageSize(width, 500);
            document.save(output);
        }
        return output.toByteArray();
    }

    private void assertPageWidths(byte[] bytes) throws Exception {
        try (Document document = new Document(new ByteArrayInputStream(bytes))) {
            assertEquals(3, document.getPages().getCount());
            assertEquals(400, document.getPages().get(1).getRect().getWidth(), 0.01);
            assertEquals(300, document.getPages().get(2).getRect().getWidth(), 0.01);
            assertEquals(200, document.getPages().get(3).getRect().getWidth(), 0.01);
        }
    }
}
