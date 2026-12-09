package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.aspose.pdf.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PdfFileEditorTryStreamOperationsTest {
    @Test
    void deletesExtractsAndSplitsFromStreamsAndFiles(@TempDir Path temp) throws Exception {
        byte[] source = sourcePdf();
        Path file = temp.resolve("source.pdf");
        Files.write(file, source);
        PdfFileEditor editor = new PdfFileEditor();
        for (boolean fromFile : new boolean[] {false, true}) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            assertTrue(fromFile ? editor.tryDelete(file.toString(), new int[] {1, 3}, out)
                    : editor.tryDelete(new ByteArrayInputStream(source), new int[] {1, 3}, out));
            assertWidths(out, 200);

            out.reset();
            assertTrue(fromFile ? editor.tryExtract(file.toString(), new int[] {3, 1}, out)
                    : editor.tryExtract(new ByteArrayInputStream(source), new int[] {3, 1}, out));
            assertWidths(out, 300, 100);

            out.reset();
            assertTrue(fromFile ? editor.trySplitFromFirst(file.toString(), 2, out)
                    : editor.trySplitFromFirst(new ByteArrayInputStream(source), 2, out));
            assertWidths(out, 100, 200);

            out.reset();
            assertTrue(fromFile ? editor.trySplitToEnd(file.toString(), 2, out)
                    : editor.trySplitToEnd(new ByteArrayInputStream(source), 2, out));
            assertWidths(out, 200, 300);
        }
        ByteArrayOutputStream combined = new ByteArrayOutputStream();
        assertTrue(editor.tryConcatenate(new String[] {file.toString(), file.toString()}, combined));
        assertWidths(combined, 100, 200, 300, 100, 200, 300);
        combined.reset();
        assertTrue(editor.tryAppend(file.toString(), new String[] {file.toString()}, 2, 3, combined));
        assertWidths(combined, 100, 200, 300, 200, 300);
        combined.reset();
        assertTrue(editor.tryInsert(file.toString(), 1, file.toString(), new int[] {3}, combined));
        assertWidths(combined, 100, 300, 200, 300);
        assertFalse(editor.tryDelete(temp.resolve("missing.pdf").toString(), new int[] {1}, new ByteArrayOutputStream()));
        assertNotNull(editor.getLastException());
    }

    private byte[] sourcePdf() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            for (int width : new int[] {100, 200, 300}) document.getPages().add().setPageSize(width, 500);
            document.save(output);
        }
        return output.toByteArray();
    }

    private void assertWidths(ByteArrayOutputStream output, int... widths) throws Exception {
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals(widths.length, document.getPages().getCount());
            for (int i = 0; i < widths.length; i++) {
                assertEquals(widths[i], document.getPages().get(i + 1).getRect().getWidth(), 0.01);
            }
        }
    }
}
