package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DocumentInfoCustomPropertyTest {
    @Test
    void customPropertiesSurviveSavingAndCanBeRemoved() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            document.getPages().add();
            DocumentInfo info = document.getInfo();
            info.set_Item("CustomKey", "Custom value");
            assertTrue(info.containsKey("CustomKey"));
            assertEquals("Custom value", info.get_Item("CustomKey"));
            document.save(output);
        }
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            DocumentInfo info = document.getInfo();
            assertEquals("Custom value", info.get_Item("CustomKey"));
            info.set_Item("CustomKey", null);
            assertFalse(info.containsKey("CustomKey"));
        }
    }
}
