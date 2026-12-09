package org.aspose.pdf.tests;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Direction;
import org.aspose.pdf.Document;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Viewer reading direction is stored in the document catalog. */
class DocumentDirectionTest {
    @Test
    void newDocumentAndLoadedDocumentPreserveDirectionAndPreferences() throws Exception {
        byte[] first;
        try (Document document = new Document()) {
            document.getPages().add();
            assertEquals(Direction.L2R, document.getDirection());
            document.setDirection(Direction.R2L);
            document.setHideMenubar(true);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            first = output.toByteArray();
        }
        byte[] second;
        try (Document document = new Document(new ByteArrayInputStream(first))) {
            assertEquals(Direction.R2L, document.getDirection());
            assertTrue(document.getHideMenubar());
            document.setDirection(Direction.L2R);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            second = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(second))) {
            assertEquals(Direction.L2R, document.getDirection());
            assertTrue(document.getHideMenubar());
            assertThrows(IllegalArgumentException.class, () -> document.setDirection(null));
        }
    }
}
