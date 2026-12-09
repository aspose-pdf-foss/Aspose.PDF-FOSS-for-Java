package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FloatingBoxMarginLayoutTest {
    @Test
    void boxMarginDoesNotDuplicatePageMargin() throws Exception {
        try (Document document = new Document(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.getPageInfo().setMargin(new PageInfo.MarginInfo(72, 72, 72, 72));
            Page page = document.getPages().add();
            FloatingBox box = new FloatingBox();
            box.setMargin(new MarginInfo(72, 72, 72, 72));
            box.getParagraphs().add(new TextFragment("Box content"));
            page.getParagraphs().add(box);
            document.save(out);
            try (Document reopened = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                TextFragmentAbsorber absorber = new TextFragmentAbsorber("Box content");
                reopened.getPages().get(1).accept(absorber);
                assertEquals(1, absorber.getTextFragments().size());
                assertEquals(72, absorber.getTextFragments().get(1).getPosition().getXIndent(), 0.1);
            }
        }
    }
}
