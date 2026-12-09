package org.aspose.pdf.facades;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Verifies booklet padding, folding order and explicitly selected page pairs. */
public class PdfFileEditorBookletPairsTest {
    @TempDir Path dir;

    @Test
    public void foldsFivePagesIntoFourSides() throws Exception {
        Path input = source(5);
        Path output = dir.resolve("booklet.pdf");
        assertTrue(new PdfFileEditor().makeBooklet(input.toString(), output.toString()));
        try (Document result = new Document(output.toString())) {
            assertEquals(4, result.getPages().size());
            checkPair(result, 1, 0, 1);
            checkPair(result, 2, 2, 0);
            checkPair(result, 3, 0, 3);
            checkPair(result, 4, 4, 5);
        }
    }

    @Test
    public void explicitPairsPreserveOrderAndLeaveInvalidSlotsEmpty() throws Exception {
        Path input = source(4);
        Path output = dir.resolve("pairs.pdf");
        PdfFileEditor editor = new PdfFileEditor();
        assertTrue(editor.makeBooklet(input.toString(), output.toString(),
                new int[] {0, 4, -1, 10, 2, 3}, new int[] {2, 5, 1, 3, -1, 20}));
        try (Document result = new Document(output.toString())) {
            assertEquals(6, result.getPages().size());
            int[][] pairs = {{0,2},{4,0},{0,1},{0,3},{2,0},{3,0}};
            for (int i = 0; i < pairs.length; i++) checkPair(result, i + 1, pairs[i][0], pairs[i][1]);
        }
        assertTrue(editor.makeBooklet(input.toString(), output.toString(), new int[] {1}, new int[] {}));
        try (Document result = new Document(output.toString())) {
            assertEquals(1, result.getPages().size());
            checkPair(result, 1, 1, 0);
        }
    }

    private Path source(int count) throws Exception {
        Path file = dir.resolve("source.pdf");
        try (Document doc = new Document()) {
            for (int i = 1; i <= count; i++) {
                Page page = doc.getPages().add();
                page.appendToContentStream(("% source-page-" + i + "\n").getBytes(StandardCharsets.US_ASCII));
            }
            doc.save(file.toString());
        }
        return file;
    }

    private void checkPair(Document doc, int pageNumber, int left, int right) throws Exception {
        PdfDictionary xobjects = doc.getPages().get(pageNumber).getResources().getXObjects();
        checkSlot(xobjects, "FmL" + pageNumber, left);
        checkSlot(xobjects, "FmR" + pageNumber, right);
    }

    private void checkSlot(PdfDictionary objects, String name, int sourcePage) throws Exception {
        PdfBase value = objects == null ? null : objects.get(name);
        if (sourcePage == 0) {
            assertNull(value, name + " is blank");
            return;
        }
        if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
        PdfStream stream = assertInstanceOf(PdfStream.class, value);
        assertTrue(new String(stream.getDecodedData(), StandardCharsets.US_ASCII)
                .contains("% source-page-" + sourcePage + "\n"), name);
    }
}
