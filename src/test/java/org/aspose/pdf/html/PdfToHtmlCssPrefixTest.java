package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.HtmlSaveOptions;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CSS prefix applies to actual markup and selectors, including round-trips. */
class PdfToHtmlCssPrefixTest {
    @Test
    void prefixKeepsSelectorsAndRoundTripAligned() throws Exception {
        try (Document source = fixture()) {
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setCssClassNamesPrefix("p_");
            String html = convert(source, options);
            assertTrue(html.contains(".p_page { position: relative"));
            assertTrue(html.contains(".p_t { position: absolute"));
            assertTrue(html.contains("class=\"p_page\""));
            assertTrue(html.contains("class=\"p_t\""));
            assertFalse(html.contains("class=\"page\""));
            assertFalse(html.contains(".t { position"));
            try (Document result = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
                TextAbsorber absorber = new TextAbsorber();
                result.getPages().get(1).accept(absorber);
                assertTrue(absorber.getText().contains("Prefix round trip"));
            }
        }
    }

    @Test
    void composedSelectorPrefixUsesBodyContext() throws Exception {
        try (Document source = fixture()) {
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setCssClassNamesPrefix(".gDV__ .stl_");
            String html = convert(source, options);
            assertTrue(html.contains("<body class=\"gDV__\">"));
            assertTrue(html.contains(".gDV__ .stl_t { position: absolute"));
            assertTrue(html.contains("class=\"gDV__ stl_t\""));
            assertTrue(html.contains("class=\"gDV__ stl_page\""));
            try (Document result = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
                TextAbsorber absorber = new TextAbsorber();
                result.getPages().get(1).accept(absorber);
                assertTrue(absorber.getText().contains("Prefix round trip"));
            }
        }
    }

    @Test
    void digitAfterLeadingHyphenIsEscapedInSelector() throws Exception {
        try (Document source = fixture()) {
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setCssClassNamesPrefix("-1");
            String html = convert(source, options);
            assertTrue(html.contains("class=\"-1page\""));
            assertTrue(html.contains(".-\\31 page { position: relative"));
            assertTrue(html.contains("class=\"-1t\""));
            assertTrue(html.contains(".-\\31 t { position: absolute"));
        }
    }

    private static Document fixture() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            doc.getPages().add().getParagraphs().add(new TextFragment("Prefix round trip"));
            doc.save(bytes);
        }
        return new Document(new ByteArrayInputStream(bytes.toByteArray()));
    }

    private static String convert(Document source, HtmlSaveOptions options) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        source.save(out, options);
        return out.toString(StandardCharsets.UTF_8);
    }
}
