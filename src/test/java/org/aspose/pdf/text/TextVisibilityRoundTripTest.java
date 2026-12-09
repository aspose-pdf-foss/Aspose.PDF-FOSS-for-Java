package org.aspose.pdf.text;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TextVisibilityRoundTripTest {
    @Test
    void fragmentBackgroundSurvivesReplacingSegmentAndSpacingIsAdditional() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.getPageInfo().setWidth(200);
            page.getPageInfo().setHeight(200);
            page.getPageInfo().getMargin().setLeft(20);
            page.getPageInfo().getMargin().setRight(20);
            page.getPageInfo().getMargin().setTop(20);
            page.getPageInfo().getMargin().setBottom(20);
            TextFragment fragment = new TextFragment();
            fragment.setInLineParagraph(true);
            fragment.getTextState().setBackgroundColor(org.aspose.pdf.Color.fromRgb(0, 1, 0));
            fragment.getSegments().clear();
            TextSegment segment = new TextSegment("alpha\nbeta");
            segment.getTextState().setFontSize(10);
            segment.getTextState().setLineSpacing(13);
            fragment.getSegments().add(segment);
            page.getParagraphs().add(fragment);
            document.save(bytes);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            Page page = reopened.getPages().get(1);
            TextFragmentAbsorber alpha = new TextFragmentAbsorber("alpha");
            TextFragmentAbsorber beta = new TextFragmentAbsorber("beta");
            alpha.visit(page);
            beta.visit(page);
            assertEquals(1, alpha.getTextFragments().size());
            assertEquals(1, beta.getTextFragments().size());
            assertEquals(23, alpha.getTextFragments().get(1).getPosition().getYIndent()
                    - beta.getTextFragments().get(1).getPosition().getYIndent(), 0.1);
            ByteArrayOutputStream image = new ByteArrayOutputStream();
            new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72)).process(page, image);
            java.awt.image.BufferedImage pixels = javax.imageio.ImageIO.read(new ByteArrayInputStream(image.toByteArray()));
            boolean hasGreenBackground = false;
            for (int y = 35; y < 45; y++) {
                for (int x = 20; x < 45; x++) {
                    hasGreenBackground |= (pixels.getRGB(x, y) & 0xffffff) == 0x00ff00;
                }
            }
            assertTrue(hasGreenBackground);
            assertEquals(0xffffff, pixels.getRGB(175, 37) & 0xffffff);
            assertEquals(0xffffff, pixels.getRGB(21, 50) & 0xffffff);
        }
    }

    @Test
    void segmentBackgroundDoesNotFillTheRestOfTheLine() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.getPageInfo().setWidth(200);
            page.getPageInfo().setHeight(200);
            page.getPageInfo().getMargin().setLeft(20);
            page.getPageInfo().getMargin().setRight(20);
            page.getPageInfo().getMargin().setTop(20);
            TextFragment fragment = new TextFragment("abc");
            fragment.getTextState().setFontSize(10);
            fragment.getTextState().setBackgroundColor(org.aspose.pdf.Color.fromRgb(0, 1, 0));
            page.getParagraphs().add(fragment);
            document.save(bytes);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            ByteArrayOutputStream image = new ByteArrayOutputStream();
            new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                    .process(reopened.getPages().get(1), image);
            java.awt.image.BufferedImage pixels = javax.imageio.ImageIO.read(new ByteArrayInputStream(image.toByteArray()));
            boolean hasGreenBackground = false;
            for (int y = 20; y < 32; y++) {
                for (int x = 20; x < 36; x++) {
                    hasGreenBackground |= (pixels.getRGB(x, y) & 0xffffff) == 0x00ff00;
                }
            }
            assertTrue(hasGreenBackground);
            assertEquals(0xffffff, pixels.getRGB(175, 24) & 0xffffff);
        }
    }

    @Test
    void paragraphUnicodeSurvivesFontFallbackAndRoundTrip() throws Exception {
        org.aspose.pdf.text.Font font = FontRepository.findFont("Arial Unicode MS");
        org.junit.jupiter.api.Assumptions.assumeTrue(font.getFontData() != null);
        org.junit.jupiter.api.Assumptions.assumeTrue(
                org.aspose.pdf.engine.font.ttf.FontDiskLookup.loadByExactBasename("simsun") != null);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment fragment = new TextFragment("Latin \u041f\u0440\u0438\u0432\u0435\u0442 \u4e2d\u6587");
            fragment.getTextState().setFont(font);
            page.getParagraphs().add(fragment);
            document.save(bytes);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            TextAbsorber absorber = new TextAbsorber();
            absorber.visit(reopened.getPages().get(1));
            String text = absorber.getText();
            assertTrue(text.contains("Latin"), text);
            assertTrue(text.contains("\u041f\u0440\u0438\u0432\u0435\u0442"), text);
            assertTrue(text.contains("\u4e2d\u6587"), text);
            assertFalse(text.contains("?"), text);
            TextFragmentAbsorber latin = new TextFragmentAbsorber("Latin");
            TextFragmentAbsorber chinese = new TextFragmentAbsorber("\u4e2d\u6587");
            latin.visit(reopened.getPages().get(1));
            chinese.visit(reopened.getPages().get(1));
            assertEquals(1, latin.getTextFragments().size());
            assertEquals(1, chinese.getTextFragments().size());
            assertTrue(chinese.getTextFragments().get(1).getPosition().getXIndent()
                    - latin.getTextFragments().get(1).getPosition().getXIndent() < 150);
            ByteArrayOutputStream image = new ByteArrayOutputStream();
            new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                    .process(reopened.getPages().get(1), image);
            java.awt.image.BufferedImage pixels = javax.imageio.ImageIO.read(new ByteArrayInputStream(image.toByteArray()));
            long ink = 0;
            for (int y = 0; y < pixels.getHeight(); y++) {
                for (int x = 0; x < pixels.getWidth(); x++) {
                    if ((pixels.getRGB(x, y) & 0xffffff) != 0xffffff) ink++;
                }
            }
            assertTrue(ink > 40, "rendered page should contain text ink");
        }
    }

    @Test
    void paragraphUsesSystemFallbackWhenRequestedFontIsMissing() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(
                org.aspose.pdf.engine.font.ttf.FontDiskLookup.loadByExactBasename("tahoma") != null
                || org.aspose.pdf.engine.font.ttf.FontDiskLookup.loadByExactBasenameRecursive("DejaVuSans") != null);
        org.aspose.pdf.text.Font font = new org.aspose.pdf.text.Font("MissingFamilyForUnicodeTest");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment fragment = new TextFragment("Test \u041f\u0440\u0438\u0432\u0435\u0442");
            fragment.getTextState().setFont(font);
            page.getParagraphs().add(fragment);
            document.save(bytes);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            TextAbsorber absorber = new TextAbsorber();
            absorber.visit(reopened.getPages().get(1));
            assertTrue(absorber.getText().contains("\u041f\u0440\u0438\u0432\u0435\u0442"), absorber.getText());
            assertFalse(absorber.getText().contains("?"), absorber.getText());
        }
    }

    @Test
    void explicitNoEmbeddingChoiceIsRespectedForUnicodeParagraph() throws Exception {
        org.aspose.pdf.text.Font font = FontRepository.findFont("Arial");
        org.junit.jupiter.api.Assumptions.assumeTrue(font.getFontData() != null);
        font.setEmbedded(false);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment fragment = new TextFragment("Test \u041f\u0440\u0438\u0432\u0435\u0442");
            fragment.getTextState().setFont(font);
            page.getParagraphs().add(fragment);
            document.save(bytes);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts = reopened.getPages().get(1)
                    .getResources().getFonts();
            org.aspose.pdf.engine.pdfobjects.PdfDictionary first = fonts.getDictionary("F1");
            assertNotNull(first);
            assertEquals("Type1", first.getNameAsString("Subtype"));
        }
    }

    @Test
    void nonstandardUnembeddedFontUsesExplicitFallbackWidths() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment fragment = new TextFragment("iiii");
            fragment.getTextState().setFontName("UnknownFontForWidthTest");
            fragment.getTextState().setFontSize(10);
            fragment.setPosition(new Position(30, 700));
            new TextBuilder(page).appendText(fragment);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            document.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                TextFragmentAbsorber absorber = new TextFragmentAbsorber("iiii");
                reopened.getPages().get(1).accept(absorber);
                assertEquals(1, absorber.getTextFragments().size());
                assertEquals(8.88, absorber.getTextFragments().get(1).getRectangle().getWidth(), 0.02);
            }
        }
    }

    @Test
    void textBuilderDrawsUnderlinedSegmentWithoutDecoratingHiddenText() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextBuilder builder = new TextBuilder(page);
            TextFragment visible = new TextFragment("visible");
            visible.getTextState().setUnderline(true);
            visible.setPosition(new Position(30, 700));
            builder.appendText(visible);
            TextFragment hidden = new TextFragment("hidden");
            hidden.getTextState().setUnderline(true);
            hidden.getTextState().setInvisible(true);
            hidden.setPosition(new Position(30, 650));
            builder.appendText(hidden);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            document.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                boolean insideText = false;
                int rectangles = 0;
                for (org.aspose.pdf.Operator op : reopened.getPages().get(1).getContents()) {
                    if ("BT".equals(op.getName())) insideText = true;
                    if ("ET".equals(op.getName())) insideText = false;
                    if ("re".equals(op.getName())) {
                        assertFalse(insideText);
                        rectangles++;
                    }
                }
                assertEquals(1, rectangles);
                TextFragmentAbsorber absorber = new TextFragmentAbsorber("visible");
                reopened.getPages().get(1).accept(absorber);
                assertEquals(1, absorber.getTextFragments().size());
            }
        }
    }

    @Test
    void paragraphVisibilityDoesNotLeakToFollowingParagraph() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment hidden = new TextFragment("hidden");
            hidden.getTextState().setInvisible(true);
            page.getParagraphs().add(hidden);
            page.getParagraphs().add(new TextFragment("visible"));
            assertStates(document, true, false);
        }
    }

    @Test
    void builderHonorsInvisibleAndRestoresFollowingSegment() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment hidden = new TextFragment("hidden");
            hidden.getTextState().setInvisible(true);
            TextBuilder builder = new TextBuilder(page);
            builder.appendText(hidden);
            builder.appendText(new TextFragment("visible"));
            assertStates(document, true, false);
        }
    }

    @Test
    void underlinedParagraphEmitsFilledPathOutsideTextObject() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment fragment = new TextFragment("underlined");
            fragment.getTextState().setUnderline(true);
            page.getParagraphs().add(fragment);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            document.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                boolean inText = false;
                boolean foundRectangle = false;
                boolean foundFill = false;
                for (org.aspose.pdf.Operator op : reopened.getPages().get(1).getContents()) {
                    if ("BT".equals(op.getName())) inText = true;
                    if ("ET".equals(op.getName())) inText = false;
                    if ("re".equals(op.getName())) {
                        assertFalse(inText);
                        foundRectangle = true;
                    }
                    if (foundRectangle && "f".equals(op.getName())) foundFill = true;
                }
                assertTrue(foundRectangle);
                assertTrue(foundFill);
            }
        }
    }

    @Test
    void newPagesInheritIndependentDocumentPageDefaults() throws Exception {
        try (Document document = new Document()) {
            document.getPageInfo().setWidth(250);
            document.getPageInfo().getMargin().setLeft(2);
            Page page = document.getPages().add();
            document.getPageInfo().setWidth(300);
            assertEquals(250, page.getPageInfo().getWidth());
            assertEquals(2, page.getPageInfo().getMargin().getLeft());
            page.getParagraphs().add(new TextFragment("text"));
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            document.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                assertEquals(250, reopened.getPages().get(1).getMediaBox().getWidth(), 0.01);
                TextFragmentAbsorber absorber = new TextFragmentAbsorber("text");
                reopened.getPages().get(1).accept(absorber);
                assertEquals(2, absorber.getTextFragments().get(1).getPosition().getXIndent(), 0.1);
            }
        }
    }

    @Test
    void nonemptySegmentKeepsStyleWhenFragmentStartsEmpty() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment fragment = new TextFragment();
            TextSegment segment = new TextSegment("underlined blue");
            segment.getTextState().setForegroundColor(org.aspose.pdf.Color.fromRgb(0, 0, 1));
            segment.getTextState().setUnderline(true);
            fragment.addSegment(segment);
            page.getParagraphs().add(fragment);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            document.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                Page saved = reopened.getPages().get(1);
                TextFragmentAbsorber absorber = new TextFragmentAbsorber();
                saved.accept(absorber);
                assertEquals(1, absorber.getTextFragments().size());
                assertEquals(1, absorber.getTextFragments().get(1).getTextState().getForegroundColor().getB(), 0.001);
                assertTrue(java.util.stream.StreamSupport.stream(saved.getContents().spliterator(), false)
                        .anyMatch(op -> "re".equals(op.getName())));
            }
        }
    }

    private static void assertStates(Document document, boolean first, boolean second) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        document.save(bytes);
        try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            reopened.getPages().get(1).accept(absorber);
            assertEquals(2, absorber.getTextFragments().size());
            assertEquals(first, absorber.getTextFragments().get(1).getTextState().isInvisible());
            assertEquals(second, absorber.getTextFragments().get(2).getTextState().isInvisible());
        }
    }
}
