package org.aspose.pdf.text;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.Rotation;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TextRectangleClippingTest {
    @Test void emptySearchClipsPartiallyCoveredFragment() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment text = new TextFragment("Windows 95 Users");
            text.getTextState().setFontName("Courier");
            text.getTextState().setFontSize(12);
            text.setPosition(new Position(100, 700));
            new TextBuilder(page).appendText(text);
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            absorber.getTextSearchOptions().setRectangle(new Rectangle(121.5, 690, 300, 720));
            absorber.visit(page);
            assertEquals(1, absorber.getTextFragments().getCount());
            assertEquals("dows 95 Users", absorber.getTextFragments().get(1).getText());
        }
    }

    @Test void rectangleExcludingFragmentReturnsNoText() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment text = new TextFragment("outside");
            text.setPosition(new Position(100, 700));
            new TextBuilder(page).appendText(text);
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            absorber.getTextSearchOptions().setRectangle(new Rectangle(0, 0, 50, 50));
            absorber.visit(page);
            assertEquals(0, absorber.getTextFragments().getCount());
        }
    }

    @Test void displayedAreaSelectsAndDeletesTextOnRotatedPages() throws Exception {
        for (Rotation rotation : new Rotation[]{Rotation.on90, Rotation.on180, Rotation.on270}) {
            try (Document document = new Document()) {
                Page page = document.getPages().add();
                page.setCropBox(new Rectangle(30, 40, 400, 700));
                page.setRotate(rotation);
                TextFragment text = new TextFragment("selected");
                text.setPosition(new Position(100, 300));
                new TextBuilder(page).appendText(text);
                TextFragmentAbsorber all = new TextFragmentAbsorber();
                all.visit(page);
                Rectangle raw = all.getTextFragments().get(1).getRectangle();
                Rectangle box = page.getCropBox();
                Rectangle display;
                switch (rotation) {
                    case on90:
                        display = new Rectangle(raw.getLLY() - box.getLLY(), box.getURX() - raw.getURX(),
                                raw.getURY() - box.getLLY(), box.getURX() - raw.getLLX());
                        break;
                    case on180:
                        display = new Rectangle(box.getURX() - raw.getURX(), box.getURY() - raw.getURY(),
                                box.getURX() - raw.getLLX(), box.getURY() - raw.getLLY());
                        break;
                    default:
                        display = new Rectangle(box.getURY() - raw.getURY(), raw.getLLX() - box.getLLX(),
                                box.getURY() - raw.getLLY(), raw.getURX() - box.getLLX());
                }
                TextFragmentAbsorber exact = new TextFragmentAbsorber("selected");
                exact.getTextSearchOptions().setRectangle(display);
                exact.visit(page);
                assertEquals(1, exact.getTextFragments().size(), rotation.toString());
                TextFragmentAbsorber excluded = new TextFragmentAbsorber("selected");
                excluded.getTextSearchOptions().setExcludeRectangles(new Rectangle[]{display});
                excluded.visit(page);
                assertEquals(0, excluded.getTextFragments().size(), rotation.toString());
                TextFragmentAbsorber selected = new TextFragmentAbsorber();
                selected.getTextSearchOptions().setRectangle(display);
                selected.visit(page);
                assertEquals(1, selected.getTextFragments().size(), rotation.toString());
                selected.getTextFragments().get(1).setText("");
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                document.save(bytes);
                try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                    TextFragmentAbsorber check = new TextFragmentAbsorber("selected");
                    check.visit(reopened.getPages().get(1));
                    assertEquals(0, check.getTextFragments().size(), rotation.toString());
                }
            }
        }
    }
}
