package org.aspose.pdf.html;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * Regression coverage for the malformed-legacy-HTML repairs that let large forms
 * (e.g. Loan Closing exports) parse structurally instead of collapsing to the
 * plain-text fallback.
 */
public class HtmlTagParserRobustnessTest {

    @Test
    public void orphanBoldClosingsDoNotDiscardBlockStructure() throws Exception {
        String html = "<style>.notice{color:red}</style><div><b>Before</b>"
                + "<div>First</strong></div><hr style='page-break-after:always'>"
                + "<p class='notice'>Second</b></p></div>";
        Document dom = HtmlTagParser.parse(html);
        assertEquals(2, count(dom, "div"));
        assertEquals("Before", dom.getElementsByTagName("b").item(0).getTextContent());
        assertEquals(1, count(dom, "hr"));
        assertEquals("page-break-after:always", ((Element) dom.getElementsByTagName("hr").item(0))
                .getAttribute("style"));
        assertEquals("Second", dom.getElementsByTagName("p").item(0).getTextContent());
    }

    @Test
    public void orphanBoldRecoveryDoesNotBalanceOtherInvalidNesting() throws Exception {
        Document dom = HtmlTagParser.parse("<div><section>First</div></section><p>Second</b></p>");
        assertEquals(0, count(dom, "section"));
        assertTrue(dom.getDocumentElement().getTextContent().contains("Second"));
    }

    @Test
    public void duplicateAttributesKeepFirstValueAndPreserveStructure() throws Exception {
        Document dom = HtmlTagParser.parse("<style>p { color: red }</style>"
                + "<table><tr style='width:50%' style='margin:0'><td>First</td></tr></table>"
                + "<p data-note='style=one style=two'>Last</p>");
        Element row = (Element) dom.getElementsByTagName("tr").item(0);
        assertEquals("width:50%", row.getAttribute("style"));
        assertEquals("First", row.getTextContent());
        assertEquals("style=one style=two", ((Element) dom.getElementsByTagName("p").item(0))
                .getAttribute("data-note"));
        assertEquals(1, count(dom, "style"));
    }

    @Test
    public void duplicateAttributeRecoveryHandlesLongTagWithoutStackOverflow() throws Exception {
        String value = "x".repeat(50000);
        Document dom = HtmlTagParser.parse("<div data-value='" + value
                + "' style='color:red' style='color:blue'>Visible</div>");
        Element div = (Element) dom.getElementsByTagName("div").item(0);
        assertEquals(value, div.getAttribute("data-value"));
        assertEquals("color:red", div.getAttribute("style"));
        assertEquals("Visible", div.getTextContent());
    }

    @Test
    public void booleanWordsInQuotedValuesAreNotRewritten() throws Exception {
        Document dom = HtmlTagParser.parse("<meta name='description' content='multiple pages and disabled controls'>"
                + "<select multiple disabled><option>One</option></select>");
        Element meta = (Element) dom.getElementsByTagName("meta").item(0);
        Element select = (Element) dom.getElementsByTagName("select").item(0);
        assertEquals("multiple pages and disabled controls", meta.getAttribute("content"));
        assertTrue(select.hasAttribute("multiple"));
        assertTrue(select.hasAttribute("disabled"));
        assertEquals("One", select.getTextContent());
    }

    @Test
    public void unquotedAttributeRepairDoesNotRewriteQuotedValuesOrText() throws Exception {
        Document dom = HtmlTagParser.parse("<meta name='assert' content='selector att=val should match'>"
                + "<div data-mode=sample>Text att=val</div>");
        Element meta = (Element) dom.getElementsByTagName("meta").item(0);
        Element div = (Element) dom.getElementsByTagName("div").item(0);
        assertEquals("selector att=val should match", meta.getAttribute("content"));
        assertEquals("sample", div.getAttribute("data-mode"));
        assertEquals("Text att=val", div.getTextContent());
    }

    @Test
    public void closesTruncatedContainersWithoutDroppingControls() throws Exception {
        Document dom = HtmlTagParser.parse("<style>.x { color: red; }</style>"
                + "<div><div><label>Name</label><input type=text value=Bob>");
        assertEquals(1, count(dom, "input"));
        assertEquals("Bob", ((Element) dom.getElementsByTagName("input").item(0)).getAttribute("value"));
    }

    @Test
    public void angleBracketsInQuotedHrefKeepVisibleMarkup() throws Exception {
        Document dom = HtmlTagParser.parse("<table><tr><td><a href=\"<b>path</b>\">"
                + "<b>Visible link</b></a></td></tr></table>");
        assertEquals(1, count(dom, "table"));
        assertEquals(1, count(dom, "a"));
        Element a = (Element) dom.getElementsByTagName("a").item(0);
        assertEquals("<b>path</b>", a.getAttribute("href"));
        assertEquals("Visible link", a.getTextContent());
    }

    @Test
    public void malformedQuotedCssKeepsTableStructure() throws Exception {
        String html = "<table><tr><td><span style='font-style:' ';'>one</span></td></tr>"
                + "<tr bgcolor='#abcdef''><td style='font-weight:' ''>two</td></tr></table>";
        Document dom = HtmlTagParser.parse(html);
        assertEquals(1, count(dom, "table"));
        assertEquals(2, count(dom, "tr"));
        assertTrue(dom.getDocumentElement().getTextContent().contains("two"));
    }

    @Test
    public void malformedCssLikeAttributeKeepsTableAndVisibleText() throws Exception {
        String html = "<table><tr><td><span font-weight: bold;\">Visible</span></td></tr></table>"
                + "<p><span style='font-weight:bold'>Styled</span></p>";
        Document dom = HtmlTagParser.parse(html);
        assertEquals(1, count(dom, "table"));
        assertEquals(2, count(dom, "span"));
        Element first = (Element) dom.getElementsByTagName("span").item(0);
        Element second = (Element) dom.getElementsByTagName("span").item(1);
        assertEquals("Visible", first.getTextContent());
        assertEquals("", first.getAttribute("style"));
        assertEquals("font-weight:bold", second.getAttribute("style"));
    }

    @Test
    public void malformedSpanAndMisnestedParagraphsPreserveNestedTables() throws Exception {
        String html = "<table><tr><td><table><tr><td><p>First<p>Second"
                + "<span font-weight: bold;\">Third</span></span>"
                + "</td></tr></table></td></tr></table>";
        Document dom = HtmlTagParser.parse(html);
        assertEquals(2, count(dom, "table"));
        assertEquals(2, count(dom, "p"));
        assertEquals("FirstSecondThird", dom.getDocumentElement().getTextContent());
    }

    @Test
    public void unclosedRowsAreClosedWithinTheirOwnNestedTable() throws Exception {
        String html = "<table><tr><td><table><tr><td>One<span font-weight: bold;\">"
                + "A</span></span><tr><td>Two</td></tr></table></td></tr></table>";
        Document dom = HtmlTagParser.parse(html);
        assertEquals(2, count(dom, "table"));
        Element inner = (Element) dom.getElementsByTagName("table").item(1);
        org.w3c.dom.NodeList rows = inner.getElementsByTagName("tr");
        assertEquals(2, rows.getLength());
        assertEquals(inner, rows.item(0).getParentNode());
        assertEquals(inner, rows.item(1).getParentNode());
        assertEquals("OneA", rows.item(0).getTextContent());
        assertEquals("Two", rows.item(1).getTextContent());
    }

    private static int count(Document dom, String tag) {
        return dom.getDocumentElement().getElementsByTagName(tag).getLength();
    }

    /** Markup that precedes the <html> element must not become a competing root. */
    @Test
    public void markupBeforeHtmlElementIsNotASecondRoot() throws Exception {
        String html = "<table><tr><td>Header</td></tr></table><br>"
                + "<html><head></head><body><p>Body</p></body></html>";
        Document dom = HtmlTagParser.parse(html);
        assertTrue(count(dom, "table") >= 1, "leading table should survive");
        assertTrue(count(dom, "p") >= 1, "body content should survive");
    }

    /** A stray closing void tag (</br>) must not abort the parse. */
    @Test
    public void strayVoidCloseTagIsTolerated() throws Exception {
        String html = "<html><body><table><tr><td>A</td></tr></table></br>"
                + "<p>After</p></body></html>";
        Document dom = HtmlTagParser.parse(html);
        assertEquals(1, count(dom, "table"));
        assertTrue(count(dom, "p") >= 1);
    }

    /** An inline event handler carrying '<' in its JS must not break attribute parsing. */
    @Test
    public void onclickWithAngleBracketIsStripped() throws Exception {
        String html = "<html><body><div onclick=\"w.write('<b>x</b>')\">Hi</div></body></html>";
        Document dom = HtmlTagParser.parse(html);
        assertTrue(count(dom, "div") >= 1);
        Element div = (Element) dom.getDocumentElement().getElementsByTagName("div").item(0);
        assertEquals("", div.getAttribute("onclick"), "event handler should be gone");
    }

    /** Many unmatched </textarea> closes (a legacy data-binding artefact) must not
     *  collapse the document; the textarea's text is kept. */
    @Test
    public void strayTextareaClosesFallBackToStructuredParse() throws Exception {
        StringBuilder sb = new StringBuilder("<html><body><table>");
        for (int i = 0; i < 5; i++) {
            sb.append("<tr><td>value ").append(i).append("</textarea></td></tr>");
        }
        sb.append("</table></body></html>");
        Document dom = HtmlTagParser.parse(sb.toString());
        assertEquals(1, count(dom, "table"), "should parse as a real table, not plain text");
        assertEquals(5, count(dom, "td"));
    }

    /** A well-formed <textarea> is NOT unwrapped (stays a real element/form field). */
    @Test
    public void wellFormedTextareaSurvives() throws Exception {
        String html = "<html><body><textarea>hello</textarea></body></html>";
        Document dom = HtmlTagParser.parse(html);
        assertEquals(1, count(dom, "textarea"), "valid textarea must remain an element");
    }
}
