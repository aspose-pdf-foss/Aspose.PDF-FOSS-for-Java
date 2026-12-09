package org.aspose.pdf.tests;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.aspose.pdf.Document;
import org.aspose.pdf.PageCollection;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DeepPageTreeTest {
    @Test void deeplyNestedIndirectPagesCanBeOpened() throws Exception {
        int depth = 3000;
        int pageNumber = depth + 2;
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        write(pdf, "%PDF-1.4\n");
        int[] offsets = new int[pageNumber + 1];
        offsets[1] = pdf.size();
        write(pdf, "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n");
        for (int id = 2; id < pageNumber; id++) {
            offsets[id] = pdf.size();
            write(pdf, id + " 0 obj << /Type /Pages /Count 1 /Kids [" + (id + 1)
                    + " 0 R] >> endobj\n");
        }
        offsets[pageNumber] = pdf.size();
        write(pdf, pageNumber + " 0 obj << /Type /Page /MediaBox [0 0 100 100] >> endobj\n");
        int xref = pdf.size();
        write(pdf, "xref\n0 " + offsets.length + "\n0000000000 65535 f \n");
        for (int id = 1; id < offsets.length; id++) {
            write(pdf, String.format(Locale.ROOT, "%010d 00000 n \n", offsets[id]));
        }
        write(pdf, "trailer << /Size " + offsets.length + " /Root 1 0 R >>\nstartxref\n"
                + xref + "\n%%EOF\n");
        try (Document document = new Document(new ByteArrayInputStream(pdf.toByteArray()))) {
            assertEquals(1, document.getPages().getCount());
        }
    }

    @Test void deepTreeDoesNotOverflow() {
        PdfDictionary root = node("Pages");
        PdfDictionary current = root;
        for (int i = 0; i < 12000; i++) {
            PdfDictionary next = node("Pages");
            PdfArray kids = new PdfArray();
            kids.add(next);
            current.set(PdfName.KIDS, kids);
            current = next;
        }
        PdfArray leaves = new PdfArray();
        leaves.add(node("Page"));
        current.set(PdfName.KIDS, leaves);
        assertEquals(1, new PageCollection(root, null).getCount());
    }

    @Test void cyclesAreIgnoredButRepeatedNodesRemainVisible() {
        PdfDictionary root = node("Pages");
        PdfDictionary branch = node("Pages");
        PdfArray rootKids = new PdfArray();
        rootKids.add(branch);
        rootKids.add(branch);
        root.set(PdfName.KIDS, rootKids);
        PdfArray branchKids = new PdfArray();
        branchKids.add(root);
        branchKids.add(node("Page"));
        branch.set(PdfName.KIDS, branchKids);
        assertEquals(2, new PageCollection(root, null).getCount());
    }

    private static PdfDictionary node(String type) {
        PdfDictionary node = new PdfDictionary();
        node.set(PdfName.TYPE, PdfName.of(type));
        return node;
    }

    private static void write(ByteArrayOutputStream output, String text) throws Exception {
        output.write(text.getBytes(StandardCharsets.US_ASCII));
    }
}
