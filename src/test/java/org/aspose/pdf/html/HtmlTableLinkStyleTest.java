package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Styles on linked text inside table cells survive PDF generation. */
class HtmlTableLinkStyleTest {
    @Test void linkColorInCellSurvivesSaveAndReopen() throws Exception {
        String html = "<html><head><style>a {color:#009b7d}</style></head><body>"
                + "<table><tr><td>\n    <a href='https://example.com'><span>Green link</span></a>\n</td>"
                + "<td><span style='color:#b91428'>Red text</span></td></tr></table></body></html>";
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
                new HtmlLoadOptions())) {
            assertColors(doc);
            doc.save(output);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            assertColors(reopened);
        }
    }

    private static void assertColors(Document doc) throws Exception {
        TextFragmentAbsorber green = new TextFragmentAbsorber("Green link");
        green.visit(doc.getPages().get(1));
        assertEquals(1, green.getTextFragments().size());
        TextFragment text = green.getTextFragments().get(1);
        assertEquals(155, Math.round(text.getTextState().getForegroundColor().getG() * 255));
        assertEquals(125, Math.round(text.getTextState().getForegroundColor().getB() * 255));
        TextFragmentAbsorber red = new TextFragmentAbsorber("Red text");
        red.visit(doc.getPages().get(1));
        assertEquals(185, Math.round(red.getTextFragments().get(1).getTextState().getForegroundColor().getR() * 255));
    }
}
