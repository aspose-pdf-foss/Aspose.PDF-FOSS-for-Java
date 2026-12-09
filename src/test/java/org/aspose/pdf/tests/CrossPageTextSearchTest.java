package org.aspose.pdf.tests;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.text.Position;
import org.aspose.pdf.text.TextBuilder;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.aspose.pdf.text.TextSearchOptions;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CrossPageTextSearchTest {
    @Test void regexPreservesPageBoundaryAndSubstring() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            for (String text : new String[] {"prefix alpha", "beta suffix"}) {
                Page page = document.getPages().add();
                TextFragment fragment = new TextFragment(text);
                fragment.getTextState().setFontName("Helvetica");
                fragment.setPosition(new Position(100, 700));
                new TextBuilder(page).appendText(fragment);
            }
            document.save(bytes);
        }
        try (Document document = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("alpha\\s+beta");
            absorber.setTextSearchOptions(new TextSearchOptions(true));
            absorber.visit(document);
            assertEquals(1, absorber.getTextFragments().getCount());
            assertEquals("alpha\nbeta", absorber.getTextFragments().get(1).getText());
        }
    }

    @Test void replaceCrossPageMatchWritesBothPagesAndKeepsNeighbours() throws Exception {
        ByteArrayOutputStream source = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            for (String text : new String[] {"prefix alpha", "beta suffix"}) {
                Page page = document.getPages().add();
                TextFragment fragment = new TextFragment(text);
                fragment.getTextState().setFontName("Helvetica");
                fragment.setPosition(new Position(100, 700));
                new TextBuilder(page).appendText(fragment);
            }
            document.save(source);
        }
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        try (Document document = new Document(new ByteArrayInputStream(source.toByteArray()))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("alpha\\s+beta", new TextSearchOptions(true));
            absorber.visit(document);
            assertEquals(1, absorber.getTextFragments().size());
            absorber.getTextFragments().get(1).setText("changed");
            document.save(result);
        }
        try (Document document = new Document(new ByteArrayInputStream(result.toByteArray()))) {
            TextAbsorber first = new TextAbsorber();
            document.getPages().get(1).accept(first);
            TextAbsorber second = new TextAbsorber();
            document.getPages().get(2).accept(second);
            assertTrue(first.getText().contains("prefix"));
            assertTrue(first.getText().contains("changed"));
            assertFalse(first.getText().contains("alpha"));
            assertTrue(second.getText().contains("suffix"));
            assertFalse(second.getText().contains("beta"));
        }
    }
}
