package org.aspose.pdf.tests;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.text.Position;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextBuilder;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextAbsorberIndentationTest {
    @Test
    void pageMarginDoesNotBecomeTextButActualLeadingSpacesRemain() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment fragment = new TextFragment("  Page: (1/ 1)");
            fragment.setPosition(new Position(100, 700));
            new TextBuilder(page).appendText(fragment);
            document.save(bytes);
        }
        try (Document document = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            TextAbsorber absorber = new TextAbsorber();
            absorber.visit(document);
            assertEquals("  Page: (1/ 1)", absorber.getText());
        }
    }

    @Test
    void relativeIndentationOnLaterLinesIsRetained() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextBuilder builder = new TextBuilder(page);
            TextFragment first = new TextFragment("First");
            first.setPosition(new Position(100, 700));
            builder.appendText(first);
            TextFragment second = new TextFragment("Indented");
            second.setPosition(new Position(150, 680));
            builder.appendText(second);
            document.save(bytes);
        }
        try (Document document = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            TextAbsorber absorber = new TextAbsorber();
            absorber.visit(document);
            String text = absorber.getText();
            assertTrue(text.startsWith("First\n  "), text);
            assertTrue(text.endsWith("Indented"), text);
        }
    }
}
