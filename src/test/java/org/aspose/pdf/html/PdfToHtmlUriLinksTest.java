package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.aspose.pdf.GoToURIAction;
import org.aspose.pdf.HtmlSaveOptions;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.Rotation;
import org.aspose.pdf.annotations.LinkAnnotation;
import org.aspose.pdf.forms.TextBoxField;
import org.aspose.pdf.text.Position;
import org.aspose.pdf.text.TextBuilder;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** PDF URI link annotations remain interactive in fixed-layout HTML. */
class PdfToHtmlUriLinksTest {
    @Test
    void emitsEscapedPositionedLinkAfterSaveAndReopen() throws Exception {
        byte[] pdf;
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            page.setCropBox(new Rectangle(10, 20, 310, 420));
            page.setRotate(Rotation.on90);
            addLink(page, "https://example.com/path?a=1&b=2", new Rectangle(30, 40, 90, 60), 0);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            pdf = out.toByteArray();
        }
        try (Document reopened = new Document(new ByteArrayInputStream(pdf))) {
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setScale(2);
            options.setRasterizeVectorGraphics(false);
            String html = new PdfToHtmlConverter().convert(reopened, options);
            assertTrue(html.contains("href=\"https://example.com/path?a=1&amp;b=2\""));
            assertTrue(html.contains("left:40.0px;top:720.0px;width:120.0px;height:40.0px;"));
            int wrapper = html.indexOf("transform:translate(");
            int firstWrapperClose = html.indexOf("</div>", wrapper);
            assertTrue(wrapper >= 0 && html.indexOf("href=\"https://example.com") < firstWrapperClose,
                    "link must be inside the rotation wrapper");
            assertTrue(html.contains("position:absolute;z-index:1;"));
        }
    }

    @Test
    void wrapsLinkedTextAndLeavesWidgetsAboveImageLinks() throws Exception {
        byte[] pdf;
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            TextFragment fragment = new TextFragment("Selectable link text");
            fragment.setPosition(new Position(50, 700));
            new TextBuilder(page).appendText(fragment);
            page.markContentsDirty();
            addLink(page, "https://example.com/text", new Rectangle(45, 695, 240, 720), 0);
            Rectangle imageArea = new Rectangle(50, 600, 250, 650);
            addLink(page, "https://example.com/image", imageArea, 0);
            TextBoxField field = new TextBoxField(page, imageArea);
            field.setPartialName("overlapping-field");
            doc.getForm().add(field);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            pdf = out.toByteArray();
        }
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setRasterizeVectorGraphics(false);
            String html = new PdfToHtmlConverter().convert(doc, options);
            int anchor = html.indexOf("<a href=\"https://example.com/text\">");
            int close = html.indexOf("</a>", anchor);
            assertTrue(anchor >= 0 && close > anchor);
            String linkedText = html.substring(anchor, close);
            assertTrue(linkedText.contains("<span class=\"t\""));
            assertTrue(linkedText.contains("Selectable link text"));
            assertFalse(linkedText.substring(2).contains("<a "), "anchors must not be nested");
            assertTrue(html.contains(".f { position: absolute; z-index: 3;"));
            int imageAnchor = html.indexOf("href=\"https://example.com/image\"");
            assertTrue(imageAnchor >= 0);
            assertTrue(html.substring(imageAnchor, html.indexOf("</a>", imageAnchor))
                    .contains("z-index:1;"), "image link must be below form controls and text");
            assertTrue(html.contains("name=\"overlapping-field\""));
        }
    }

    @Test
    void ignoresHiddenAndScriptLinksWhileKeepingRelativeNavigation() throws Exception {
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            Rectangle area = new Rectangle(10, 10, 40, 30);
            addLink(page, "https://example.com/hidden", area, 2);
            addLink(page, "javascript:alert(1)", area, 0);
            addLink(page, "next.html?x=1&y=2", area, 0);
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setRasterizeVectorGraphics(false);
            String html = new PdfToHtmlConverter().convert(doc, options);
            assertFalse(html.contains("/hidden"));
            assertFalse(html.contains("javascript:"));
            assertTrue(html.contains("href=\"next.html?x=1&amp;y=2\""));
        }
    }

    private static void addLink(Page page, String uri, Rectangle rect, int flags) {
        LinkAnnotation link = new LinkAnnotation(page, rect);
        link.setAction(new GoToURIAction(uri));
        link.setFlags(flags);
        page.getAnnotations().add(link);
    }
}
