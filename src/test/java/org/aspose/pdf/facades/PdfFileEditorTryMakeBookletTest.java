package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.aspose.pdf.Document;
import org.aspose.pdf.PageSize;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PdfFileEditorTryMakeBookletTest {
    @Test
    void createsSelectedPagePairsFromStreamsAndFiles(@TempDir Path temp) throws Exception {
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            for (int i = 1; i <= 4; i++) document.getPages().add().getParagraphs().add(new TextFragment("Page " + i));
            document.save(input);
        }
        int[] left = {1, 3}, right = {2, 4};
        PdfFileEditor editor = new PdfFileEditor();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertTrue(editor.tryMakeBooklet(new ByteArrayInputStream(input.toByteArray()), output, PageSize.A4, left, right));
        assertBooklet(output.toByteArray());

        Path source = temp.resolve("source.pdf"), destination = temp.resolve("booklet.pdf");
        Files.write(source, input.toByteArray());
        assertTrue(editor.tryMakeBooklet(source.toString(), destination.toString(), PageSize.A4, left, right));
        assertBooklet(Files.readAllBytes(destination));
        ByteArrayOutputStream unequal = new ByteArrayOutputStream();
        assertTrue(editor.tryMakeBooklet(new ByteArrayInputStream(input.toByteArray()), unequal,
                PageSize.A4, new int[] {1}, new int[] {2, 3}));
        assertBooklet(unequal.toByteArray());
        assertFalse(editor.tryMakeBooklet(new ByteArrayInputStream(input.toByteArray()), new ByteArrayOutputStream(),
                PageSize.A4, null, new int[] {2, 3}));
        assertNotNull(editor.getLastException());
    }

    private void assertBooklet(byte[] bytes) throws Exception {
        try (Document result = new Document(new ByteArrayInputStream(bytes))) {
            assertEquals(2, result.getPages().getCount());
            assertEquals(PageSize.A4.getWidth(), result.getPages().get(1).getRect().getWidth(), 0.01);
            assertEquals(PageSize.A4.getHeight(), result.getPages().get(1).getRect().getHeight(), 0.01);
        }
    }
}
