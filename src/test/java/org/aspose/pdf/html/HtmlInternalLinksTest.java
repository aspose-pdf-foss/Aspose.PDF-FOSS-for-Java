package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.GoToAction;
import org.aspose.pdf.GoToURIAction;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.XYZExplicitDestination;
import org.aspose.pdf.annotations.LinkAnnotation;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Internal HTML links resolve to pages in the converted document. */
class HtmlInternalLinksTest {
    @Test void chainedActionsResolveDestinationBeforeAndAfterSave() throws Exception {
        String html = "<p><a href='https://example.org/'>external</a></p>"
                + "<p style='page-break-before:always'><a id='target'>target</a></p>";
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            LinkAnnotation link = (LinkAnnotation) doc.getPages().get(1).getAnnotations().get(1);
            GoToURIAction middle = new GoToURIAction("https://example.com/");
            middle.getPdfDictionary().set(PdfName.of("Next"), new GoToAction(doc.getPages().get(2)).getPdfDictionary());
            link.getAction().getPdfDictionary().set(PdfName.of("Next"), middle.getPdfDictionary());
            assertChainedTarget(link);
            doc.save(saved);
        }
        try (Document doc = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            assertChainedTarget((LinkAnnotation) doc.getPages().get(1).getAnnotations().get(1));
        }
    }

    private static void assertChainedTarget(LinkAnnotation link) throws Exception {
        GoToAction target = assertInstanceOf(GoToAction.class, link.getAction().getNext().getNext());
        assertNotNull(target.getDestination());
        assertNotNull(target.getDestination().getPage());
        assertEquals(2, target.getDestination().getPage().getNumber());
        GoToAction collected = assertInstanceOf(GoToAction.class, link.getActions().get(0).getNext().getNext());
        assertNotNull(collected.getDestination().getPage());
        assertEquals(2, collected.getDestination().getPage().getNumber());
        GoToAction flattened = assertInstanceOf(GoToAction.class, link.getActions().get(2));
        assertEquals(2, flattened.getDestination().getPage().getNumber());
    }
    @Test void forwardAndBackwardLinksSurviveSaveAndReopen() throws Exception {
        String html = "<html><body><p>leading text</p><p><a name='first' href='#second'>forward</a></p>"
                + "<p style='page-break-before:always'>other text</p>"
                + "<p><a name='second' href='#first'>back</a></p>"
                + "<p><a href='https://example.org/'>external</a></p></body></html>";
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(bytes), new HtmlLoadOptions())) {
            assertLinks(doc);
            doc.save(saved);
        }
        try (Document doc = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            assertLinks(doc);
        }
    }

    private static void assertLinks(Document doc) throws Exception {
        assertEquals(2, doc.getPages().getCount());
        checkTarget(doc, 1, 1, 2, "back");
        checkTarget(doc, 2, 1, 1, "forward");
        LinkAnnotation external = (LinkAnnotation) doc.getPages().get(2).getAnnotations().get(2);
        assertInstanceOf(GoToURIAction.class, external.getAction());
        assertEquals("https://example.org/", ((GoToURIAction) external.getAction()).getUri());
    }

    private static void checkTarget(Document doc, int page, int index, int target, String text) throws Exception {
        LinkAnnotation link = (LinkAnnotation) doc.getPages().get(page).getAnnotations().get(index);
        GoToAction action = assertInstanceOf(GoToAction.class, link.getAction());
        XYZExplicitDestination dest = assertInstanceOf(XYZExplicitDestination.class, action.getDestination());
        assertNotNull(dest.getPage());
        assertEquals(target, dest.getPage().getNumber());
        GoToAction collected = assertInstanceOf(GoToAction.class, link.getActions().get(0));
        assertNotNull(collected.getDestination());
        assertNotNull(collected.getDestination().getPage());
        assertEquals(target, collected.getDestination().getPage().getNumber());
        TextFragmentAbsorber absorber = new TextFragmentAbsorber(text);
        absorber.visit(doc.getPages().get(target));
        double textTop = absorber.getTextFragments().get(1).getRectangle().getURY();
        assertEquals(textTop, dest.getTop(), 25.0, "destination must point near the anchor, not just its page");
    }
}
