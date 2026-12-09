package org.aspose.pdf.html;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** HTML recovery preserves element structure around nonstandard bare attributes. */
class HtmlBareAttributesTest {
    @Test void unquotedMimeTypePreservesHeadStylesAndBody() throws Exception {
        String html = "<HTML><HEAD><STYLE type=text/css>body {font-size:11pt}</STYLE>"
                + "<META name=GENERATOR content='test'></HEAD>"
                + "<BODY><P>Visible</P></BODY></HTML>";
        org.junit.jupiter.api.Assertions.assertTrue(HtmlTagParser.cleanHtml(html).contains("type=\"text/css\""));
        Document dom = HtmlTagParser.parse(html);
        Element style = (Element) dom.getElementsByTagName("STYLE").item(0);
        assertNotNull(style);
        assertEquals("text/css", style.getAttribute("type"));
        assertEquals("body {font-size:11pt}", style.getTextContent());
        assertEquals("Visible", dom.getElementsByTagName("P").item(0).getTextContent());
    }

    @Test void repairsBareAttributeWithoutChangingQuotedValuesOrStylesheet() throws Exception {
        String html = "<html><head><style>a {color:#009b7d}</style></head><body>"
                + "<table><tr><td><a h data-note='hello > world' title=\"a 'quoted' value\">"
                + "linked</a></td></tr></table></body></html>";
        Document dom = HtmlTagParser.parse(html);
        Element link = (Element) dom.getElementsByTagName("a").item(0);
        assertNotNull(link);
        assertEquals("", link.getAttribute("h"));
        assertEquals("hello > world", link.getAttribute("data-note"));
        assertEquals("a 'quoted' value", link.getAttribute("title"));
        assertEquals("linked", link.getTextContent());
        assertEquals("a {color:#009b7d}", dom.getElementsByTagName("style").item(0).getTextContent());
        assertEquals(1, dom.getElementsByTagName("table").getLength());
    }
}
