package org.aspose.pdf.text;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CropOriginConsistencyTest {

    @Test
    void croppingDoesNotMoveTextInPageUserSpace() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment text = new TextFragment("MARKER");
            text.setPosition(new Position(100, 300));
            new TextBuilder(page).appendText(text);

            TextFragmentAbsorber before = new TextFragmentAbsorber("MARKER");
            page.accept(before);
            assertEquals(1, before.getTextFragments().size());
            Position expected = before.getTextFragments().get(1).getPosition();

            page.setCropBox(new Rectangle(30, 40, 400, 700));
            TextFragmentAbsorber after = new TextFragmentAbsorber("MARKER");
            page.accept(after);
            assertEquals(1, after.getTextFragments().size());
            Position actual = after.getTextFragments().get(1).getPosition();
            assertEquals(expected.getXIndent(), actual.getXIndent(), 0.001);
            assertEquals(expected.getYIndent(), actual.getYIndent(), 0.001);

            TextSearchOptions options = new TextSearchOptions(new Rectangle(95, 285, 180, 325));
            TextFragmentAbsorber area = new TextFragmentAbsorber("MARKER", options);
            page.accept(area);
            assertEquals(1, area.getTextFragments().size());
        }
    }
}
