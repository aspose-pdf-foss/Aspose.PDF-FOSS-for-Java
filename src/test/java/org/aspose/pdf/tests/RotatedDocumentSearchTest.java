package org.aspose.pdf.tests;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.text.Position;
import org.aspose.pdf.text.TextBuilder;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RotatedDocumentSearchTest {
    @Test
    void documentAndPageSearchReturnTheSameGeometry() throws Exception {
        for (int angle : new int[]{90, 180, 270}) {
            byte[] pdf;
            try (Document document = new Document(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                Page page = document.getPages().add();
                page.setMediaBox(new Rectangle(20, 30, 620, 872));
                page.setCropBox(new Rectangle(50, 70, 420, 730));
                page.setRotation(angle);
                TextFragment text = new TextFragment("SEARCH");
                text.setPosition(new Position(100, 300));
                new TextBuilder(page).appendText(text);
                document.save(out);
                pdf = out.toByteArray();
            }
            try (Document document = new Document(new ByteArrayInputStream(pdf))) {
                TextFragmentAbsorber pageResult = new TextFragmentAbsorber("SEARCH");
                pageResult.visit(document.getPages().get(1));
                TextFragmentAbsorber documentResult = new TextFragmentAbsorber("SEARCH");
                documentResult.visit(document);
                assertEquals(1, pageResult.getTextFragments().size());
                assertEquals(1, documentResult.getTextFragments().size());
                Rectangle pageRect = pageResult.getTextFragments().get(1).getRectangle();
                Rectangle documentRect = documentResult.getTextFragments().get(1).getRectangle();
                assertEquals(pageRect.getLLX(), documentRect.getLLX(), 0.001, "rotation " + angle);
                assertEquals(pageRect.getLLY(), documentRect.getLLY(), 0.001, "rotation " + angle);
                assertEquals(pageRect.getURX(), documentRect.getURX(), 0.001, "rotation " + angle);
                assertEquals(pageRect.getURY(), documentRect.getURY(), 0.001, "rotation " + angle);
            }
        }
    }
}
