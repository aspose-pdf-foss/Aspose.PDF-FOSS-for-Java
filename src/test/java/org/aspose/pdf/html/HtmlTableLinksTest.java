package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.GoToURIAction;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.annotations.LinkAnnotation;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Link annotations follow the rendered fragments in HTML table cells. */
class HtmlTableLinksTest {
    @Test void titlesSurviveForParagraphAndTableLinks() throws Exception {
        String html = "<html><body><p><a href='https://one.example/' title='First title'>one</a></p>"
                + "<table><tr><td><a href='https://two.example/' title='Table title'>two</a>"
                + "</td></tr></table></body></html>";
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document doc = load(html)) { doc.save(saved); }
        try (Document doc = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            var annotations = doc.getPages().get(1).getAnnotations();
            assertEquals(2, annotations.size());
            assertEquals("First title", annotations.get(1).getContents());
            assertEquals("Table title", annotations.get(2).getContents());
        }
    }
    @Test void separateLinksStayOnTheirOwnTextAfterSaveAndReopen() throws Exception {
        String html = "<html><body><table><tr><td>before <a href='https://one.example/'>first</a>"
                + " between <a href='https://two.example/'><font>second</font></a> after</td></tr></table></body></html>";
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document doc = load(html)) {
            checkSeparateLinks(doc);
            doc.save(saved);
        }
        try (Document doc = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            checkSeparateLinks(doc);
        }
    }

    @Test void wrappedLinkHasClickableRectanglesOnEachRenderedLine() throws Exception {
        String html = "<html><body><table><colgroup><col width='80'/></colgroup><tr><td>"
                + "<a href='https://wrap.example/'>alpha bravo charlie delta echo foxtrot</a>"
                + "</td></tr></table></body></html>";
        try (Document doc = load(html)) {
            var annots = doc.getPages().get(1).getAnnotations();
            assertTrue(annots.size() >= 2, "a link spanning lines needs a rectangle for each line");
            double previousY = Double.POSITIVE_INFINITY;
            for (int i = 1; i <= annots.size(); i++) {
                LinkAnnotation link = assertInstanceOf(LinkAnnotation.class, annots.get(i));
                assertEquals("https://wrap.example/", assertInstanceOf(GoToURIAction.class, link.getAction()).getUri());
                Rectangle rect = link.getRect();
                assertTrue(rect.getWidth() > 0 && rect.getWidth() < 90);
                assertTrue(rect.getURY() < previousY, "rectangles should follow the lines top to bottom");
                previousY = rect.getURY();
            }
        }
    }

    private static Document load(String html) throws Exception {
        return new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions());
    }

    private static void checkSeparateLinks(Document doc) throws Exception {
        var annots = doc.getPages().get(1).getAnnotations();
        assertEquals(2, annots.size());
        LinkAnnotation one = assertInstanceOf(LinkAnnotation.class, annots.get(1));
        LinkAnnotation two = assertInstanceOf(LinkAnnotation.class, annots.get(2));
        assertEquals("https://one.example/", assertInstanceOf(GoToURIAction.class, one.getAction()).getUri());
        assertEquals("https://two.example/", assertInstanceOf(GoToURIAction.class, two.getAction()).getUri());
        Rectangle first = one.getRect(), second = two.getRect();
        assertTrue(first.getWidth() > 0 && first.getWidth() < 60);
        assertTrue(second.getWidth() > 0 && second.getWidth() < 60);
        assertTrue(first.getURX() < second.getLLX(), "separate links must not cover the intervening text");
        assertEquals(first.getLLY(), second.getLLY(), 0.1);
        TextFragmentAbsorber text = new TextFragmentAbsorber();
        text.visit(doc.getPages().get(1));
        Rectangle line = text.getTextFragments().get(1).getRectangle();
        assertTrue(first.getLLX() > line.getLLX(), "plain text before the link must stay outside it");
        assertTrue(second.getURX() < line.getURX(), "plain text after the link must stay outside it");
        assertTrue(first.getLLY() <= line.getURY() && first.getURY() >= line.getLLY(),
                "link rectangle must intersect the text baseline");
    }
}
