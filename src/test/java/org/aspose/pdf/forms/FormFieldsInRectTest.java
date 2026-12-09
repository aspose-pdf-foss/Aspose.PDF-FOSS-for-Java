package org.aspose.pdf.forms;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FormFieldsInRectTest {
    @Test
    void returnsFullyContainedFieldsInFormOrder() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextBoxField first = new TextBoxField(page, new Rectangle(1, 1, 4, 4));
            first.setPartialName("first");
            TextBoxField outside = new TextBoxField(page, new Rectangle(9, 9, 12, 12));
            outside.setPartialName("partial");
            TextBoxField second = new TextBoxField(page, new Rectangle(0, 0, 10, 10));
            second.setPartialName("second");
            document.getForm().add(first);
            document.getForm().add(outside);
            document.getForm().add(second);
            Field[] found = document.getForm().getFieldsInRect(new Rectangle(0, 0, 10, 10));
            assertEquals(2, found.length);
            assertEquals("first", found[0].getPartialName());
            assertEquals("second", found[1].getPartialName());
            assertThrows(IllegalArgumentException.class, () -> document.getForm().getFieldsInRect(null));
        }
    }
}
