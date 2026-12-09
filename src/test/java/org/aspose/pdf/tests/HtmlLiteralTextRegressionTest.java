package org.aspose.pdf.tests;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.html.HtmlTagParser;
import org.aspose.pdf.sdm.CodeBlock;
import org.aspose.pdf.sdm.SdmDocument;
import org.aspose.pdf.sdm.html.HtmlSdmReader;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlLiteralTextRegressionTest {
    @Test
    void parserKeepsBareLessThanAndFollowingElements() throws Exception {
        org.w3c.dom.Document dom = HtmlTagParser.parse(
                "<html><body><p>Price <$2 &amp; quantity < 3</p><b>After</b></body></html>");
        assertEquals("Price <$2 & quantity < 3", dom.getElementsByTagName("p").item(0).getTextContent());
        assertEquals("After", dom.getElementsByTagName("b").item(0).getTextContent());
    }

    @Test
    void htmlToPdfPreservesTextAcrossSourceLineBreak() throws Exception {
        String html = "<html><body>Test\n -<$2 million Referrals<p>Next paragraph</p></body></html>";
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
                new HtmlLoadOptions())) {
            document.save(output);
        }
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            TextFragmentAbsorber phrase = new TextFragmentAbsorber("Test -<$2 million Referrals");
            document.getPages().accept(phrase);
            assertEquals(1, phrase.getTextFragments().size());
            TextFragmentAbsorber next = new TextFragmentAbsorber("Next paragraph");
            document.getPages().accept(next);
            assertTrue(next.getTextFragments().size() > 0);
        }
    }

    @Test
    void preformattedBlockKeepsLineBreakAndSpaces() {
        SdmDocument document = new HtmlSdmReader().read("<pre>first\n  second</pre>", null, null);
        assertEquals("first\n  second", ((CodeBlock) document.getChildren().get(0)).getText());
    }
}
