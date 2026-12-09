package org.aspose.pdf.html;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlSaveOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** CSS URL and saving callbacks receive real stylesheet bytes. */
class HtmlCssSavingStrategyTest {
    @TempDir Path dir;

    @Test void savesCssThroughCallbacksAndEscapesUrlForFileAndStream() throws Exception {
        try (Document doc = fixture()) {
            List<String> css = new ArrayList<>(); List<Integer> numbers = new ArrayList<>(); List<String> urls = new ArrayList<>();
            HtmlSaveOptions options = configured(css, numbers, urls, "/assets/style.css?a=1&b=\"two\"");
            doc.save(dir.resolve("doc.html").toString(), options);
            String html = Files.readString(dir.resolve("doc.html"), StandardCharsets.UTF_8);
            assertTrue(html.contains("href=\"/assets/style.css?a=1&amp;b=&quot;two&quot;\""));
            assertFalse(html.contains("<style>"));
            assertEquals(Arrays.asList(1), numbers);
            assertEquals(Arrays.asList("/assets/style.css?a=1&b=\"two\""), urls);
            assertTrue(css.get(0).contains(".page { position: relative;"));
            css.clear(); numbers.clear(); urls.clear();
            ByteArrayOutputStream out = new ByteArrayOutputStream(); doc.save(out, options);
            assertTrue(out.toString(StandardCharsets.UTF_8.name()).contains("href=\"/assets/style.css?a=1&amp;b=&quot;two&quot;\""));
            assertEquals(1, css.size());
        }
    }

    @Test void fileExportCreatesResourceDirectoryBeforeCustomCssSaver() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions options = new HtmlSaveOptions(); options.setRasterizeVectorGraphics(false);
            options.setCustomStrategyOfCssUrlCreation(new HtmlSaveOptions.CssUrlMakingStrategy() {
                @Override public String invoke(HtmlSaveOptions.CssUrlRequestInfo info) { return "prepared_files/style.css"; }
            });
            options.setCustomCssSavingStrategy(new HtmlSaveOptions.CssSavingStrategy() {
                @Override public void invoke(HtmlSaveOptions.CssSavingInfo info) {
                    try { Files.copy(info.getContentStream(), dir.resolve(info.getSupposedURL())); }
                    catch (IOException e) { throw new java.io.UncheckedIOException(e); }
                }
            });
            doc.save(dir.resolve("prepared.html").toString(), options);
            assertTrue(Files.readString(dir.resolve("prepared.html")).contains("href=\"prepared_files/style.css\""));
            assertTrue(Files.readString(dir.resolve("prepared_files/style.css")).contains(".page { position: relative;"));
            try (java.util.stream.Stream<Path> files = Files.list(dir.resolve("prepared_files"))) {
                assertEquals(1, files.count(), "the converter must not create placeholder resources");
            }
        }
    }

    @Test void splitCssUsesNumberedUrlAndSharedCssInvokesCallbackOnlyOnce() throws Exception {
        try (Document doc = fixture()) {
            List<String> css = new ArrayList<>(); List<Integer> numbers = new ArrayList<>(); List<String> urls = new ArrayList<>();
            HtmlSaveOptions options = configured(css, numbers, urls, "/asset/page-{0}.css");
            options.setSplitIntoPages(true); options.setSplitCssIntoPages(true);
            options.setExplicitListOfSavedPages(new int[] {2, 1});
            doc.save(dir.resolve("parts.html").toString(), options);
            assertEquals(Arrays.asList(1, 2), numbers);
            assertEquals(Arrays.asList("/asset/page-1.css", "/asset/page-2.css"), urls);
            assertTrue(Files.readString(dir.resolve("parts1.html")).contains("href=\"/asset/page-1.css\""));
            assertTrue(Files.readString(dir.resolve("parts2.html")).contains("href=\"/asset/page-2.css\""));
            assertEquals(2, css.size());
            css.clear(); numbers.clear(); urls.clear();
            options = configured(css, numbers, urls, "/asset/shared{0}.css");
            options.setSplitIntoPages(true);
            doc.save(dir.resolve("shared.html").toString(), options);
            assertEquals(Arrays.asList(1), numbers); assertEquals(1, css.size());
            assertTrue(Files.readString(dir.resolve("shared1.html")).contains("/asset/shared.css"));
            assertTrue(Files.readString(dir.resolve("shared2.html")).contains("/asset/shared.css"));
        }
    }

    @Test void cancelledUrlUsesRealDefaultAndStreamWithoutDestinationFails() throws Exception {
        try (Document doc = fixture()) {
            List<String> css = new ArrayList<>(); List<Integer> numbers = new ArrayList<>(); List<String> urls = new ArrayList<>();
            HtmlSaveOptions options = configured(css, numbers, urls, "ignored");
            options.setPartsEmbeddingMode(HtmlSaveOptions.PartsEmbeddingModes.NoEmbedding);
            options.setCustomStrategyOfCssUrlCreation(new HtmlSaveOptions.CssUrlMakingStrategy() {
                @Override public String invoke(HtmlSaveOptions.CssUrlRequestInfo info) { info.setCustomProcessingCancelled(true); return "ignored"; }
            });
            doc.save(dir.resolve("default.html").toString(), options);
            assertTrue(css.isEmpty(), "cancelled URL uses default saving");
            assertTrue(Files.size(dir.resolve("default_files/style.css")) > 0);
            assertTrue(Files.readString(dir.resolve("default.html")).contains("href=\"default_files/style.css\""));
            assertThrows(IOException.class, () -> doc.save(new ByteArrayOutputStream(), options));
            options.setPartsEmbeddingMode(HtmlSaveOptions.PartsEmbeddingModes.EmbedAllIntoHtml);
            ByteArrayOutputStream stream = new ByteArrayOutputStream(); doc.save(stream, options);
            assertTrue(stream.toString(StandardCharsets.UTF_8.name()).contains("<style>"));
            assertTrue(css.isEmpty());
        }
    }

    @Test void rejectsInconsistentPairsAndInvalidTemplatesAndPropagatesCallbackErrors() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions options = new HtmlSaveOptions(); options.setRasterizeVectorGraphics(false);
            options.setCustomStrategyOfCssUrlCreation(new HtmlSaveOptions.CssUrlMakingStrategy() {
                @Override public String invoke(HtmlSaveOptions.CssUrlRequestInfo info) { return "/css"; }
            });
            IllegalArgumentException pair = assertThrows(IllegalArgumentException.class, () -> doc.save(dir.resolve("pair.html").toString(), options));
            assertTrue(pair.getMessage().contains("must be both set or both unset"));
            options.setCustomCssSavingStrategy(new HtmlSaveOptions.CssSavingStrategy() {
                @Override public void invoke(HtmlSaveOptions.CssSavingInfo info) { throw new IllegalStateException("CSS callback failure"); }
            });
            options.setSplitIntoPages(true); options.setSplitCssIntoPages(true);
            IllegalArgumentException template = assertThrows(IllegalArgumentException.class, () -> doc.save(dir.resolve("template.html").toString(), options));
            assertTrue(template.getMessage().contains("SomeTargetLocation-page_{0}.css"));
            options.setSplitIntoPages(false); options.setSplitCssIntoPages(false);
            IllegalStateException callback = assertThrows(IllegalStateException.class, () -> doc.save(dir.resolve("failed.html").toString(), options));
            assertEquals("CSS callback failure", callback.getMessage());
        }
    }

    private HtmlSaveOptions configured(List<String> css, List<Integer> numbers, List<String> urls, String url) {
        HtmlSaveOptions options = new HtmlSaveOptions(); options.setRasterizeVectorGraphics(false);
        options.setCustomStrategyOfCssUrlCreation(new HtmlSaveOptions.CssUrlMakingStrategy() {
            @Override public String invoke(HtmlSaveOptions.CssUrlRequestInfo info) { return url; }
        });
        options.setCustomCssSavingStrategy(new HtmlSaveOptions.CssSavingStrategy() {
            @Override public void invoke(HtmlSaveOptions.CssSavingInfo info) {
                try { css.add(new String(info.getContentStream().readAllBytes(), StandardCharsets.UTF_8)); }
                catch (IOException e) { throw new java.io.UncheckedIOException(e); }
                numbers.add(info.getCssNumber()); urls.add(info.getSupposedURL());
            }
        });
        return options;
    }
    private Document fixture() throws Exception {
        Document doc = new Document(); doc.getPages().add(); doc.getPages().add(); return doc;
    }
}
