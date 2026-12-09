package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlNestedListRecoveryTest {
    @Test void listChildrenOutsideListItemsRemainVisibleAndIndented() throws Exception {
        String html = "<ul><li>Alpha</li><ul><li>Beta</li></ul>"
                + "<ul><ul><li>Gamma</li></ul></ul></ul><p>After</p>";
        byte[] pdf = convert(html);
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            double previous = Double.NEGATIVE_INFINITY;
            for (String word : new String[] {"Alpha", "Beta", "Gamma"}) {
                TextFragmentAbsorber found = new TextFragmentAbsorber(word);
                found.visit(doc.getPages().get(1));
                assertEquals(1, found.getTextFragments().size());
                double x = found.getTextFragments().get(1).getPosition().getXIndent();
                assertTrue(x > previous, word + " must be progressively indented");
                previous = x;
            }
            TextFragmentAbsorber after = new TextFragmentAbsorber("After");
            after.visit(doc.getPages().get(1));
            assertEquals(1, after.getTextFragments().size());
        }
    }

    @Test void syntheticListHostDoesNotConsumeOrderedListNumber() throws Exception {
        String html = "<ol start='4'><ul><li>Nested</li></ul><li>First</li><li>Second</li></ol>";
        try (Document doc = new Document(new ByteArrayInputStream(convert(html)))) {
            TextAbsorber text = new TextAbsorber(); text.visit(doc.getPages().get(1));
            String content = text.getText();
            assertTrue(content.contains("Nested"));
            assertTrue(content.contains("4."));
            assertTrue(content.contains("5."));
            assertFalse(content.contains("6."));
        }
    }

    @Test void hiddenNestedListDoesNotReappearDuringRecovery() throws Exception {
        String html = "<ul><li>Alpha</li><ul style='display:none'><li>Hidden</li></ul>"
                + "<li>Omega</li></ul>";
        try (Document doc = new Document(new ByteArrayInputStream(convert(html)))) {
            TextAbsorber text = new TextAbsorber(); text.visit(doc.getPages().get(1));
            assertTrue(text.getText().contains("Alpha"));
            assertTrue(text.getText().contains("Omega"));
            assertFalse(text.getText().contains("Hidden"));
        }
    }

    private static byte[] convert(String html) throws Exception {
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
                new HtmlLoadOptions()); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.save(out); return out.toByteArray();
        }
    }
}
