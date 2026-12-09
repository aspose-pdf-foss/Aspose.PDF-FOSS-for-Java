package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.aspose.pdf.text.TextState;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlFragmentTextStateTest {
    @Test void explicitDefaultFontSizeSurvivesSaving() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            HtmlFragment fragment = new HtmlFragment("<p>styled html text</p>");
            TextState state = new TextState(); state.setFontSize(17); fragment.setTextState(state);
            document.getPages().add().getParagraphs().add(fragment); document.save(bytes);
        }
        try (Document document = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("styled html text");
            document.getPages().get(1).accept(absorber);
            assertTrue(absorber.getTextFragments().getCount() > 0);
            assertEquals(17, absorber.getTextFragments().get(1).getTextState().getFontSize(), 0.01);
        }
    }
    @Test void htmlParagraphsInPercentWidthTableRemainVisible() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add(); Table table = new Table(); table.setColumnWidths("100%");
            Cell cell = table.getRows().add().getCells().add();
            cell.getParagraphs().add(new HtmlFragment("<p>First cell line</p>"));
            cell.getParagraphs().add(new HtmlFragment("<p>Second cell line</p>"));
            page.getParagraphs().add(table); document.save(bytes);
        }
        try (Document document = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            TextFragmentAbsorber first = new TextFragmentAbsorber("First cell line");
            TextFragmentAbsorber second = new TextFragmentAbsorber("Second cell line");
            Page page = document.getPages().get(1); page.accept(first); page.accept(second);
            assertEquals(1, first.getTextFragments().getCount()); assertEquals(1, second.getTextFragments().getCount());
            assertTrue(first.getTextFragments().get(1).getRectangle().getLLY()
                    > second.getTextFragments().get(1).getRectangle().getLLY());
        }
    }
}
