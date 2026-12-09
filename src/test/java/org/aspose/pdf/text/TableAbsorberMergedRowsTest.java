package org.aspose.pdf.text;

import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TableAbsorberMergedRowsTest {
    @Test void tablesAtSameHeightAreOrderedLeftToRight() throws Exception {
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            String rightFirst = "200 0 80 80 re S 200 40 m 280 40 l S 240 0 m 240 80 l S "
                    + "0 0 80 80 re S 0 40 m 80 40 l S 40 0 m 40 80 l S";
            page.appendToContentStream(rightFirst.getBytes(StandardCharsets.US_ASCII));
            TextFragment text = new TextFragment("text");
            text.setPosition(new Position(5, 5));
            new TextBuilder(page).appendText(text);
            TableAbsorber absorber = new TableAbsorber();
            absorber.visit(page);
            assertEquals(2, absorber.getTableList().size());
            assertEquals(0.0, absorber.getTableList().get(0).getRectangle().getLLX(), 0.1);
        }
    }

    @Test void fullySpannedBandsDoNotCreateEmptyRows() throws Exception {
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            String grid = "0 0 m 160 0 l S 0 20 m 160 20 l S 0 80 m 160 80 l S "
                    + "0 40 m 2 40 l S 0 60 m 2 60 l S "
                    + "0 0 m 0 80 l S 40 0 m 40 80 l S 80 0 m 80 80 l S "
                    + "120 0 m 120 80 l S 160 0 m 160 80 l S";
            page.appendToContentStream(grid.getBytes(StandardCharsets.US_ASCII));
            TextFragment text = new TextFragment("header");
            text.setPosition(new Position(5, 5));
            new TextBuilder(page).appendText(text);
            TableAbsorber absorber = new TableAbsorber();
            absorber.visit(page);
            assertEquals(1, absorber.getTableList().size());
            assertEquals(2, absorber.getTableList().get(0).getRowList().size());
            for (AbsorbedRow row : absorber.getTableList().get(0).getRowList()) {
                assertEquals(4, row.getCellList().size());
            }
        }
    }
}
