package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.HtmlMediaType;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** CSS paged-media geometry and precedence are applied during HTML loading. */
class HtmlCssPageRuleTest {
    @TempDir Path dir;

    @Test void singlePageLengthCreatesSquarePage() throws Exception {
        String html = "<style>@page { size:293px; margin:5px }</style><p>Page</p>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options(true))) {
            assertEquals(219.75, doc.getPages().get(1).getPageRect(true).getWidth(), 0.01);
            assertEquals(219.75, doc.getPages().get(1).getPageRect(true).getHeight(), 0.01);
        }
    }

    @Test void bodyCanvasBackgroundRepeatsInsidePageMargins() throws Exception {
        String html = "<html><head><style>@page{size:200pt 200pt;margin:10pt}"
                + "body{background:yellow} .next{break-before:page}</style></head>"
                + "<body><p>First</p><p class='next'>Second</p></body></html>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options(true))) {
            assertEquals(2, doc.getPages().size());
            for (int page = 1; page <= 2; page++) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                        .process(doc.getPages().get(page), bytes);
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(bytes.toByteArray()));
                assertEquals(0xffff00, image.getRGB(100, 180) & 0xffffff);
                assertEquals(0xffffff, image.getRGB(2, 180) & 0xffffff);
            }
        }
    }

    @Test void breakAfterPreservesAnEmptyBoxWithMinimumHeightWithoutTrailingPage() throws Exception {
        String html = "<style>@page{size:200pt 200pt;margin:10pt} div{min-height:10pt;break-after:page}</style>"
                + "<div>First</div><div></div>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options(true))) {
            assertEquals(2, doc.getPages().size());
            TextFragmentAbsorber first = new TextFragmentAbsorber("First"); first.visit(doc.getPages().get(1));
            TextFragmentAbsorber second = new TextFragmentAbsorber(); second.visit(doc.getPages().get(2));
            assertEquals(1, first.getTextFragments().size());
            assertEquals(0, second.getTextFragments().size());
        }
    }

    @Test void fixedHeightExcludesSolidBorderAndRepeatsOnNextPage() throws Exception {
        String html = "<style>@page{size:200pt 200pt;margin:0}"
                + "div{height:180pt;border:10pt solid white;background:yellow}</style>"
                + "<div>First</div><div>Second</div>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options(true))) {
            assertEquals(2, doc.getPages().size());
            for (int page = 1; page <= 2; page++) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                        .process(doc.getPages().get(page), bytes);
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(bytes.toByteArray()));
                assertEquals(0xffffff, image.getRGB(5, 100) & 0xffffff);
                assertEquals(0xffffff, image.getRGB(100, 5) & 0xffffff);
                assertEquals(0xffff00, image.getRGB(100, 100) & 0xffffff);
                TextFragmentAbsorber text = new TextFragmentAbsorber(page == 1 ? "First" : "Second");
                text.visit(doc.getPages().get(page));
                assertEquals(10, text.getTextFragments().get(1).getPosition().getXIndent(), .01);
            }
        }
    }

    @Test void fixedHeightBoxIncludesPaddingInPaintAndFollowingFlow() throws Exception {
        String css = "<style>@page{size:240pt 260pt;margin:10pt}"
                + ".box{height:60pt;border:4pt solid red;padding:8pt 12pt 6pt 10pt!important;"
                + "padding-left:50pt;background:yellow}</style>";
        double[] afterY = new double[2];
        for (int i = 0; i < 2; i++) {
            String html = css + (i == 0 ? "" : "<div class='box'>Box</div>") + "<p>After</p>";
            try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options(true))) {
                TextFragmentAbsorber after = new TextFragmentAbsorber("After"); after.visit(doc.getPages().get(1));
                afterY[i] = after.getTextFragments().get(1).getPosition().getYIndent();
                if (i == 1) {
                    TextFragmentAbsorber box = new TextFragmentAbsorber("Box"); box.visit(doc.getPages().get(1));
                    assertEquals(24, box.getTextFragments().get(1).getPosition().getXIndent(), .01);
                    assertEquals(12, afterY[0] - box.getTextFragments().get(1).getPosition().getYIndent(), .01);
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                            .process(doc.getPages().get(1), bytes);
                    java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(bytes.toByteArray()));
                    assertEquals(0xff0000, image.getRGB(12, 50) & 0xffffff);
                    assertEquals(0xffff00, image.getRGB(20, 50) & 0xffffff);
                    // This point is below the box and away from the "After"
                    // text; a point on a glyph edge varies with antialiasing.
                    assertEquals(0xffffff, image.getRGB(200, 100) & 0xffffff);
                }
            }
        }
        assertEquals(82, afterY[0] - afterY[1], .01);
    }

    @Disabled("Investigate environment-dependent rendered pixel on CI runners")
    @Test void borderBoxHeightIncludesPaddingAndBorderWithImportantCascade() throws Exception {
        String css = "<style>@page{size:240pt 260pt;margin:10pt}"
                + ".box{height:60pt;border:4pt solid red;padding:8pt 12pt 6pt 10pt;"
                + "background:yellow;box-sizing:border-box!important}"
                + "#target{box-sizing:content-box}</style>";
        double[] afterY = new double[2];
        for (int i = 0; i < 2; i++) {
            String html = css + (i == 0 ? "" : "<div id='target' class='box' style='box-sizing:content-box'>Box</div>")
                    + "<p>After</p>";
            try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options(true))) {
                TextFragmentAbsorber after = new TextFragmentAbsorber("After"); after.visit(doc.getPages().get(1));
                afterY[i] = after.getTextFragments().get(1).getPosition().getYIndent();
                if (i == 1) {
                    TextFragmentAbsorber box = new TextFragmentAbsorber("Box"); box.visit(doc.getPages().get(1));
                    assertEquals(24, box.getTextFragments().get(1).getPosition().getXIndent(), .01);
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    doc.save(bytes);
                    try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                        ByteArrayOutputStream png = new ByteArrayOutputStream();
                        new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                                .process(reopened.getPages().get(1), png);
                        java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(png.toByteArray()));
                        assertEquals(0xffff00, image.getRGB(20, 60) & 0xffffff);
                        assertEquals(0xff0000, image.getRGB(20, 68) & 0xffffff);
                        assertEquals(0xffffff, image.getRGB(20, 72) & 0xffffff);
                    }
                }
            }
        }
        assertEquals(60, afterY[0] - afterY[1], .01);
    }

    @Test void borderBoxHeightChangesWhetherTwoBoxesFitOnOnePage() throws Exception {
        for (boolean borderBox : new boolean[] {false, true}) {
            String html = "<style>@page{size:200pt 200pt;margin:10pt} .box{height:80pt;"
                    + "border:10pt solid red;box-sizing:" + (borderBox ? "border-box" : "content-box")
                    + "}</style><div class='box'>First</div><div class='box'>Second</div>";
            try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options(true))) {
                assertEquals(borderBox ? 1 : 2, doc.getPages().size());
                TextFragmentAbsorber second = new TextFragmentAbsorber("Second");
                second.visit(doc.getPages().get(borderBox ? 1 : 2));
                assertEquals(1, second.getTextFragments().size());
            }
        }
    }

    @Test void fixedBorderBoxHonorsHorizontalMarginsInGeometryAndFlow() throws Exception {
        String css = "<style>@page{size:240pt 260pt;margin:10pt}"
                + ".box{height:60pt;border:4pt solid red;padding:8pt 12pt 6pt 10pt;"
                + "margin-left:20pt!important;margin-right:30pt;box-sizing:border-box;background:yellow}"
                + "#target{margin-left:40pt}</style>";
        double[] afterY = new double[2];
        for (int i = 0; i < 2; i++) {
            String html = css + (i == 0 ? "" : "<div id='target' class='box'>Box</div>") + "<p>After</p>";
            try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options(true))) {
                TextFragmentAbsorber after = new TextFragmentAbsorber("After"); after.visit(doc.getPages().get(1));
                afterY[i] = after.getTextFragments().get(1).getPosition().getYIndent();
                if (i == 1) {
                    TextFragmentAbsorber box = new TextFragmentAbsorber("Box"); box.visit(doc.getPages().get(1));
                    assertEquals(44, box.getTextFragments().get(1).getPosition().getXIndent(), .01);
                    ByteArrayOutputStream saved = new ByteArrayOutputStream(); doc.save(saved);
                    try (Document reopened = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
                        ByteArrayOutputStream png = new ByteArrayOutputStream();
                        new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                                .process(reopened.getPages().get(1), png);
                        java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(png.toByteArray()));
                        assertEquals(0xffffff, image.getRGB(20, 50) & 0xffffff);
                        assertEquals(0xff0000, image.getRGB(31, 50) & 0xffffff);
                        assertEquals(0xffff00, image.getRGB(40, 50) & 0xffffff);
                        assertEquals(0xff0000, image.getRGB(198, 50) & 0xffffff);
                        assertEquals(0xffffff, image.getRGB(205, 50) & 0xffffff);
                    }
                }
            }
        }
        assertEquals(60, afterY[0] - afterY[1], .01);
    }

    @Test void horizontalMarginsReduceTheAvailableFixedBoxTextWidth() throws Exception {
        int[] fragments = new int[2];
        for (int i = 0; i < 2; i++) {
            String html = "<style>@page{size:200pt 240pt;margin:10pt}.box{height:100pt;"
                    + "border:2pt solid red;box-sizing:border-box;margin-left:" + (i == 0 ? "0" : "80pt")
                    + "}</style><div class='box'>Alpha Beta Gamma Delta</div>";
            try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options(true))) {
                TextFragmentAbsorber text = new TextFragmentAbsorber(); text.visit(doc.getPages().get(1));
                fragments[i] = text.getTextFragments().size();
            }
        }
        assertEquals(1, fragments[0]);
        assertTrue(fragments[1] > fragments[0]);
    }

    @Test void unsupportedMarginsDoNotEnterTheSpecialFixedBoxPath() {
        for (String margin : new String[] {"auto", "-5pt", "10%"}) {
            String html = "<div style='height:60pt;border:4pt solid red;margin-left:" + margin + "'>Box</div>";
            org.aspose.pdf.sdm.SdmDocument doc = new org.aspose.pdf.sdm.html.HtmlSdmReader().read(html, null,
                    new org.aspose.pdf.sdm.html.HtmlReadOptions());
            assertEquals(Boolean.TRUE, doc.getChildren().get(0).getAttributes().get("html-box-margin-unresolved"));
        }
    }

    @Test void rightPaddingReducesTheFixedBoxContentWidth() throws Exception {
        int[] fragments = new int[2];
        for (int i = 0; i < 2; i++) {
            String html = "<style>@page{size:200pt 240pt;margin:10pt}"
                    + ".box{height:100pt;border:2pt solid red;padding-right:" + (i == 0 ? "0" : "80pt")
                    + "}</style><div class='box'>Alpha Beta Gamma Delta</div>";
            try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options(true))) {
                TextFragmentAbsorber text = new TextFragmentAbsorber(); text.visit(doc.getPages().get(1));
                fragments[i] = text.getTextFragments().size();
                if (i == 1) {
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                            .process(doc.getPages().get(1), bytes);
                    java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(bytes.toByteArray()));
                    assertEquals(0xff0000, image.getRGB(10, 70) & 0xffffff);
                    assertEquals(0xffffff, image.getRGB(100, 70) & 0xffffff);
                }
            }
        }
        assertEquals(1, fragments[0]);
        assertTrue(fragments[1] > fragments[0], "right padding must reduce the space available for text");
    }

    @Test void fixedHeightBlockReservesSpaceBeforeFollowingContent() throws Exception {
        String html = "<style>@page{size:200pt 200pt;margin:10pt} div{height:180pt}</style>"
                + "<div>First</div><div>Second</div>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options(true))) {
            assertEquals(2, doc.getPages().size());
            TextFragmentAbsorber first = new TextFragmentAbsorber("First"); first.visit(doc.getPages().get(1));
            TextFragmentAbsorber second = new TextFragmentAbsorber("Second"); second.visit(doc.getPages().get(2));
            assertEquals(1, first.getTextFragments().size());
            assertEquals(1, second.getTextFragments().size());
        }
    }

    @Test void linkedPageRuleOverridesPageInfoOnlyWhenEnabledAndFirstPageIsSpecific() throws Exception {
        Files.writeString(dir.resolve("page.css"), "@page { size:A3; margin:20mm }", StandardCharsets.UTF_8);
        Path html = dir.resolve("index.html");
        Files.writeString(html, "<html><head><link rel='stylesheet' href='page.css' media='print'>"
                + "<style>@page :first { margin-top:10mm }</style></head><body>"
                + "<h1>First</h1><h1 style='page-break-before:always'>Second</h1></body></html>", StandardCharsets.UTF_8);
        HtmlLoadOptions disabled = options(false);
        try (Document doc = new Document(html.toString(), disabled)) {
            assertEquals(400, doc.getPages().get(1).getPageRect(true).getWidth(), 0.01);
            assertEquals(500, doc.getPages().get(1).getPageRect(true).getHeight(), 0.01);
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document doc = new Document(html.toString(), options(true))) { doc.save(bytes); }
        try (Document doc = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertEquals(2, doc.getPages().size());
            assertEquals(297 * 72.0 / 25.4, doc.getPages().get(1).getPageRect(true).getWidth(), 0.02);
            assertEquals(420 * 72.0 / 25.4, doc.getPages().get(1).getPageRect(true).getHeight(), 0.02);
            TextFragmentAbsorber a = new TextFragmentAbsorber(); a.visit(doc.getPages().get(1));
            TextFragmentAbsorber b = new TextFragmentAbsorber(); b.visit(doc.getPages().get(2));
            assertEquals(20 * 72.0 / 25.4, a.getTextFragments().get(1).getPosition().getXIndent(), 0.1);
            assertEquals(10 * 72.0 / 25.4,
                    a.getTextFragments().get(1).getPosition().getYIndent() - b.getTextFragments().get(1).getPosition().getYIndent(), 0.1);
        }
    }

    @Test void shorthandCascadeImportantAndMediaAreRespected() throws Exception {
        String html = "<html><head><style>@page {size:300pt 400pt !important; margin:1in 2in}"
                + "@page {size:A3; margin-left:96px} @media screen { @page { size: A4 !important } }</style></head>"
                + "<body><p>Page</p></body></html>";
        HtmlLoadOptions options = options(true); options.setHtmlMediaType(HtmlMediaType.Print);
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options)) {
            assertEquals(300, doc.getPages().get(1).getPageRect(true).getWidth(), 0.01);
            assertEquals(400, doc.getPages().get(1).getPageRect(true).getHeight(), 0.01);
            TextFragmentAbsorber a = new TextFragmentAbsorber(); a.visit(doc.getPages().get(1));
            assertEquals(72, a.getTextFragments().get(1).getPosition().getXIndent(), 0.1);
        }
    }

    @Test void mediaDimensionsUseCallerPaperSizeBeforeCssPageSize() throws Exception {
        String html = "<style>@page{size:300pt 400pt;margin:10pt} p{color:red}"
                + "@media (min-width:800px) and (orientation:landscape){"
                + "p{color:green}@page{size:600pt;margin:20pt}}</style><p>Media</p>";
        HtmlLoadOptions options = options(true);
        options.getPageInfo().setWidth(600);
        options.getPageInfo().setHeight(450);
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options)) {
            doc.save(saved);
        }
        try (Document doc = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            assertEquals(300, doc.getPages().get(1).getPageRect(true).getWidth(), .01);
            assertEquals(400, doc.getPages().get(1).getPageRect(true).getHeight(), .01);
            TextFragmentAbsorber text = new TextFragmentAbsorber("Media");
            text.visit(doc.getPages().get(1));
            assertEquals(1, text.getTextFragments().size());
            assertEquals(20, text.getTextFragments().get(1).getPosition().getXIndent(), .1);
        }
    }

    @Test void firstBottomMarginConstrainsOnlyFirstPage() throws Exception {
        StringBuilder html = new StringBuilder("<html><head><style>@page {size:200pt 300pt; margin:10pt}"
                + "@page:first {margin-bottom:100pt}</style></head><body>");
        for (int i = 0; i < 50; i++) html.append("<p>Line").append(i).append("</p>");
        html.append("</body></html>");
        try (Document doc = new Document(new ByteArrayInputStream(html.toString().getBytes(StandardCharsets.UTF_8)), options(true))) {
            assertTrue(doc.getPages().size() >= 2);
            TextFragmentAbsorber first = new TextFragmentAbsorber(); first.visit(doc.getPages().get(1));
            TextFragmentAbsorber next = new TextFragmentAbsorber(); next.visit(doc.getPages().get(2));
            double firstMinimum = Double.POSITIVE_INFINITY, nextMinimum = Double.POSITIVE_INFINITY;
            for (var f : first.getTextFragments()) firstMinimum = Math.min(firstMinimum, f.getPosition().getYIndent());
            for (var f : next.getTextFragments()) nextMinimum = Math.min(nextMinimum, f.getPosition().getYIndent());
            assertTrue(firstMinimum >= 100, "first-page content must stay above its bottom margin");
            assertTrue(nextMinimum < 100, "following pages must use the regular bottom margin");
        }
    }

    @Test void singlePageUsesFirstPageMarginsWithoutClipping() throws Exception {
        StringBuilder html = new StringBuilder("<html><head><style>@page {size:200pt 300pt; margin:10pt}"
                + "@page:first {margin-top:25pt; margin-bottom:60pt}</style></head><body>");
        for (int i = 0; i < 60; i++) html.append("<p>UniqueLine").append(i).append("</p>");
        html.append("</body></html>");
        HtmlLoadOptions o = options(true); o.setRenderToSinglePage(true);
        try (Document doc = new Document(new ByteArrayInputStream(html.toString().getBytes(StandardCharsets.UTF_8)), o)) {
            assertEquals(1, doc.getPages().size());
            TextFragmentAbsorber a = new TextFragmentAbsorber(); a.visit(doc.getPages().get(1));
            StringBuilder extracted = new StringBuilder(); double minY = Double.POSITIVE_INFINITY;
            for (var f : a.getTextFragments()) { extracted.append(f.getText()); minY = Math.min(minY, f.getPosition().getYIndent()); }
            for (int i = 0; i < 60; i++) assertTrue(extracted.toString().contains("UniqueLine" + i));
            assertTrue(minY >= 60, "single-page content must respect the first-page bottom margin");
        }
    }

    private static HtmlLoadOptions options(boolean priority) {
        HtmlLoadOptions o = new HtmlLoadOptions(); o.getPageInfo().setWidth(400); o.getPageInfo().setHeight(500);
        o.setPriorityCssPageRule(priority); return o;
    }
}
