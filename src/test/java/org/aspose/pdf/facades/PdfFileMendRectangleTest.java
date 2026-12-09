package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Color;
import org.aspose.pdf.Document;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Placement and spacing of rectangular facade text. */
class PdfFileMendRectangleTest {
    @Test void lineSpacingIsAttachedToItsOwnLineAndSurvivesSave() throws Exception {
        try (Document doc = new Document()) {
            doc.getPages().add();
            PdfFileMend mend = new PdfFileMend(doc);
            FormattedText text = new FormattedText("first", Color.getBlack(), FontStyle.TimesRoman,
                    EncodingType.Winansi, false, 10, 15);
            text.addNewLineText("second");
            text.addNewLineText("third", 5);
            text.addNewLineText("fourth");
            assertTrue(mend.addText(text, 1, 72, 140, 360, 360));
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                double a = y(reopened, "first"), b = y(reopened, "second");
                double c = y(reopened, "third"), d = y(reopened, "fourth");
                assertEquals(72, x(reopened, "first"), 0.01);
                assertEquals(27, a - b, 0.01);
                assertEquals(12, b - c, 0.01);
                assertEquals(17, c - d, 0.01);
            }
        }
    }

    @Test void wrappingRespectsWidthAndInvalidRectanglesAreRejected() throws Exception {
        try (Document doc = new Document()) {
            doc.getPages().add();
            PdfFileMend mend = new PdfFileMend(doc);
            mend.setWordWrap(true);
            mend.setWrapMode(WordWrapMode.ByWords);
            assertTrue(mend.addText(new FormattedText("alpha bravo charlie delta"), 1, 30, 500, 80, 600));
            assertFalse(mend.addText(new FormattedText("invalid"), 1, 80, 500, 30, 600));
            assertTrue(y(doc, "alpha") > y(doc, "delta"));
        }
    }

    @Disabled("Investigate Unicode font availability on CI runners")
    @Test void unicodeTextSurvivesSavingWithColorAndPosition() throws Exception {
        try (Document doc = new Document()) {
            doc.getPages().add();
            PdfFileMend mend = new PdfFileMend(doc);
            FormattedText text = new FormattedText("תירבע תקידב", Color.getBlue(), FontStyle.TimesRoman,
                    EncodingType.Winansi, false, 18);
            assertTrue(mend.addText(text, 1, 100, 500));
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                TextFragmentAbsorber found = new TextFragmentAbsorber("תירבע תקידב");
                reopened.getPages().get(1).accept(found);
                assertEquals(1, found.getTextFragments().size());
                assertEquals(100, found.getTextFragments().get(1).getPosition().getXIndent(), 0.1);
                assertEquals(1.0, found.getTextFragments().get(1).getTextState().getForegroundColor().getB(), 0.01);
                assertTrue(found.getTextFragments().get(1).getRectangle().getLLY() <= 500);
                assertTrue(found.getTextFragments().get(1).getRectangle().getURY() >= 500);
            }
        }
    }

    private static double y(Document doc, String value) throws Exception {
        TextFragmentAbsorber a = new TextFragmentAbsorber(value);
        a.visit(doc.getPages().get(1));
        assertTrue(a.getTextFragments().size() > 0, value);
        return a.getTextFragments().get(1).getPosition().getYIndent();
    }

    private static double x(Document doc, String value) throws Exception {
        TextFragmentAbsorber a = new TextFragmentAbsorber(value);
        a.visit(doc.getPages().get(1));
        assertTrue(a.getTextFragments().size() > 0, value);
        return a.getTextFragments().get(1).getPosition().getXIndent();
    }
}
