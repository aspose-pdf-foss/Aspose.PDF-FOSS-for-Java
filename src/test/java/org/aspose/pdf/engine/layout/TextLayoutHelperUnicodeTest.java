package org.aspose.pdf.engine.layout;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TextLayoutHelperUnicodeTest {
    @Test
    void wrapsLongCjkWordsAndPreservesSupplementaryCharacters() {
        String text = "\u4e2d\u6587\u4e2d\u6587\u4e2d\u6587\ud840\udc00\u4e2d";
        List<String> lines = TextLayoutHelper.wrapText(text, "Helvetica", 10, 30);
        assertTrue(lines.size() > 1);
        assertEquals(text, String.join("", lines));
        for (String line : lines) {
            assertTrue(TextLayoutHelper.measureTextWidth(line, "Helvetica", 10) <= 30);
            assertFalse(Character.isLowSurrogate(line.charAt(0)));
            assertFalse(Character.isHighSurrogate(line.charAt(line.length() - 1)));
        }
    }
    @Test
    void crlfAfterWrappedWordDoesNotCreateAnExtraLine() {
        String text = "\u4e2d\u6587\u4e2d\u6587 ";
        List<String> expected = TextLayoutHelper.wrapText(text + "\nNEXT", "Helvetica", 10, 30);
        assertEquals(expected, TextLayoutHelper.wrapText(text + "\r\nNEXT", "Helvetica", 10, 30));
        assertEquals(expected, TextLayoutHelper.wrapText(text + "\rNEXT", "Helvetica", 10, 30));
        assertEquals(3, expected.size());
    }
    @Test
    void defaultTextPaginatesAtReferenceLineCount() throws Exception {
        StringBuilder text = new StringBuilder();
        for (int i = 1; i <= 70; i++) {
            if (i > 1) text.append("\r\n");
            text.append("Line ").append(i);
        }
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (org.aspose.pdf.Document document = new org.aspose.pdf.Document()) {
            org.aspose.pdf.Page page = document.getPages().add();
            page.getParagraphs().add(new org.aspose.pdf.text.TextFragment(text.toString()));
            document.save(bytes);
        }
        try (org.aspose.pdf.Document document = new org.aspose.pdf.Document(
                new java.io.ByteArrayInputStream(bytes.toByteArray()))) {
            assertEquals(2, document.getPages().size());
            org.aspose.pdf.text.TextAbsorber first = new org.aspose.pdf.text.TextAbsorber();
            org.aspose.pdf.text.TextAbsorber second = new org.aspose.pdf.text.TextAbsorber();
            first.visit(document.getPages().get(1));
            second.visit(document.getPages().get(2));
            assertTrue(first.getText().contains("Line 69"));
            assertFalse(first.getText().contains("Line 70"));
            assertTrue(second.getText().contains("Line 70"));
        }
    }
    @Test
    void explicitAndImplicitTenPointTextHaveSameLeading() throws Exception {
        double[] positions = new double[2];
        for (int explicit = 0; explicit < 2; explicit++) {
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            try (org.aspose.pdf.Document document = new org.aspose.pdf.Document()) {
                org.aspose.pdf.Page page = document.getPages().add();
                org.aspose.pdf.text.TextFragment text = new org.aspose.pdf.text.TextFragment("alpha\nbeta");
                if (explicit == 1) text.getTextState().setFontSize(10);
                page.getParagraphs().add(text);
                document.save(bytes);
            }
            try (org.aspose.pdf.Document document = new org.aspose.pdf.Document(
                    new java.io.ByteArrayInputStream(bytes.toByteArray()))) {
                org.aspose.pdf.text.TextFragmentAbsorber alpha = new org.aspose.pdf.text.TextFragmentAbsorber("alpha");
                org.aspose.pdf.text.TextFragmentAbsorber beta = new org.aspose.pdf.text.TextFragmentAbsorber("beta");
                alpha.visit(document.getPages().get(1));
                beta.visit(document.getPages().get(1));
                positions[explicit] = alpha.getTextFragments().get(1).getPosition().getYIndent()
                        - beta.getTextFragments().get(1).getPosition().getYIndent();
            }
        }
        assertEquals(10, positions[0], 0.1);
        assertEquals(positions[0], positions[1], 0.1);
    }
}
