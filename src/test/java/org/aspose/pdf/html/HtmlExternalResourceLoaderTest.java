package org.aspose.pdf.html;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.ImagePlacementAbsorber;
import org.aspose.pdf.LoadOptions;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** External HTML images and CSS are resolved by the supplied loader. */
class HtmlExternalResourceLoaderTest {
    @TempDir Path dir;

    @Test void stylesheetDocumentOrderSurvivesPdfRoundTrip() throws Exception {
        Files.writeString(dir.resolve("blue.css"), "p {color:blue}");
        String link = "<link rel='stylesheet' href='blue.css'>";
        String style = "<style>p {color:red}</style>";
        for (boolean linkLast : new boolean[] {true, false}) {
            String html = "<html><head>" + (linkLast ? style + link : link + style)
                    + "</head><body><p>OrderText</p></body></html>";
            ByteArrayOutputStream saved = new ByteArrayOutputStream();
            try (Document doc = fromHtml(html, new HtmlLoadOptions(dir.toString()))) { doc.save(saved); }
            try (Document doc = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
                TextFragmentAbsorber absorber = new TextFragmentAbsorber("OrderText");
                absorber.visit(doc.getPages().get(1));
                assertEquals(1, absorber.getTextFragments().size());
                org.aspose.pdf.Color color = absorber.getTextFragments().get(1).getTextState().getForegroundColor();
                assertEquals(linkLast ? 0 : 255, Math.round(color.getR() * 255));
                assertEquals(linkLast ? 255 : 0, Math.round(color.getB() * 255));
            }
        }
    }

    @Test void pageWrapperPreservesTextAndImage() throws Exception {
        String encoded = java.util.Base64.getEncoder().encodeToString(image());
        String html = "<html><body><page size='A4'><div><p>Visible</p>"
                + "<img src='data:image/png;base64," + encoded + "'/></div></page></body></html>";
        try (Document doc = fromHtml(html, new HtmlLoadOptions())) {
            TextFragmentAbsorber text = new TextFragmentAbsorber("Visible");
            text.visit(doc.getPages().get(1));
            assertEquals(1, text.getTextFragments().size());
            ImagePlacementAbsorber images = new ImagePlacementAbsorber();
            doc.getPages().get(1).accept(images);
            assertEquals(1, images.getImagePlacements().size());
        }
    }

    @Test void imagePositionRespectsContainerBorderPaddingAndCssCascade() throws Exception {
        String encoded = java.util.Base64.getEncoder().encodeToString(image());
        String html = "<html><head><style>.box {border: 2px solid black; padding: 4px;}"
                + ".logo {position:absolute; left:12px; margin:0 0 0 5px;}"
                + "</style></head><body><div class='box'><img class='logo' "
                + "style='margin-left:8px' src='data:image/png;base64," + encoded
                + "'/></div></body></html>";
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.getPageInfo().getMargin().setLeft(20);
        try (Document doc = fromHtml(html, options)) {
            ImagePlacementAbsorber images = new ImagePlacementAbsorber();
            doc.getPages().get(1).accept(images);
            assertEquals(1, images.getImagePlacements().size());
            // CSS pixels are 3/4 pt: 20pt page margin + (2 + 4 + 12 + 8)px.
            assertEquals(39.5, images.getImagePlacements().get(0).getRectangle().getLLX(), .01);
        }
    }

    @Test void callbackLoadsImageAndEncodedCssAndSkipsInlineResources() throws Exception {
        byte[] image = image();
        List<String> requests = new ArrayList<>();
        HtmlLoadOptions o = new HtmlLoadOptions(dir.toString());
        o.setPriorityCssPageRule(true);
        o.setCustomLoaderOfExternalResources(uri -> {
            requests.add(uri);
            if ("virtual.css".equals(uri)) {
                LoadOptions.ResourceLoadingResult r = new LoadOptions.ResourceLoadingResult(
                        "@page {size:300pt 400pt} p {color:#a00000}".getBytes(StandardCharsets.ISO_8859_1));
                r.setEncodingIfKnown(StandardCharsets.ISO_8859_1);
                return r;
            }
            assertEquals("virtual.bin", uri);
            LoadOptions.ResourceLoadingResult r = new LoadOptions.ResourceLoadingResult(image);
            r.setMIMETypeIfKnown("image/png");
            return r;
        });
        String html = "<html><head><link rel='stylesheet' href='virtual.css'/><style>p {font-size:12pt}</style></head>"
                + "<body><p>LoaderText</p><img src='virtual.bin'/><img src='data:image/png;base64,"
                + java.util.Base64.getEncoder().encodeToString(image) + "'/></body></html>";
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document doc = fromHtml(html, o)) { doc.save(saved); }
        assertEquals(List.of("virtual.css", "virtual.bin"), requests,
                "linked CSS should be loaded once even when @page rules are collected");
        try (Document doc = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            assertEquals(300, doc.getPages().get(1).getPageRect(true).getWidth(), .01);
            TextFragmentAbsorber text = new TextFragmentAbsorber("LoaderText");
            text.visit(doc.getPages().get(1));
            assertEquals(160, Math.round(text.getTextFragments().get(1).getTextState().getForegroundColor().getR() * 255));
            ImagePlacementAbsorber images = new ImagePlacementAbsorber();
            doc.getPages().get(1).accept(images);
            assertEquals(2, images.getImagePlacements().size());
        }
    }

    @Test void cancellationFallsBackToFilesystemAndNoCallbackUsesSamePath() throws Exception {
        Files.write(dir.resolve("fallback.png"), image());
        String html = "<p>Text</p><img src='fallback.png'/>";
        HtmlLoadOptions o = new HtmlLoadOptions(dir.toString());
        List<String> requests = new ArrayList<>();
        o.setCustomLoaderOfExternalResources(uri -> {
            requests.add(uri);
            LoadOptions.ResourceLoadingResult r = new LoadOptions.ResourceLoadingResult(new byte[0]);
            r.setLoadingCancelled(true);
            return r;
        });
        assertEquals(1, imageCount(html, o));
        assertEquals(List.of("fallback.png"), requests);
        assertEquals(1, imageCount(html, new HtmlLoadOptions(dir.toString())));
    }

    @Test void reportedFailureDoesNotReadFallbackAndThrownFailurePropagates() throws Exception {
        Files.write(dir.resolve("fallback.png"), image());
        HtmlLoadOptions o = new HtmlLoadOptions(dir.toString());
        o.setCustomLoaderOfExternalResources(uri -> {
            LoadOptions.ResourceLoadingResult r = new LoadOptions.ResourceLoadingResult(new byte[0]);
            r.setExceptionOfLoadingIfAny(new IllegalArgumentException("unavailable"));
            return r;
        });
        assertEquals(0, imageCount("<img src='fallback.png'/>", o));
        o.setCustomLoaderOfExternalResources(uri -> { throw new IllegalStateException("loader failure"); });
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> fromHtml("<img src='fallback.png'/>", o));
        assertTrue(error.getMessage().contains("loader failure"));
    }

    @Test void standaloneLinkedImageLoadsAndItsLinkCoversTheImageAfterReopen() throws Exception {
        byte[] png = image();
        Files.write(dir.resolve("linked.png"), png);
        String html = "<p>Before</p><a href='https://example.org/target'><img src='linked.png'/></a><p>After</p>";
        for (boolean custom : new boolean[] {false, true}) {
            List<String> requests = new ArrayList<>();
            HtmlLoadOptions o = new HtmlLoadOptions(dir.toString());
            if (custom) o.setCustomLoaderOfExternalResources(uri -> {
                requests.add(uri);
                return new LoadOptions.ResourceLoadingResult(png);
            });
            ByteArrayOutputStream saved = new ByteArrayOutputStream();
            try (Document doc = fromHtml(html, o)) { doc.save(saved); }
            if (custom) assertEquals(List.of("linked.png"), requests);
            try (Document doc = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
                ImagePlacementAbsorber images = new ImagePlacementAbsorber();
                doc.getPages().get(1).accept(images);
                assertEquals(1, images.getImagePlacements().size());
                assertEquals(1, doc.getPages().get(1).getAnnotations().size());
                org.aspose.pdf.annotations.LinkAnnotation link = assertInstanceOf(
                        org.aspose.pdf.annotations.LinkAnnotation.class,
                        doc.getPages().get(1).getAnnotations().get(1));
                org.aspose.pdf.UriAction action = assertInstanceOf(org.aspose.pdf.UriAction.class, link.getAction());
                assertEquals("https://example.org/target", action.getUri());
                org.aspose.pdf.Rectangle image = images.getImagePlacements().get(0).getRectangle();
                assertEquals(image.getLLX(), link.getRect().getLLX(), .01);
                assertEquals(image.getLLY(), link.getRect().getLLY(), .01);
                assertEquals(image.getURX(), link.getRect().getURX(), .01);
                assertEquals(image.getURY(), link.getRect().getURY(), .01);
            }
        }
    }

    private static int imageCount(String html, HtmlLoadOptions options) throws Exception {
        try (Document doc = fromHtml(html, options)) {
            ImagePlacementAbsorber images = new ImagePlacementAbsorber();
            doc.getPages().get(1).accept(images);
            return images.getImagePlacements().size();
        }
    }

    private static Document fromHtml(String html, HtmlLoadOptions options) throws Exception {
        return new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options);
    }

    private static byte[] image() throws Exception {
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0xffcc0000);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return bytes.toByteArray();
    }
}
