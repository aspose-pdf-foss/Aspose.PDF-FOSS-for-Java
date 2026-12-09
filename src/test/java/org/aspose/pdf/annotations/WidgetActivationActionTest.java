package org.aspose.pdf.annotations;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.SubmitFormAction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WidgetActivationActionTest {
    @Test
    void setsReadsAndRemovesActivationAction() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            WidgetAnnotation widget = new WidgetAnnotation(page, new Rectangle(0, 0, 10, 10));
            assertNull(widget.getOnActivated());
            widget.setOnActivated(new SubmitFormAction("https://example.test/submit"));
            SubmitFormAction action = assertInstanceOf(SubmitFormAction.class, widget.getOnActivated());
            assertEquals("https://example.test/submit", action.getUrl());
            widget.setOnActivated(null);
            assertNull(widget.getOnActivated());
        }
    }
}
