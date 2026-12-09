package org.aspose.pdf.sdm.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.LoadOptions;
import org.aspose.pdf.sdm.Paragraph;
import org.aspose.pdf.sdm.Run;
import org.aspose.pdf.sdm.SdmDocument;
import org.aspose.pdf.sdm.TextStyle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HtmlStylesheetEncodingTest {
    @TempDir Path root;

    private TextStyle style(String name, HtmlReadOptions options) {
        String html = "<link rel='stylesheet' href='" + name + "'><p>Text</p>";
        SdmDocument doc = new HtmlSdmReader().read(html, root.toString(), options);
        return ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle();
    }

    private static byte[] withBom(byte[] bom, String css, Charset encoding) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(bom); out.write(css.getBytes(encoding));
        return out.toByteArray();
    }

    @Test void utf8BomAllowsFirstRuleAndFirstImport() throws Exception {
        Files.write(root.resolve("linked.css"), withBom(new byte[] {(byte) 0xef, (byte) 0xbb, (byte) 0xbf},
                "p{font-family:'café';color:green}", StandardCharsets.UTF_8));
        TextStyle direct = style("linked.css", new HtmlReadOptions());
        assertEquals("café", direct.getFontFamily());
        assertEquals(0xff008000, direct.getColor());
        Files.write(root.resolve("outer.css"), withBom(new byte[] {(byte) 0xef, (byte) 0xbb, (byte) 0xbf},
                "@import 'linked.css';", StandardCharsets.UTF_8));
        assertEquals("café", style("outer.css", new HtmlReadOptions()).getFontFamily());
    }

    @Test void bomOverridesLoaderEncodingForBothUtf16ByteOrders() throws Exception {
        for (boolean little : new boolean[] {false, true}) {
            Charset charset = little ? StandardCharsets.UTF_16LE : StandardCharsets.UTF_16BE;
            byte[] bom = little ? new byte[] {(byte) 0xff, (byte) 0xfe} : new byte[] {(byte) 0xfe, (byte) 0xff};
            byte[] bytes = withBom(bom, "p{font-family:'café';color:green}", charset);
            HtmlReadOptions options = new HtmlReadOptions();
            options.setResourceLoader(uri -> {
                LoadOptions.ResourceLoadingResult result = new LoadOptions.ResourceLoadingResult(bytes);
                result.setEncodingIfKnown(StandardCharsets.UTF_8);
                return result;
            });
            TextStyle found = style("virtual.css", options);
            assertEquals("café", found.getFontFamily());
            assertEquals(0xff008000, found.getColor());
        }
    }

    @Test void charsetAndLoaderEncodingUseCorrectPrecedenceInImports() throws Exception {
        Charset windows = Charset.forName("windows-1252");
        Files.write(root.resolve("child.css"), "@charset \"windows-1252\";p{font-family:'café';color:green}"
                .getBytes(windows));
        Files.writeString(root.resolve("outer.css"), "@import 'child.css';");
        assertEquals("café", style("outer.css", new HtmlReadOptions()).getFontFamily());
        byte[] bytes = "@charset \"windows-1252\";p{font-family:'café';color:green}".getBytes(StandardCharsets.UTF_8);
        HtmlReadOptions options = new HtmlReadOptions();
        options.setResourceLoader(uri -> {
            LoadOptions.ResourceLoadingResult result = new LoadOptions.ResourceLoadingResult(bytes);
            result.setEncodingIfKnown(StandardCharsets.UTF_8);
            return result;
        });
        assertEquals("café", style("virtual.css", options).getFontFamily());
    }

    @Test void utf8BomOverridesLoaderAndNonInitialCharsetIsIgnored() throws Exception {
        byte[] bytes = withBom(new byte[] {(byte) 0xef, (byte) 0xbb, (byte) 0xbf},
                "p{font-family:'café';color:green}", StandardCharsets.UTF_8);
        HtmlReadOptions options = new HtmlReadOptions();
        options.setResourceLoader(uri -> {
            LoadOptions.ResourceLoadingResult result = new LoadOptions.ResourceLoadingResult(bytes);
            result.setEncodingIfKnown(StandardCharsets.ISO_8859_1);
            return result;
        });
        assertEquals("café", style("virtual.css", options).getFontFamily());
        Files.write(root.resolve("late.css"), " @charset \"windows-1252\";p{font-family:'café';color:green}"
                .getBytes(StandardCharsets.UTF_8));
        assertEquals("café", style("late.css", new HtmlReadOptions()).getFontFamily());
    }

    @Test void iso88591LabelUsesCssWindows1252Mapping() throws Exception {
        Files.write(root.resolve("legacy.css"), "@charset \"iso-8859-1\";p{font-family:'€';color:green}"
                .getBytes(Charset.forName("windows-1252")));
        assertEquals("€", style("legacy.css", new HtmlReadOptions()).getFontFamily());
    }

    @Test void bomPrefixedPageRuleSurvivesPdfRoundTrip() throws Exception {
        Files.write(root.resolve("page.css"), withBom(new byte[] {(byte) 0xef, (byte) 0xbb, (byte) 0xbf},
                "@page{size:240pt 300pt}p{color:green}", StandardCharsets.UTF_8));
        String html = "<link rel='stylesheet' href='page.css'><p>Text</p>";
        HtmlLoadOptions options = new HtmlLoadOptions(root.toString());
        options.setPriorityCssPageRule(true);
        byte[] pdf;
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.save(out); pdf = out.toByteArray();
        }
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            assertEquals(240, doc.getPages().get(1).getPageRect(true).getWidth(), .01);
            assertEquals(300, doc.getPages().get(1).getPageRect(true).getHeight(), .01);
        }
    }
}
