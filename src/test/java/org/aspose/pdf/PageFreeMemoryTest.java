package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.operators.SetRGBColor;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PageFreeMemoryTest {
    @Test
    void preservesEditsBeforeAndAfterReleasingTheParsedOperators() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.getContents().add(new SetRGBColor(1, 0, 0));
            page.freeMemory();
            assertEquals(1, page.getContents().size());
            page.getContents().add(new SetRGBColor(0, 0, 1));
            document.save(out);
        }
        try (Document document = new Document(new ByteArrayInputStream(out.toByteArray()))) {
            assertEquals(2, document.getPages().get(1).getContents().size());
        }
    }

    @Test
    void doesNotDiscardSuppressedChanges() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            OperatorCollection operators = page.getContents();
            operators.suppressUpdate();
            operators.add(new SetRGBColor(1, 0, 0));
            assertThrows(IllegalStateException.class, page::freeMemory);
            operators.resumeUpdate();
            page.freeMemory();
            assertEquals(1, page.getContents().size());
        }
    }
}
