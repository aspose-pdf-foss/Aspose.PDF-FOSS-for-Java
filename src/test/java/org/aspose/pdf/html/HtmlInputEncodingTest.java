package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks encoding selection and BOM handling in the HTML document loader. */
class HtmlInputEncodingTest {
    @Test
    void detectsUtf16LittleEndianBom() throws Exception {
        assertText("\ufeff<p>Hello</p>".getBytes(StandardCharsets.UTF_16LE), new HtmlLoadOptions(), "Hello");
    }

    @Test
    void detectsUtf16BigEndianBom() throws Exception {
        assertText("\ufeff<p>Hello</p>".getBytes(StandardCharsets.UTF_16BE), new HtmlLoadOptions(), "Hello");
    }

    @Test
    void stripsUtf8Bom() throws Exception {
        assertText("\ufeff<p>Hello</p>".getBytes(StandardCharsets.UTF_8), new HtmlLoadOptions(), "Hello");
    }

    @Test
    void honorsExplicitInputEncoding() throws Exception {
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.setInputEncoding("windows-1252");
        assertText("<p>caf\u00e9</p>".getBytes(Charset.forName("windows-1252")), options, "caf\u00e9");
    }

    private void assertText(byte[] bytes, HtmlLoadOptions options, String expected) throws Exception {
        try (Document doc = new Document(new ByteArrayInputStream(bytes), options)) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            absorber.visit(doc.getPages().get(1));
            assertEquals(expected, absorber.getTextFragments().get(1).getText());
        }
    }
}
