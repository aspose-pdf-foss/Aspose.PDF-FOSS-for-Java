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
import javax.imageio.ImageIO;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlSaveOptions;
import org.aspose.pdf.Image;
import org.aspose.pdf.Page;
import org.aspose.pdf.SaveOptions;
import org.aspose.pdf.GoToURIAction;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.annotations.LinkAnnotation;
import org.aspose.pdf.forms.TextBoxField;
import org.aspose.pdf.text.Position;
import org.aspose.pdf.text.TextBuilder;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Resource callbacks receive real PNG bytes and control the emitted URL. */
class HtmlResourceSavingStrategyTest {
    @TempDir Path dir;

    @Test void suppliesRealImageBytesAndEscapesUrlsInFileAndStream() throws Exception {
        try (Document doc = fixture(2)) {
            List<String> names = new ArrayList<>();
            List<byte[]> bytes = new ArrayList<>();
            HtmlSaveOptions options = external();
            options.setCustomResourceSavingStrategy(new HtmlSaveOptions.ResourceSavingStrategy() {
                @Override public String invoke(SaveOptions.ResourceSavingInfo info) {
                    assertEquals(SaveOptions.NodeLevelResourceType.Image, info.getResourceType());
                    names.add(info.getSupposedFileName()); bytes.add(info.getContentStream());
                    return "assets/" + info.getSupposedFileName() + "?x=1&y=2";
                }
            });
            Path output = dir.resolve("output.html");
            doc.save(output.toString(), options);
            String html = Files.readString(output, StandardCharsets.UTF_8);
            assertEquals(2, names.size());
            assertNotEquals(names.get(0), names.get(1));
            for (int i = 0; i < names.size(); i++) {
                assertNotNull(ImageIO.read(new ByteArrayInputStream(bytes.get(i))), "valid image bytes");
                assertTrue(html.contains("assets/" + names.get(i) + "?x=1&amp;y=2"));
            }
            assertFalse(html.contains("data:image/"));
            names.clear(); bytes.clear();
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            doc.save(stream, options);
            assertEquals(2, names.size());
            assertTrue(stream.toString(StandardCharsets.UTF_8.name()).contains("?x=1&amp;y=2"));
        }
    }

    @Test void imageMetadataTracksPdfAndHtmlPageNumbersForFileAndStream() throws Exception {
        try (Document doc = fixture(3)) {
            List<String> observed = new ArrayList<>();
            HtmlSaveOptions options = external();
            options.setExplicitListOfSavedPages(new int[] {3, 1});
            options.setCustomResourceSavingStrategy(new HtmlSaveOptions.ResourceSavingStrategy() {
                @Override public String invoke(SaveOptions.ResourceSavingInfo resource) {
                    assertTrue(resource instanceof HtmlSaveOptions.HtmlImageSavingInfo);
                    HtmlSaveOptions.HtmlImageSavingInfo image = (HtmlSaveOptions.HtmlImageSavingInfo) resource;
                    int expectedType = resource.getSupposedFileName().endsWith(".jpg")
                            ? HtmlSaveOptions.HtmlImageType.Jpeg : HtmlSaveOptions.HtmlImageType.Png;
                    assertEquals(expectedType, image.getImageType());
                    assertEquals(HtmlSaveOptions.ImageParentTypes.HtmlPage, image.getParentType());
                    observed.add(image.getPdfHostPageNumber() + ":" + image.getHtmlHostPageNumber());
                    return "assets/" + resource.getSupposedFileName();
                }
            });
            options.setSplitIntoPages(true);
            doc.save(dir.resolve("split.html").toString(), options);
            assertEquals(java.util.Arrays.asList("3:1", "1:2"), observed);
            observed.clear();
            options.setSplitIntoPages(false);
            doc.save(new ByteArrayOutputStream(), options);
            assertEquals(java.util.Arrays.asList("3:1", "1:1"), observed);
            observed.clear();
            options.setSplitIntoPages(true);
            options.setCustomHtmlSavingStrategy(new HtmlSaveOptions.HtmlPageMarkupSavingStrategy() {
                @Override public void invoke(HtmlSaveOptions.HtmlPageMarkupSavingInfo info) { }
            });
            doc.save(new ByteArrayOutputStream(), options);
            assertEquals(java.util.Arrays.asList("3:1", "1:2"), observed);
        }
    }

    @Test void bodyOnlyKeepsVisualAndInteractiveContentInSplitAndUnsplitOutput() throws Exception {
        try (Document doc = fixture(2)) {
            for (int pageNo = 1; pageNo <= 2; pageNo++) {
                Page page = doc.getPages().get(pageNo);
                TextFragment text = new TextFragment("PageMarker" + pageNo);
                text.setPosition(new Position(50, 700));
                new TextBuilder(page).appendText(text);
                page.markContentsDirty();
            }
            Page page1 = doc.getPages().get(1);
            LinkAnnotation link = new LinkAnnotation(page1, new Rectangle(48, 695, 180, 718));
            link.setAction(new GoToURIAction("https://example.test/target"));
            page1.getAnnotations().add(link);
            TextBoxField field = new TextBoxField(page1, new Rectangle(40, 500, 160, 525));
            field.setPartialName("exampleField");
            doc.getForm().add(field);

            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setRasterizeVectorGraphics(false);
            options.setHtmlMarkupGenerationMode(HtmlSaveOptions.HtmlMarkupGenerationModes.WriteOnlyBodyContent);
            ByteArrayOutputStream stream = new ByteArrayOutputStream();
            doc.save(stream, options);
            String fragment = stream.toString(StandardCharsets.UTF_8.name());
            assertFragment(fragment);
            assertTrue(fragment.contains("PageMarker1")); assertTrue(fragment.contains("PageMarker2"));
            assertTrue(fragment.contains("href=\"https://example.test/target\""));
            assertTrue(fragment.contains("name=\"exampleField\""));
            assertTrue(fragment.contains("position:absolute;z-index:3;box-sizing:border-box;"));
            assertTrue(fragment.contains("src=\"data:image/"));

            options.setSplitIntoPages(true);
            options.setExplicitListOfSavedPages(new int[] {2, 1});
            doc.save(dir.resolve("body.html").toString(), options);
            String first = Files.readString(dir.resolve("body1.html"), StandardCharsets.UTF_8);
            String second = Files.readString(dir.resolve("body2.html"), StandardCharsets.UTF_8);
            assertFragment(first); assertFragment(second);
            assertTrue(first.contains("PageMarker2")); assertFalse(first.contains("PageMarker1"));
            assertTrue(second.contains("PageMarker1")); assertFalse(second.contains("PageMarker2"));
            assertTrue(second.contains("href=\"https://example.test/target\""));
            assertTrue(second.contains("name=\"exampleField\""));
            assertTrue(first.contains("src=\"data:image/")); assertTrue(second.contains("src=\"data:image/"));
        }
    }

    private void assertFragment(String html) {
        String lower = html.toLowerCase(java.util.Locale.ROOT);
        for (String forbidden : new String[] {"<!doctype", "<html", "</html", "<head", "</head", "<body", "</body", "<style"}) {
            assertFalse(lower.contains(forbidden), forbidden);
        }
        assertTrue(html.contains("position:relative;margin:20px auto;"));
        assertTrue(html.contains("position:absolute;white-space:pre;z-index:2;"));
        assertTrue(html.contains("position:absolute;z-index:1;"));
    }

    @Test void cancelledExternalResourcesUseUniqueFilesWithoutOverwriting() throws Exception {
        try (Document doc = fixture(1)) {
            HtmlSaveOptions options = external();
            options.setCustomResourceSavingStrategy(new HtmlSaveOptions.ResourceSavingStrategy() {
                @Override public String invoke(SaveOptions.ResourceSavingInfo info) {
                    info.setCustomProcessingCancelled(true); return "ignored";
                }
            });
            Path output = dir.resolve("cancel.html");
            doc.save(output.toString(), options);
            Path resources = dir.resolve("cancel_files");
            Path first;
            try (java.util.stream.Stream<Path> paths = Files.list(resources)) { first = paths.findFirst().orElseThrow(); }
            byte[] initial = Files.readAllBytes(first);
            doc.save(output.toString(), options);
            try (java.util.stream.Stream<Path> paths = Files.list(resources)) { assertEquals(2, paths.count()); }
            assertArrayEquals(initial, Files.readAllBytes(first));
            String html = Files.readString(output, StandardCharsets.UTF_8);
            assertTrue(html.contains("cancel_files/"));
            assertFalse(html.contains("src=\"ignored\""));
        }
    }

    @Test void cancelledEmbeddedResourceFallsBackToDataAndStreamExternalFailsExplicitly() throws Exception {
        try (Document doc = fixture(1)) {
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setRasterizeVectorGraphics(false);
            options.setCustomResourceSavingStrategy(new HtmlSaveOptions.ResourceSavingStrategy() {
                @Override public String invoke(SaveOptions.ResourceSavingInfo info) {
                    info.setCustomProcessingCancelled(true); return null;
                }
            });
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out, options);
            assertTrue(out.toString(StandardCharsets.UTF_8.name()).contains("src=\"data:image/"));
            options.setPartsEmbeddingMode(HtmlSaveOptions.PartsEmbeddingModes.EmbedCssOnly);
            IOException ex = assertThrows(IOException.class, () -> doc.save(new ByteArrayOutputStream(), options));
            assertTrue(ex.getMessage().contains("requires a file destination"));
        }
    }

    @Test void exceptionsAndInvalidUrlsAreNotSilentlySwallowed() throws Exception {
        try (Document doc = fixture(1)) {
            HtmlSaveOptions options = external();
            options.setCustomResourceSavingStrategy(new HtmlSaveOptions.ResourceSavingStrategy() {
                @Override public String invoke(SaveOptions.ResourceSavingInfo info) { throw new IllegalStateException("callback failure"); }
            });
            IllegalStateException ex = assertThrows(IllegalStateException.class, () -> doc.save(dir.resolve("bad.html").toString(), options));
            assertEquals("callback failure", ex.getMessage());
            options.setCustomResourceSavingStrategy(new HtmlSaveOptions.ResourceSavingStrategy() {
                @Override public String invoke(SaveOptions.ResourceSavingInfo info) { return ""; }
            });
            assertThrows(IOException.class, () -> doc.save(dir.resolve("bad.html").toString(), options));
            for (String bad : new String[] {"a'b", "a\"b", "a\nb", "a\rb"}) {
                options.setCustomResourceSavingStrategy(new HtmlSaveOptions.ResourceSavingStrategy() {
                    @Override public String invoke(SaveOptions.ResourceSavingInfo info) { return bad; }
                });
                IllegalArgumentException invalid = assertThrows(IllegalArgumentException.class,
                        () -> doc.save(dir.resolve("bad.html").toString(), options));
                assertTrue(invalid.getMessage().contains("Custom resource saving method returned resource path that contains char(s) forbidden"));
            }
        }
    }

    private HtmlSaveOptions external() {
        HtmlSaveOptions options = new HtmlSaveOptions();
        options.setPartsEmbeddingMode(HtmlSaveOptions.PartsEmbeddingModes.EmbedCssOnly);
        options.setRasterizeVectorGraphics(false);
        return options;
    }

    private Document fixture(int count) throws Exception {
        Path imageFile = dir.resolve("fixture.png");
        BufferedImage image = new BufferedImage(12, 12, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 12; y++) for (int x = 0; x < 12; x++) image.setRGB(x, y, (x * 19 << 16) | (y * 19 << 8) | 80);
        ImageIO.write(image, "png", imageFile.toFile());
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        try (Document source = new Document()) {
            for (int i = 0; i < count; i++) {
                Page page = source.getPages().add();
                Image png = new Image(); png.setFile(imageFile.toString()); png.setFixWidth(50); png.setFixHeight(50);
                page.getParagraphs().add(png);
            }
            source.save(pdf);
        }
        return new Document(new ByteArrayInputStream(pdf.toByteArray()));
    }
}
