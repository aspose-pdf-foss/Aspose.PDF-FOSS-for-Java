package org.aspose.pdf.tests;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.text.Position;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextBuilder;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextAbsorberPageCoordinatesTest {
    @Test
    void searchesAndExcludesInPageCoordinates() throws Exception {
        try (Document document = new Document()) {
            Page page = makePage(document);
            Rectangle area = new Rectangle(140, -120, 250, -80);

            TextAbsorber included = new TextAbsorber();
            included.getTextSearchOptions().setRectangle(area);
            included.visit(page);
            assertTrue(included.getText().contains("Inside"));

            TextAbsorber excluded = new TextAbsorber();
            excluded.getTextSearchOptions().setExcludeRectangles(new Rectangle[] {area});
            excluded.visit(page);
            assertEquals("", excluded.getText());
        }
    }

    @Test
    void pageBoundsAndSearchAreaMustIntersect() throws Exception {
        try (Document document = new Document()) {
            Page page = makePage(document);
            for (Rectangle area : new Rectangle[] {
                    new Rectangle(600, 300, 700, 400),
                    new Rectangle(500, -120, 600, -80)}) {
                TextAbsorber absorber = new TextAbsorber();
                absorber.getTextSearchOptions().setLimitToPageBounds(true);
                absorber.getTextSearchOptions().setRectangle(area);
                absorber.visit(page);
                assertEquals("", absorber.getText());
            }
        }
    }

    private static Page makePage(Document document) throws Exception {
        Page page = document.getPages().add();
        Rectangle box = new Rectangle(100, -200, 500, 200);
        page.setMediaBox(box);
        page.setCropBox(box);
        TextFragment fragment = new TextFragment("Inside");
        fragment.setPosition(new Position(150, -100));
        new TextBuilder(page).appendText(fragment);
        return page;
    }
}
