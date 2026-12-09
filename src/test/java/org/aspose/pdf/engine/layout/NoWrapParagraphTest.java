package org.aspose.pdf.engine.layout;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.aspose.pdf.OperatorCollection;
import org.aspose.pdf.Page;
import org.aspose.pdf.text.TextFormattingOptions;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NoWrapParagraphTest {
    @Test
    void longLinesRespectExplicitBreaksAndDoNotClipFollowingParagraph() throws Exception {
        String first = "First line ".repeat(12).trim();
        String second = "Second line ".repeat(12).trim();
        byte[] pdf;
        try (Document document = new Document(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Page page = document.getPages().add();
            TextFragment paragraph = new TextFragment(first + "\n" + second);
            paragraph.getTextState().setFormattingOptions(new TextFormattingOptions(
                    TextFormattingOptions.WordWrapMode.NoWrap));
            page.getParagraphs().add(paragraph);
            page.getParagraphs().add(new TextFragment("AFTER PARAGRAPH"));
            document.save(out);
            pdf = out.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(pdf))) {
            Page page = document.getPages().get(1);
            TextFragmentAbsorber finder = new TextFragmentAbsorber();
            finder.visit(page);
            assertEquals(3, finder.getTextFragments().size());
            assertEquals(first, finder.getTextFragments().get(1).getText());
            assertEquals(second, finder.getTextFragments().get(2).getText());
            assertEquals("AFTER PARAGRAPH", finder.getTextFragments().get(3).getText());
            assertTrue(finder.getTextFragments().get(1).getPosition().getYIndent()
                    > finder.getTextFragments().get(2).getPosition().getYIndent());
            assertTrue(finder.getTextFragments().get(2).getPosition().getYIndent()
                    > finder.getTextFragments().get(3).getPosition().getYIndent());
            OperatorCollection operators = page.getContents();
            int clips = 0, depth = 0;
            for (int i = 0; i < operators.size(); i++) {
                String op = operators.getAt(i).toString().trim();
                if (op.equals("q")) depth++;
                else if (op.equals("Q")) depth--;
                else if (op.equals("W")) { assertTrue(depth > 0); clips++; }
                assertTrue(depth >= 0);
            }
            assertEquals(2, clips);
            assertEquals(0, depth);
        }
    }
}
