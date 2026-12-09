package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.operators.MoveTo;
import org.aspose.pdf.operators.LineTo;
import org.aspose.pdf.operators.Stroke;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmptyPageHeaderFooterTest {
    @Test
    void furnitureOnEmptyPagesPreservesExistingOperators() throws Exception {
        byte[] bytes;
        try (Document document = new Document(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            HeaderFooter header = new HeaderFooter();
            header.getParagraphs().add(new TextFragment("Header on empty page"));
            HeaderFooter footer = new HeaderFooter();
            footer.getParagraphs().add(new TextFragment("Footer on empty page"));
            for (int i = 0; i < 2; i++) {
                Page page = document.getPages().add();
                page.setHeader(header);
                page.setFooter(footer);
                page.getContents().add(new MoveTo(10, 20));
                page.getContents().add(new LineTo(30, 40));
                page.getContents().add(new Stroke());
            }
            document.save(out);
            bytes = out.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(bytes))) {
            assertEquals(2, document.getPages().size());
            for (Page page : document.getPages()) {
                TextAbsorber text = new TextAbsorber();
                page.accept(text);
                assertTrue(text.getText().contains("Header on empty page"));
                assertTrue(text.getText().contains("Footer on empty page"));
                boolean foundLine = false;
                for (Operator operator : page.getContents()) {
                    if (operator instanceof LineTo) foundLine = true;
                }
                assertTrue(foundLine, "Existing page drawing must remain");
            }
        }
    }
}
