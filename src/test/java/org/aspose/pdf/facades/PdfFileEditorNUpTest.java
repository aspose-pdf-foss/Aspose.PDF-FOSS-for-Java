package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.PageSize;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** N-up ordering and geometry for single and multiple input documents. */
class PdfFileEditorNUpTest {
    @Test void gridKeepsOrderAndLeavesUnusedSlotsEmpty() throws Exception {
        byte[] source = source("0.1", "0.2", "0.3", "0.4", "0.5");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(new PdfFileEditor().makeNUp(new ByteArrayInputStream(source), out, 2, 2, new PageSize(200, 200)));
        try (Document doc = new Document(new ByteArrayInputStream(out.toByteArray()))) {
            assertEquals(2, doc.getPages().size());
            Page first = doc.getPages().get(1);
            String ops = content(first);
            assertTrue(ops.contains("0.5000 0.0000 0.0000 0.5000 0.0000 100.0000 cm"));
            assertTrue(ops.contains("0.5000 0.0000 0.0000 0.5000 100.0000 100.0000 cm"));
            assertTrue(ops.contains("0.5000 0.0000 0.0000 0.5000 0.0000 0.0000 cm"));
            assertTrue(ops.contains("0.5000 0.0000 0.0000 0.5000 100.0000 0.0000 cm"));
            for (int i = 1; i <= 4; i++) assertTrue(form(first, "FmN" + i).contains("0." + i + " g"));
            Page second = doc.getPages().get(2);
            assertTrue(form(second, "FmN1").contains("0.5 g"));
            assertNull(second.getResources().getXObjects().get(PdfName.of("FmN2")));
        }
    }

    @Test void parallelSourcesUseCorrespondingPagesAndKeepMissingSlotBlank() throws Exception {
        byte[] first = source("0.1"), second = source("0.2", "0.3");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(new PdfFileEditor().makeNUp(new ByteArrayInputStream[] {
                new ByteArrayInputStream(first), new ByteArrayInputStream(second)}, out, true));
        try (Document doc = new Document(new ByteArrayInputStream(out.toByteArray()))) {
            assertEquals(2, doc.getPages().size());
            Page page1 = doc.getPages().get(1), page2 = doc.getPages().get(2);
            assertEquals(400, page1.getRect().getWidth(), .01);
            assertEquals(200, page1.getRect().getHeight(), .01);
            assertTrue(form(page1, "FmN1").contains("0.1 g"));
            assertTrue(form(page1, "FmN2").contains("0.2 g"));
            assertTrue(content(page1).contains("1.0000 0.0000 0.0000 1.0000 200.0000 0.0000 cm"));
            assertNull(page2.getResources().getXObjects().get(PdfName.of("FmN1")));
            assertTrue(form(page2, "FmN2").contains("0.3 g"));
        }
    }

    private static byte[] source(String... shades) throws Exception {
        try (Document doc = new Document()) {
            for (String shade : shades) {
                Page page = doc.getPages().add();
                page.setPageSize(200, 200);
                page.appendToContentStream((shade + " g 0 0 30 30 re f\n").getBytes(StandardCharsets.US_ASCII));
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static PdfBase resolve(PdfBase value) throws Exception {
        return value instanceof PdfObjectReference ? ((PdfObjectReference) value).dereference() : value;
    }

    private static String form(Page page, String name) throws Exception {
        PdfDictionary objects = page.getResources().getXObjects();
        PdfStream stream = (PdfStream) resolve(objects.get(PdfName.of(name)));
        assertNotNull(stream, name);
        return new String(stream.getDecodedData(), StandardCharsets.US_ASCII);
    }

    private static String content(Page page) throws Exception {
        PdfBase value = resolve(page.getRawContents());
        if (value instanceof PdfStream) return new String(((PdfStream) value).getDecodedData(), StandardCharsets.US_ASCII);
        StringBuilder all = new StringBuilder();
        PdfArray array = (PdfArray) value;
        for (int i = 0; i < array.size(); i++) {
            all.append(new String(((PdfStream) resolve(array.get(i))).getDecodedData(), StandardCharsets.US_ASCII));
        }
        return all.toString();
    }
}
