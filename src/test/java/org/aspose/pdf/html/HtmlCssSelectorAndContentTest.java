package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.sdm.Container;
import org.aspose.pdf.sdm.Paragraph;
import org.aspose.pdf.sdm.Run;
import org.aspose.pdf.sdm.SdmDocument;
import org.aspose.pdf.sdm.html.HtmlSdmReader;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlCssSelectorAndContentTest {
    @Test void customAndContentElementsPreserveInlineTextAfterPdfRoundTrip() throws Exception {
        String html = "<div>Before <content style='color:green'>middle <my-word>nested</my-word>"
                + "<span style='display:none'>hidden</span></content> after</div>";
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            doc.save(bytes);
        }
        try (Document doc = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            TextAbsorber text = new TextAbsorber(); text.visit(doc.getPages().get(1));
            String value = text.getText().replaceAll("\\s+", " ");
            assertTrue(value.contains("Before middle nested after"), value);
            assertFalse(value.contains("hidden"));
            TextFragmentAbsorber before = new TextFragmentAbsorber("Before"); before.visit(doc.getPages().get(1));
            TextFragmentAbsorber middle = new TextFragmentAbsorber("middle"); middle.visit(doc.getPages().get(1));
            TextFragmentAbsorber after = new TextFragmentAbsorber("after"); after.visit(doc.getPages().get(1));
            assertEquals(before.getTextFragments().get(1).getPosition().getYIndent(),
                    middle.getTextFragments().get(1).getPosition().getYIndent(), .05);
            assertEquals(before.getTextFragments().get(1).getPosition().getYIndent(),
                    after.getTextFragments().get(1).getPosition().getYIndent(), .05);
            assertTrue(after.getTextFragments().get(1).getPosition().getXIndent()
                    > middle.getTextFragments().get(1).getPosition().getXIndent());
        }
    }

    @Test void customElementWithBlockDisplayCreatesFlowBoundary() throws Exception {
        String html = "<style>my-note{display:block}</style><div>Before<my-note>Middle</my-note>After</div>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            double lastY = Double.POSITIVE_INFINITY;
            for (String word : new String[] {"Before", "Middle", "After"}) {
                TextFragmentAbsorber found = new TextFragmentAbsorber(word); found.visit(doc.getPages().get(1));
                assertEquals(1, found.getTextFragments().size());
                double y = found.getTextFragments().get(1).getPosition().getYIndent();
                assertTrue(y < lastY, word + " should appear on a later line");
                lastY = y;
            }
        }
    }

    @Test void inlineCustomElementWithNestedBlockSplitsTheFlow() throws Exception {
        String html = "<div>Before<my-wrap>Top<div>Block</div>Bottom</my-wrap>After</div>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextAbsorber text = new TextAbsorber(); text.visit(doc.getPages().get(1));
            String value = text.getText();
            int before = value.indexOf("Before"), top = value.indexOf("Top"), block = value.indexOf("Block");
            int bottom = value.indexOf("Bottom"), after = value.indexOf("After");
            assertTrue(before >= 0 && before < top && top < block && block < bottom && bottom < after, value);
        }
    }
    @Test void colorCascadeRespectsImportanceInheritanceAndInvalidValues() {
        String html = "<style>p{color:red!important} #strong{color:blue}"
                + ".invalid{color:invalid!important} .later{color:green!important}</style>"
                + "<p id='strong' style='color:blue'>Important</p>"
                + "<p class='later' style='color:blue!important'>Inline</p>"
                + "<p class='invalid'>Invalid</p>"
                + "<div style='color:green'><span style='color:blue;color:unset'>Inherited</span></div>"
                + "<div style='color:green'><span style='color:initial'>Initial</span></div>"
                + "<div><span style='color:/* inline comment */blue'>Comment</span></div>"
                + "<div style='color:green'><span style='color:blue;color:inherit'>Inherit</span></div>";
        SdmDocument doc = new HtmlSdmReader().read(html, null, null);
        assertEquals(0xffff0000, style((Paragraph) doc.getChildren().get(0)).getColor());
        assertEquals(0xff0000ff, style((Paragraph) doc.getChildren().get(1)).getColor());
        assertEquals(0xffff0000, style((Paragraph) doc.getChildren().get(2)).getColor());
        Paragraph inherited = (Paragraph) ((Container) doc.getChildren().get(3)).getChildren().get(0);
        assertEquals(0xff008000, style(inherited).getColor());
        Paragraph initial = (Paragraph) ((Container) doc.getChildren().get(4)).getChildren().get(0);
        assertNull(style(initial));
        Paragraph comment = (Paragraph) ((Container) doc.getChildren().get(5)).getChildren().get(0);
        assertEquals(0xff0000ff, style(comment).getColor());
        Paragraph explicit = (Paragraph) ((Container) doc.getChildren().get(6)).getChildren().get(0);
        assertEquals(0xff008000, style(explicit).getColor());
    }

    @Test void stylesheetCommentsDoNotAlterQuotedGeneratedContent() throws Exception {
        String html = "<style>/* outside */p::before{content:'a/*b*/c';}"
                + "p{color:/* comment */green}</style><p>Text</p>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextAbsorber text = new TextAbsorber(); text.visit(doc.getPages().get(1));
            assertTrue(text.getText().contains("a/*b*/c"), text.getText());
        }
    }

    @Test void mixedInlineTextKeepsItsParagraphBackground() throws Exception {
        String html = "<p style='background:green;color:white'>Start <em>emphasis</em></p>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                    .process(doc.getPages().get(1), bytes);
            java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(bytes.toByteArray()));
            TextFragmentAbsorber text = new TextFragmentAbsorber("Start"); text.visit(doc.getPages().get(1));
            int y = (int) Math.round(doc.getPages().get(1).getPageRect(true).getHeight()
                    - text.getTextFragments().get(1).getPosition().getYIndent() - 6);
            assertEquals(0x008000, image.getRGB(image.getWidth() / 2, y) & 0xffffff);
        }
    }

    @Test void positiveTopMarginsCollapseThroughDisplayContents() throws Exception {
        String[] bodies = {
                "<div style='margin-top:100px'><div style='display:contents;margin-top:2000px'>"
                        + "<div style='margin-top:300px'>Target</div></div></div>",
                "<div style='margin-top:300px'>Target</div>"
        };
        double[] gap = new double[2];
        for (int i = 0; i < bodies.length; i++) {
            String html = "<p>Before</p>" + bodies[i];
            try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
                TextFragmentAbsorber before = new TextFragmentAbsorber("Before"); before.visit(doc.getPages().get(1));
                TextFragmentAbsorber target = new TextFragmentAbsorber("Target"); target.visit(doc.getPages().get(1));
                gap[i] = before.getTextFragments().get(1).getPosition().getYIndent()
                        - target.getTextFragments().get(1).getPosition().getYIndent();
            }
        }
        assertTrue(gap[0] >= 225);
        assertEquals(gap[1], gap[0], .01);
    }

    @Test void fragmentMetadataAndStylesDoNotConsumeFlowSpace() throws Exception {
        double[] y = new double[2];
        for (int i = 0; i < 2; i++) {
            String prefix = i == 0 ? "" : "<link rel='help' href='about:blank'><meta name='x' content='y'>"
                    + "<style>div{color:black}</style><script>ignored()</script>";
            String html = prefix + "<div>Content</div>";
            try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
                TextFragmentAbsorber found = new TextFragmentAbsorber("Content");
                found.visit(doc.getPages().get(1));
                y[i] = found.getTextFragments().get(1).getPosition().getYIndent();
            }
        }
        assertEquals(y[0], y[1], .01);
    }

    @Test void floatsCanShareARowWithoutFillingTheEntireWidth() throws Exception {
        String html = "<style>.col{float:left;width:25%}</style><div>"
                + "<div class='col'>One</div><div class='col'>Two</div><div class='col'>Three</div></div>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            double previousX = -1, firstY = 0;
            for (String word : new String[] {"One", "Two", "Three"}) {
                TextFragmentAbsorber found = new TextFragmentAbsorber(word);
                found.visit(doc.getPages().get(1));
                var pos = found.getTextFragments().get(1).getPosition();
                assertTrue(pos.getXIndent() > previousX);
                if (previousX >= 0) assertEquals(firstY, pos.getYIndent(), .05);
                else firstY = pos.getYIndent();
                previousX = pos.getXIndent();
            }
        }
    }

    @Test void responsiveColumnsStackBelowBreakpointAndShareRowAboveIt() throws Exception {
        String html = "<style>@media (min-width:992px){.col{float:left;width:50%}}</style>"
                + "<div><div class='col'>Alpha</div><div class='col'>Beta</div></div>";
        for (int i = 0; i < 2; i++) {
            HtmlLoadOptions options = new HtmlLoadOptions();
            options.getPageInfo().setWidth(i == 0 ? 595 : 744);
            try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options)) {
                TextFragmentAbsorber a = new TextFragmentAbsorber("Alpha");
                TextFragmentAbsorber b = new TextFragmentAbsorber("Beta");
                a.visit(doc.getPages().get(1)); b.visit(doc.getPages().get(1));
                var first = a.getTextFragments().get(1).getPosition();
                var second = b.getTextFragments().get(1).getPosition();
                if (i == 0) {
                    assertTrue(second.getYIndent() < first.getYIndent(), "below the breakpoint columns stack");
                } else {
                    assertEquals(first.getYIndent(), second.getYIndent(), .05);
                    assertTrue(second.getXIndent() > first.getXIndent(), "at the breakpoint columns float side by side");
                }
            }
        }
    }

    @Test void relativeFontSizeUsesParentInsteadOfOverriddenHeadingSize() throws Exception {
        String html = "<style>body{font-size:14px} h1{font-size:36px}"
                + ".cda .title{font-size:1.09em}</style>"
                + "<div class='cda'><h1 class='title'>Heading</h1></div>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextFragmentAbsorber text = new TextFragmentAbsorber("Heading");
            text.visit(doc.getPages().get(1));
            // PDF text output rounds the emitted size to one decimal place.
            assertEquals(11.445, text.getTextFragments().get(1).getTextState().getFontSize(), .06);
        }
    }

    @Test void inlineElementWithBlockDisplayStartsANewLine() throws Exception {
        String html = "<style>label{display:block}</style><div>Before<label>Label</label>After</div>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            double lastY = Double.POSITIVE_INFINITY;
            for (String word : new String[] {"Before", "Label", "After"}) {
                TextFragmentAbsorber found = new TextFragmentAbsorber(word);
                found.visit(doc.getPages().get(1));
                double y = found.getTextFragments().get(1).getPosition().getYIndent();
                assertTrue(y < lastY, word + " should start on a following line");
                lastY = y;
            }
        }
    }

    @Test void supportedBorderBoxMarginsAffectPositionAndFollowingFlow() throws Exception {
        double[][] positions = new double[2][3];
        for (int i = 0; i < 2; i++) {
            String margin = i == 0 ? "" : "margin:8pt 12pt 10pt 15pt;";
            String html = "<div style='border:1pt solid black;" + margin + "'>Box</div><p>Next</p>";
            try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
                TextFragmentAbsorber box = new TextFragmentAbsorber("Box"); box.visit(doc.getPages().get(1));
                TextFragmentAbsorber next = new TextFragmentAbsorber("Next"); next.visit(doc.getPages().get(1));
                positions[i][0] = box.getTextFragments().get(1).getPosition().getXIndent();
                positions[i][1] = box.getTextFragments().get(1).getPosition().getYIndent();
                positions[i][2] = next.getTextFragments().get(1).getPosition().getYIndent();
            }
        }
        assertEquals(15, positions[1][0] - positions[0][0], .05);
        assertEquals(8, positions[0][1] - positions[1][1], .05);
        assertEquals(18, positions[0][2] - positions[1][2], .05);
    }

    @Test void positionedContentsUseCoordinatesAcrossFixedHeightFragments() throws Exception {
        String html = "<div style='position:relative;height:150pt'>"
                + "<div style='position:absolute;top:5pt'>First</div>"
                + "<div style='position:absolute;top:110pt'>Second</div></div><p>After</p>";
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.getPageInfo().setWidth(200); options.getPageInfo().setHeight(140);
        options.getPageInfo().getMargin().setLeft(20); options.getPageInfo().getMargin().setRight(20);
        options.getPageInfo().getMargin().setTop(20); options.getPageInfo().getMargin().setBottom(20);
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options)) {
            assertEquals(2, doc.getPages().size());
            TextAbsorber first = new TextAbsorber(); first.visit(doc.getPages().get(1));
            TextAbsorber second = new TextAbsorber(); second.visit(doc.getPages().get(2));
            assertTrue(first.getText().contains("First"), first.getText());
            assertFalse(first.getText().contains("Second"), first.getText());
            assertTrue(second.getText().contains("Second"), second.getText());
            assertTrue(second.getText().contains("After"), second.getText());
            assertFalse(second.getText().contains("First"), second.getText());
            TextFragmentAbsorber positioned = new TextFragmentAbsorber("Second");
            positioned.visit(doc.getPages().get(2));
            double y = positioned.getTextFragments().get(1).getPosition().getYIndent();
            assertTrue(y > 80 && y < 120, "second fragment coordinate: " + y);
        }
    }

    @Test void solidContainerBorderContinuesAcrossPagesWithoutAnInteriorTopEdge() throws Exception {
        StringBuilder html = new StringBuilder("<div style='border:3pt solid #ff0000'>");
        for (int i = 0; i < 18; i++) html.append("<p>Line ").append(i).append("</p>");
        html.append("</div>");
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.getPageInfo().setWidth(200); options.getPageInfo().setHeight(140);
        options.getPageInfo().getMargin().setLeft(20); options.getPageInfo().getMargin().setRight(20);
        options.getPageInfo().getMargin().setTop(20); options.getPageInfo().getMargin().setBottom(20);
        try (Document doc = new Document(new ByteArrayInputStream(html.toString().getBytes(StandardCharsets.UTF_8)), options)) {
            assertTrue(doc.getPages().size() >= 2);
            for (int page = 1; page <= 2; page++) {
                java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
                new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                        .process(doc.getPages().get(page), output);
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(output.toByteArray()));
                assertEquals(0xff0000, image.getRGB(20, 60) & 0xffffff, "side on page " + page);
                assertEquals(page == 1 ? 0xff0000 : 0xffffff, image.getRGB(100, 20) & 0xffffff,
                        "top edge on page " + page);
            }
        }
    }

    @Test void containerBackgroundContinuesAcrossPages() throws Exception {
        StringBuilder html = new StringBuilder("<div style='background-color:red'>");
        for (int i = 0; i < 18; i++) html.append("<p>Line ").append(i).append("</p>");
        html.append("</div>");
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.getPageInfo().setWidth(200); options.getPageInfo().setHeight(140);
        options.getPageInfo().getMargin().setLeft(20); options.getPageInfo().getMargin().setRight(20);
        options.getPageInfo().getMargin().setTop(20); options.getPageInfo().getMargin().setBottom(20);
        try (Document doc = new Document(new ByteArrayInputStream(html.toString().getBytes(StandardCharsets.UTF_8)), options)) {
            assertTrue(doc.getPages().size() >= 2);
            for (int page = 1; page <= 2; page++) {
                java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
                new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                        .process(doc.getPages().get(page), output);
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(output.toByteArray()));
                int y = page == 1 ? 115 : 25;
                assertEquals(0xff0000, image.getRGB(25, y) & 0xffffff, "page " + page);
            }
        }
    }

    @Test void mediaTypeSelectsScreenOrPrintRules() {
        String html = "<style>@media print{p::after{content:' PRINT'}}"
                + "@media screen{p::after{content:' SCREEN'}}</style><p>Body</p>";
        org.aspose.pdf.sdm.html.HtmlReadOptions options = new org.aspose.pdf.sdm.html.HtmlReadOptions();
        options.setMediaType(org.aspose.pdf.HtmlMediaType.Screen);
        SdmDocument screen = new HtmlSdmReader().read(html, null, options);
        String screenText = ((Paragraph) screen.getChildren().get(0)).getInline().stream()
                .filter(run -> run instanceof Run).map(run -> ((Run) run).getText())
                .collect(java.util.stream.Collectors.joining());
        assertEquals("Body SCREEN", screenText);
        options.setMediaType(org.aspose.pdf.HtmlMediaType.Print);
        SdmDocument print = new HtmlSdmReader().read(html, null, options);
        String printText = ((Paragraph) print.getChildren().get(0)).getInline().stream()
                .filter(run -> run instanceof Run).map(run -> ((Run) run).getText())
                .collect(java.util.stream.Collectors.joining());
        assertEquals("Body PRINT", printText);
    }

    @Test void consecutiveFloatsThatFillARowAreSideBySide() throws Exception {
        String html = "<style>.col{float:left;width:25%}</style><div>"
                + "<div class='col'>One</div><div class='col'>Two</div>"
                + "<div class='col'>Three</div><div class='col'>Four</div></div>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            double previousX = -1, firstY = 0;
            for (String word : new String[] {"One", "Two", "Three", "Four"}) {
                TextFragmentAbsorber found = new TextFragmentAbsorber(word);
                found.visit(doc.getPages().get(1));
                var pos = found.getTextFragments().get(1).getPosition();
                assertTrue(pos.getXIndent() > previousX);
                if (previousX >= 0) assertEquals(firstY, pos.getYIndent(), .05);
                else firstY = pos.getYIndent();
                previousX = pos.getXIndent();
            }
        }
    }

    @Test void nestedContainerBackgroundsAndPaddingRenderInOrder() throws Exception {
        String html = "<div style='padding:10pt;background-color:red'>"
                + "<div style='padding:5pt;background-color:blue'><p>Text</p></div></div>";
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.getPageInfo().getMargin().setLeft(40);
        options.getPageInfo().getMargin().setTop(40);
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options)) {
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
            new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                    .process(doc.getPages().get(1), output);
            java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(output.toByteArray()));
            assertEquals(0xff0000, image.getRGB(45, 45) & 0xffffff);
            assertEquals(0x0000ff, image.getRGB(52, 52) & 0xffffff);
        }
    }

    @Test void preformattedTabsAdvanceToEightColumnStops() throws Exception {
        String html = "<pre>A\tB\n12345678\tC</pre>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextAbsorber text = new TextAbsorber();
            text.visit(doc.getPages().get(1));
            assertTrue(text.getText().contains("A       B"), text.getText());
            assertTrue(text.getText().contains("12345678        C"), text.getText());
        }
    }

    @Test void nestedTableSectionsAreNotCopiedIntoOuterTable() {
        String html = "<table><tr><td>Outer<table><tbody><tr><td>Inner</td></tr>"
                + "</tbody></table></td></tr></table>";
        SdmDocument doc = new HtmlSdmReader().read(html, null, null);
        org.aspose.pdf.sdm.Table table = (org.aspose.pdf.sdm.Table) doc.getChildren().get(0);
        assertEquals(1, table.getRows().size());
        assertEquals(1, table.getRows().get(0).getCells().size());
        assertTrue(table.getRows().get(0).getCells().get(0).getChildren().stream()
                .anyMatch(child -> child instanceof org.aspose.pdf.sdm.Table));
    }

    @Test void listStyleNoneSuppressesOnlyTheSpecifiedMarker() throws Exception {
        String html = "<style>li.no-marker{list-style-type:none}</style>"
                + "<ul><li class='no-marker'>First</li><li>Second</li></ul>";
        SdmDocument doc = new HtmlSdmReader().read(html, null, null);
        org.aspose.pdf.sdm.ListBlock list = (org.aspose.pdf.sdm.ListBlock) doc.getChildren().get(0);
        assertEquals(Boolean.TRUE, list.getItems().get(0).getAttributes().get("html-list-marker-none"));
        assertFalse(list.getItems().get(1).getAttributes().containsKey("html-list-marker-none"));
        String ordered = "<ol><li style='list-style-type:none'>First</li><li>Second</li></ol>";
        try (Document rendered = new Document(new ByteArrayInputStream(ordered.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextAbsorber text = new TextAbsorber();
            text.visit(rendered.getPages().get(1));
            assertFalse(text.getText().contains("1."), text.getText());
            assertTrue(text.getText().contains("2."), text.getText());
        }
    }

    @Test void tableBackgroundAttributesRespectCellAndCssPrecedence() {
        String html = "<table bgcolor='#112233'><tr bgcolor='#445566'>"
                + "<td>Row</td><td bgcolor='#778899'>Cell</td>"
                + "<td bgcolor='#778899' style='background-color:#abcdef'>CSS</td></tr>"
                + "<tr><td>Table</td></tr></table>";
        SdmDocument doc = new HtmlSdmReader().read(html, null, null);
        org.aspose.pdf.sdm.Table table = (org.aspose.pdf.sdm.Table) doc.getChildren().get(0);
        var cells = table.getRows().get(0).getCells();
        assertEquals(0xff445566, cells.get(0).getStyle().getBackground());
        assertEquals(0xff778899, cells.get(1).getStyle().getBackground());
        assertEquals(0xffabcdef, cells.get(2).getStyle().getBackground());
        assertEquals(0xff112233, table.getRows().get(1).getCells().get(0).getStyle().getBackground());
    }

    @Test void unavailableImageUsesItsStylesheetDimensions() throws Exception {
        double withoutImage = imageAfterY("");
        String html = "<style>.picture img{width:40pt;height:20pt}</style>"
                + "<div class='picture'><img src='missing-sized.png'></div>";
        assertEquals(20, withoutImage - imageAfterY(html), .05);
    }

    private static double imageAfterY(String prefix) throws Exception {
        try (Document doc = new Document(new ByteArrayInputStream((prefix + "<p>After</p>").getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextFragmentAbsorber after = new TextFragmentAbsorber("After");
            after.visit(doc.getPages().get(1));
            return after.getTextFragments().get(1).getPosition().getYIndent();
        }
    }

    @Test void emptyTableCellReservesItsDeclaredHeight() throws Exception {
        assertEquals(15, spacerPosition(10) - spacerPosition(30), .05);
    }

    private static double spacerPosition(int px) throws Exception {
        String html = "<table><tr><td>Before</td></tr><tr><td height='" + px
                + "'></td></tr><tr><td>After</td></tr></table>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextFragmentAbsorber after = new TextFragmentAbsorber("After");
            after.visit(doc.getPages().get(1));
            return after.getTextFragments().get(1).getPosition().getYIndent();
        }
    }

    @Test void unavailableUnsizedImageDisplaysItsAlternativeText() throws Exception {
        String html = "<p>Before</p><img src='not-present.png' alt='Company logo'><p>After</p>";
        HtmlSdmReader reader = new HtmlSdmReader();
        reader.read(html, null, null);
        assertTrue(reader.getReport().getExternalImages().contains("not-present.png"));
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextAbsorber text = new TextAbsorber();
            text.visit(doc.getPages().get(1));
            assertTrue(text.getText().contains("Company logo"), text.getText());
            TextFragmentAbsorber before = new TextFragmentAbsorber("Before");
            TextFragmentAbsorber after = new TextFragmentAbsorber("After");
            before.visit(doc.getPages().get(1));
            after.visit(doc.getPages().get(1));
            assertTrue(before.getTextFragments().get(1).getPosition().getYIndent()
                    - after.getTextFragments().get(1).getPosition().getYIndent() < 80);
        }
    }

    @Test void unavailablePercentageWidthImageDisplaysAlternativeText() throws Exception {
        String html = "<style>img{width:100%}</style><img src='not-present.png' alt='Header image'>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextAbsorber text = new TextAbsorber();
            text.visit(doc.getPages().get(1));
            assertTrue(text.getText().contains("Header image"), text.getText());
        }
    }

    @Test void compactTableRowsUseTheirActualFontSize() throws Exception {
        assertTrue(tableRowSpacing(6) < tableRowSpacing(12) - 3);
    }

    private static double tableRowSpacing(int fontSize) throws Exception {
        String html = "<table><tr style='font-size:" + fontSize + "pt'><td>First</td></tr>"
                + "<tr style='font-size:" + fontSize + "pt'><td>Second</td></tr></table>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextFragmentAbsorber first = new TextFragmentAbsorber("First");
            TextFragmentAbsorber second = new TextFragmentAbsorber("Second");
            first.visit(doc.getPages().get(1));
            second.visit(doc.getPages().get(1));
            return first.getTextFragments().get(1).getPosition().getYIndent()
                    - second.getTextFragments().get(1).getPosition().getYIndent();
        }
    }

    @Test void tableCellsInheritRowTextStyleAndCanOverrideIt() {
        String html = "<table><tr style='font-size:18pt;color:red'>"
                + "<td>Inherited</td><td style='font-size:9pt'>Override</td>"
                + "</tr></table>";
        SdmDocument doc = new HtmlSdmReader().read(html, null, null);
        org.aspose.pdf.sdm.Table table = (org.aspose.pdf.sdm.Table) doc.getChildren().get(0);
        var cells = table.getRows().get(0).getCells();
        var inherited = style((Paragraph) cells.get(0).getChildren().get(0));
        var overridden = style((Paragraph) cells.get(1).getChildren().get(0));
        assertEquals(18, inherited.getFontSize(), .01);
        assertEquals(9, overridden.getFontSize(), .01);
        assertEquals(0xffff0000, inherited.getColor());
        assertEquals(inherited.getColor(), overridden.getColor());
    }

    @Test void collapsibleWhitespacePseudoElementsDoNotCreateBlankBlockLines() throws Exception {
        assertEquals(clearfixAfterY(false), clearfixAfterY(true), .01);
    }

    private static double clearfixAfterY(boolean withPseudo) throws Exception {
        String css = withPseudo ? ".row::before,.row::after{content:' ';display:table}" : "";
        String html = "<html><head><style>" + css + "</style></head><body>"
                + "<div class='row'><p>First</p></div><p>After</p></body></html>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextFragmentAbsorber after = new TextFragmentAbsorber("After");
            after.visit(doc.getPages().get(1));
            return after.getTextFragments().get(1).getPosition().getYIndent();
        }
    }
    @Test void htmlLanguageAttributeEqualityIgnoresAsciiCaseButRemainsExact() {
        String html = "<style>p[lang='es']{font-weight:bold} p[data-code='es']{font-style:italic}</style>"
                + "<p lang='ES' data-code='ES'>Match</p><p lang='es-MX'>No match</p>";
        SdmDocument doc = new HtmlSdmReader().read(html, null, null);
        var matched = style((Paragraph) doc.getChildren().get(0));
        assertTrue(matched.isBold());
        assertFalse(matched.isItalic());
        assertNull(style((Paragraph) doc.getChildren().get(1)));
    }
    @Test void attributeSelectorsRespectExplicitCaseFlagsAndQuotedOperators() {
        String html = "<style>"
                + "p[data-code='abc' i]{font-weight:bold}"
                + "p[data-code='abc' s]{font-style:italic}"
                + "p[data-code='abc' İ]{font-style:italic}"
                + "p[data-op='a~=b']{color:red}"
                + "p[data-bracket='x]y']{text-decoration:underline}"
                + "p[lang='en' s]{font-style:italic}"
                + "p[data-non='ä' i]{font-style:italic}"
                + "p[data-code^='']{color:blue}"
                + "</style><p data-code='AbC' data-op='a~=b' data-bracket='x]y' data-non='Ä' lang='EN'>Text</p>";
        SdmDocument doc = new HtmlSdmReader().read(html, null, null);
        var computed = style((Paragraph) doc.getChildren().get(0));
        assertTrue(computed.isBold());
        assertFalse(computed.isItalic());
        assertTrue(computed.isUnderline());
        assertEquals(0xffff0000, computed.getColor());
    }
    @Test void specificityBeatsLaterLessSpecificRules() {
        String html = "<html><head><style>p.target {font-weight:bold} .target {font-weight:normal}"
                + "#item {font-style:italic} p.target {font-style:normal}</style></head>"
                + "<body><p id='item' class='target'>Text</p></body></html>";
        SdmDocument doc = new HtmlSdmReader().read(html, null, null);
        var style = style((Paragraph) doc.getChildren().get(0));
        assertTrue(style.isBold());
        assertTrue(style.isItalic());
    }
    @Test void combinatorsAndStructuralPseudoClassesMatchOnlyTheIntendedElements() {
        String html = "<html><head><style>"
                + ".outer > p:first-child {font-weight:bold}"
                + ".outer > p:nth-child(2) {font-style:italic}"
                + ".outer > p:last-child {color:red}"
                + ".outer + p {font-weight:bold}"
                + ".outer ~ p {font-style:italic}"
                + "</style></head><body><div class='outer'><p>One</p><p>Two</p>"
                + "<div><p>Nested</p></div></div><p>Adjacent</p><p>Later</p></body></html>";
        SdmDocument doc = new HtmlSdmReader().read(html, null, null);
        Container outer = (Container) doc.getChildren().get(0);
        assertTrue(style((Paragraph) outer.getChildren().get(0)).isBold());
        assertTrue(style((Paragraph) outer.getChildren().get(1)).isItalic());
        Paragraph nested = (Paragraph) ((Container) outer.getChildren().get(2)).getChildren().get(0);
        assertNull(style(nested), "child combinator must not match a deeper descendant");
        assertTrue(style((Paragraph) doc.getChildren().get(1)).isBold());
        assertTrue(style((Paragraph) doc.getChildren().get(1)).isItalic());
        assertFalse(style((Paragraph) doc.getChildren().get(2)).isBold());
        assertTrue(style((Paragraph) doc.getChildren().get(2)).isItalic());
    }

    @Test void pseudoElementsGenerateTextAndAbsoluteMarkerDoesNotShiftFlow() throws Exception {
        String css = "p::before{content:'[' attr(data-label) '] ';color:red}"
                + "p::after{content:'\\21'} .marker::before{content:'*';position:absolute;left:-1em}";
        String html = "<html><head><style>" + css + "</style></head><body>"
                + "<p data-label='ID'>Alpha</p><div class='marker'>Beta</div></body></html>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextAbsorber text = new TextAbsorber();
            text.visit(doc.getPages().get(1));
            String result = text.getText();
            assertTrue(result.contains("[ID]"), result);
            assertTrue(result.contains("Alpha"), result);
            assertTrue(result.contains("!"), result);
            assertTrue(result.contains("*"), result);
            assertTrue(result.contains("Beta"), result);
        }
    }

    @Test void generatedStringsCanContainCssPunctuationAndMultilineComments() throws Exception {
        String html = "<html><head><style>/* multi\nline comment */ p::before{content:'{x;y}'}"
                + "</style></head><body><p>Alpha</p></body></html>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextAbsorber text = new TextAbsorber();
            text.visit(doc.getPages().get(1));
            assertTrue(text.getText().contains("{x;y}"), text.getText());
        }
    }

    private static org.aspose.pdf.sdm.TextStyle style(Paragraph paragraph) {
        return ((Run) paragraph.getInline().get(0)).getStyle();
    }
}
