package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HeadingWrappingTest {
    @Test void longHeadingWrapsAndAdvancesFollowingParagraph() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            Heading heading = new Heading(1);
            heading.setText("Heading text must wrap within the page margins and remain readable after saving. "
                    + "This second sentence ensures that the heading requires multiple lines in the document.");
            page.getPageInfo().setWidth(300); page.getPageInfo().setHeight(500);
            page.getPageInfo().setMargin(new MarginInfo(40, 40, 40, 40));
            page.getParagraphs().add(heading); page.getParagraphs().add(new TextFragment("AFTER HEADING"));
            document.save(bytes);
        }
        try (Document document = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            Page page = document.getPages().get(1);
            TextAbsorber all = new TextAbsorber(); page.accept(all);
            assertTrue(all.getText().replaceAll("\\s+", " ").contains("heading requires multiple lines"));
            TextFragmentAbsorber before = new TextFragmentAbsorber("document."); page.accept(before);
            TextFragmentAbsorber after = new TextFragmentAbsorber("AFTER HEADING"); page.accept(after);
            assertTrue(before.getTextFragments().getCount() > 0);
            assertTrue(after.getTextFragments().getCount() > 0);
            assertTrue(after.getTextFragments().get(1).getRectangle().getURY()
                    < before.getTextFragments().get(1).getRectangle().getURY());
            TextFragmentAbsorber fragments = new TextFragmentAbsorber(); page.accept(fragments);
            for (TextFragment f : fragments.getTextFragments())
                assertTrue(f.getRectangle().getURX() <= page.getRect().getWidth() - 40 + 1);
        }
    }
}
