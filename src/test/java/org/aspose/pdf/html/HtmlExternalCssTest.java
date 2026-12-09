package org.aspose.pdf.html;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlSaveOptions;
import org.aspose.pdf.Image;
import org.aspose.pdf.Page;
import org.aspose.pdf.SaveOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Real external CSS files and image references for fixed-layout HTML. */
class HtmlExternalCssTest {
    @TempDir Path dir;

    @Test void noEmbeddingWritesCssAndImageWithUsableReferences() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions o = options();
            o.setExplicitListOfSavedPages(new int[] {1});
            o.setCssClassNamesPrefix("pref_");
            Path htmlFile = dir.resolve("export.html");
            doc.save(htmlFile.toString(), o);
            String html = Files.readString(htmlFile, StandardCharsets.UTF_8);
            assertTrue(html.contains("href=\"export_files/style.css\""));
            assertFalse(html.contains("<style>"));
            String css = Files.readString(dir.resolve("export_files/style.css"), StandardCharsets.UTF_8);
            assertTrue(css.contains(".pref_page { position: relative;"));
            assertTrue(css.contains(".pref_i { position: absolute;"));
            Matcher img = Pattern.compile("src=\"([^\"]+)\"").matcher(html);
            assertTrue(img.find());
            Path image = dir.resolve(img.group(1));
            assertTrue(Files.isRegularFile(image));
            assertNotNull(ImageIO.read(image.toFile()));
        }
    }

    @Test void splitCssUsesOutputPageNumbersAndHtmlCallbackGetsWorkingLinks() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions o = options();
            o.setSplitIntoPages(true); o.setSplitCssIntoPages(true);
            o.setExplicitListOfSavedPages(new int[] {2, 1});
            List<String> htmlPages = new ArrayList<>();
            o.setCustomHtmlSavingStrategy(new HtmlSaveOptions.HtmlPageMarkupSavingStrategy() {
                @Override public void invoke(HtmlSaveOptions.HtmlPageMarkupSavingInfo info) {
                    try { htmlPages.add(new String(info.getContentStream().readAllBytes(), StandardCharsets.UTF_8)); }
                    catch (IOException e) { throw new java.io.UncheckedIOException(e); }
                }
            });
            doc.save(dir.resolve("split.html").toString(), o);
            assertEquals(2, htmlPages.size());
            assertTrue(htmlPages.get(0).contains("href=\"split_files/style1.css\""));
            assertTrue(htmlPages.get(1).contains("href=\"split_files/style2.css\""));
            assertTrue(Files.size(dir.resolve("split_files/style1.css")) > 0);
            assertTrue(Files.size(dir.resolve("split_files/style2.css")) > 0);
            assertFalse(Files.exists(dir.resolve("split1.html")));
            o.setCustomHtmlSavingStrategy(null); o.setSplitCssIntoPages(false);
            doc.save(dir.resolve("shared.html").toString(), o);
            assertTrue(Files.readString(dir.resolve("shared1.html")).contains("href=\"shared_files/style.css\""));
            assertTrue(Files.readString(dir.resolve("shared2.html")).contains("href=\"shared_files/style.css\""));
            assertTrue(Files.isRegularFile(dir.resolve("shared_files/style.css")));
        }
    }

    @Test void streamRequiresDestinationForExternalCssAndBodyOnlyRetainsInlineStyles() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions o = options();
            IOException ex = assertThrows(IOException.class, () -> doc.save(new ByteArrayOutputStream(), o));
            assertTrue(ex.getMessage().contains("External CSS requires"));
            o.setHtmlMarkupGenerationMode(HtmlSaveOptions.HtmlMarkupGenerationModes.WriteOnlyBodyContent);
            o.setCustomResourceSavingStrategy(new HtmlSaveOptions.ResourceSavingStrategy() {
                @Override public String invoke(SaveOptions.ResourceSavingInfo info) { return "images/" + info.getSupposedFileName(); }
            });
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out, o);
            String html = out.toString(StandardCharsets.UTF_8.name());
            assertFalse(html.contains("<style")); assertFalse(html.contains("<link"));
            assertTrue(html.contains("position:relative;"));
            assertTrue(html.contains("position:absolute;z-index:1;"));
            assertTrue(html.contains("src=\"images/"));
        }
    }

    private HtmlSaveOptions options() {
        HtmlSaveOptions o = new HtmlSaveOptions();
        o.setPartsEmbeddingMode(HtmlSaveOptions.PartsEmbeddingModes.NoEmbedding);
        o.setRasterizeVectorGraphics(false);
        return o;
    }

    private Document fixture() throws Exception {
        BufferedImage img = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) img.setRGB(x, y, (x * 30 << 16) | (y * 30 << 8));
        Path png = dir.resolve("fixture.png"); ImageIO.write(img, "png", png.toFile());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document source = new Document()) {
            for (int i = 0; i < 2; i++) {
                Page page = source.getPages().add();
                Image image = new Image(); image.setFile(png.toString()); image.setFixWidth(40); image.setFixHeight(40);
                page.getParagraphs().add(image);
            }
            source.save(bytes);
        }
        return new Document(new ByteArrayInputStream(bytes.toByteArray()));
    }
}
