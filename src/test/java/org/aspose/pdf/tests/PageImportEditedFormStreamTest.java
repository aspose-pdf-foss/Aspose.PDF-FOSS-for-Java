package org.aspose.pdf.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.aspose.pdf.Document;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;

class PageImportEditedFormStreamTest {
    @Test
    void importPageAfterEditingFormText_preservesEditedContent() throws Exception {
        assertEditedPageImport(pdfWithText(true));
    }

    @Test
    void importPageAfterEditingPageText_preservesEditedContent() throws Exception {
        assertEditedPageImport(pdfWithText(false));
    }

    private static void assertEditedPageImport(byte[] original) throws Exception {
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        try (Document source = new Document(new ByteArrayInputStream(original));
             Document target = new Document()) {
            TextFragmentAbsorber found = new TextFragmentAbsorber("hello");
            found.visit(source.getPages().get(1));
            assertEquals(1, found.getTextFragments().getCount());
            found.getTextFragments().get(1).setText("Greetings");
            target.getPages().add(source.getPages().get(1));
            target.save(result);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(result.toByteArray()))) {
            TextAbsorber text = new TextAbsorber();
            text.visit(reopened.getPages().get(1));
            assertTrue(text.getText().contains("Greetings"));
            assertFalse(text.getText().contains("hello"));
        }
    }

    private static byte[] pdfWithText(boolean nested) throws Exception {
        String form = "BT /F1 12 Tf 20 40 Td (hello) Tj ET\n";
        String page = nested ? "q /Fm0 Do Q\n" : form;
        String resources = nested ? "/XObject << /Fm0 4 0 R >>" : "/Font << /F1 5 0 R >>";
        String[] objects = {
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 200] "
                    + "/Resources << " + resources + " >> /Contents 6 0 R >>",
            "<< /Type /XObject /Subtype /Form /BBox [0 0 200 200] "
                    + "/Resources << /Font << /F1 5 0 R >> >> /Length " + form.length()
                    + " >>\nstream\n" + form + "endstream",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
            "<< /Length " + page.length() + " >>\nstream\n" + page + "endstream"
        };
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write("%PDF-1.4\n".getBytes(StandardCharsets.US_ASCII));
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.length; i++) {
            offsets.add(out.size());
            out.write(((i + 1) + " 0 obj\n" + objects[i] + "\nendobj\n")
                    .getBytes(StandardCharsets.US_ASCII));
        }
        int xref = out.size();
        out.write(("xref\n0 " + (objects.length + 1) + "\n0000000000 65535 f \n")
                .getBytes(StandardCharsets.US_ASCII));
        for (int offset : offsets) {
            out.write(String.format(Locale.ROOT, "%010d 00000 n \n", offset)
                    .getBytes(StandardCharsets.US_ASCII));
        }
        out.write(("trailer\n<< /Size " + (objects.length + 1) + " /Root 1 0 R >>\nstartxref\n"
                + xref + "\n%%EOF\n").getBytes(StandardCharsets.US_ASCII));
        return out.toByteArray();
    }
}
