package org.aspose.pdf;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DocumentOpenActionTest {
    @Test
    void supportsActionAndDestinationForms() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            document.setOpenAction(new GoToAction(page));
            assertInstanceOf(GoToAction.class, document.getOpenAction());
            document.setOpenAction(new XYZExplicitDestination(page, 0, 100, 1));
            assertInstanceOf(XYZExplicitDestination.class, document.getOpenAction());
            document.setOpenAction(new NamedDestination(document, "chapter"));
            assertEquals("chapter", assertInstanceOf(NamedDestination.class, document.getOpenAction()).getName());
            document.setOpenAction(null);
            assertNull(document.getOpenAction());
        }
    }
}
