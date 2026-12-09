package org.aspose.pdf.engine.text;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.aspose.pdf.text.TextFragmentCollection;
import org.aspose.pdf.text.TextState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Text state changes apply only to text shown after each operator. */
class TextExtractorStateChangeTest {
    @Test
    void largeBackwardTjAdjustmentSeparatesSingleGlyphColumnRuns() throws Exception {
        TextFragmentCollection fragments = extractContent(
                "BT /F1 8 Tf 1 0 0 1 100 100 Tm [(1) 4 (0) 2800 (9)] TJ ET");
        assertEquals(2, fragments.size());
        assertEquals("10", fragments.get(1).getText());
        assertEquals("9", fragments.get(2).getText());
        assertTrue(fragments.get(2).getRectangle().getURX()
                < fragments.get(1).getRectangle().getLLX());
    }

    @Test
    void nestedGraphicsRestoreRecoversTextParametersAndFontSize() throws Exception {
        String content = "BT /F1 12 Tf 1 Tc 2 Tw 90 Tz 3 Ts 1 0 0 1 20 160 Tm (before) Tj ET "
                + "q BT /F1 20 Tf 5 Tc 6 Tw 80 Tz 7 Ts 1 0 0 1 20 130 Tm (inner) Tj ET "
                + "q BT 9 Tc 1 0 0 1 20 100 Tm (nested) Tj ET Q "
                + "BT 1 0 0 1 20 70 Tm (middle) Tj ET Q "
                + "BT 1 0 0 1 20 40 Tm (after) Tj ET";
        TextFragmentCollection fragments = extractContent(content);
        assertEquals(5, fragments.size());
        assertEquals(9, fragments.get(3).getTextState().getCharacterSpacing(), 0.0001);
        TextState middle = fragments.get(4).getTextState();
        assertEquals(20, middle.getFontSize(), 0.0001);
        assertEquals(5, middle.getCharacterSpacing(), 0.0001);
        assertEquals(6, middle.getWordSpacing(), 0.0001);
        assertEquals(80, middle.getHorizontalScaling(), 0.0001);
        assertEquals(7, middle.getTextRise(), 0.0001);
        TextState after = fragments.get(5).getTextState();
        assertEquals(12, after.getFontSize(), 0.0001);
        assertEquals(1, after.getCharacterSpacing(), 0.0001);
        assertEquals(2, after.getWordSpacing(), 0.0001);
        assertEquals(90, after.getHorizontalScaling(), 0.0001);
        assertEquals(3, after.getTextRise(), 0.0001);
    }

    @Test
    void characterSpacingChangesDoNotRewritePreviousFragment() throws Exception {
        TextFragmentCollection f = extractAfterRoundTrip("2 Tc");
        assertEquals(0, state(f, 1).getCharacterSpacing(), 0.0001);
        assertEquals(2, state(f, 2).getCharacterSpacing(), 0.0001);
    }

    @Test
    void wordSpacingChangesDoNotRewritePreviousFragment() throws Exception {
        TextFragmentCollection f = extractAfterRoundTrip("3 Tw");
        assertEquals(0, state(f, 1).getWordSpacing(), 0.0001);
        assertEquals(3, state(f, 2).getWordSpacing(), 0.0001);
    }

    @Test
    void horizontalScaleChangesDoNotRewritePreviousFragment() throws Exception {
        TextFragmentCollection f = extractAfterRoundTrip("80 Tz");
        assertEquals(100, state(f, 1).getHorizontalScaling(), 0.0001);
        assertEquals(80, state(f, 2).getHorizontalScaling(), 0.0001);
    }

    @Test
    void renderingModeChangesDoNotRewritePreviousFragment() throws Exception {
        TextFragmentCollection f = extractAfterRoundTrip("2 Tr");
        assertEquals(0, state(f, 1).getRenderingMode());
        assertEquals(2, state(f, 2).getRenderingMode());
    }

    @Test
    void nestedClippingAndRestoreMarkOnlyFullyClippedTextInvisible() throws Exception {
        String content = "q 0 0 200 200 re W n "
                + "BT /F1 12 Tf 1 0 0 1 20 100 Tm (visible) Tj ET "
                + "q 0 0 10 10 re W n BT /F1 12 Tf 1 0 0 1 20 100 Tm (hidden) Tj ET Q "
                + "BT /F1 12 Tf 1 0 0 1 20 80 Tm (restored) Tj ET Q";
        TextFragmentCollection fragments = extractContent(content);
        assertEquals(3, fragments.size());
        assertFalse(fragments.get(1).getTextState().isInvisible());
        assertTrue(fragments.get(2).getTextState().isInvisible());
        assertFalse(fragments.get(3).getTextState().isInvisible());
    }

    @Test
    void opaqueCoverHidesEarlierTextButNotLaterText() throws Exception {
        TextFragmentCollection fragments = extractContent(
                "BT /F1 12 Tf 1 0 0 1 20 100 Tm (covered) Tj ET "
                + "0 0 200 200 re f "
                + "BT /F1 12 Tf 1 0 0 1 20 80 Tm (later) Tj ET");
        assertEquals(2, fragments.size());
        assertTrue(fragments.get(1).getTextState().isInvisible());
        assertFalse(fragments.get(2).getTextState().isInvisible());
    }

    @Test
    void transparentOrClippedFillDoesNotHideEarlierText() throws Exception {
        TextFragmentCollection fragments = extractContent(
                "BT /F1 12 Tf 1 0 0 1 20 100 Tm (visible) Tj ET "
                + "q /Half gs 0 0 200 200 re f Q "
                + "q /Overprint gs 0 0 200 200 re f Q "
                + "q 0 0 10 10 re W n 0 0 200 200 re f Q");
        assertEquals(1, fragments.size());
        assertFalse(fragments.get(1).getTextState().isInvisible());
    }

    @Test
    void partialCoverageKeepsTextVisible() throws Exception {
        TextFragmentCollection fragments = extractContent(
                "BT /F1 12 Tf 1 0 0 1 20 100 Tm (partially covered) Tj ET "
                + "15 90 12 30 re f");
        assertEquals(1, fragments.size());
        assertFalse(fragments.get(1).getTextState().isInvisible());
    }

    private static TextFragmentCollection extractContent(String content) throws Exception {
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            PdfDictionary font = new PdfDictionary();
            font.set("Type", PdfName.of("Font"));
            font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            PdfDictionary half = new PdfDictionary();
            half.set("ca", new org.aspose.pdf.engine.pdfobjects.PdfFloat(0.5));
            PdfDictionary states = new PdfDictionary();
            states.set("Half", half);
            PdfDictionary overprint = new PdfDictionary();
            overprint.set("op", org.aspose.pdf.engine.pdfobjects.PdfBoolean.TRUE);
            states.set("Overprint", overprint);
            resources.set("ExtGState", states);
            page.getPdfDictionary().set(PdfName.RESOURCES, resources);
            page.getPdfDictionary().set(PdfName.CONTENTS,
                    new PdfStream(content.getBytes(StandardCharsets.US_ASCII)));
            doc.save(saved);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            absorber.visit(reopened.getPages().get(1));
            return absorber.getTextFragments();
        }
    }

    private static TextState state(TextFragmentCollection fragments, int index) {
        assertEquals(index == 1 ? "before" : "after", fragments.get(index).getText());
        return fragments.get(index).getTextState();
    }

    private static TextFragmentCollection extractAfterRoundTrip(String change) throws Exception {
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            PdfDictionary font = new PdfDictionary();
            font.set("Type", PdfName.of("Font"));
            font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set(PdfName.RESOURCES, resources);
            String content = "BT /F1 12 Tf 1 0 0 1 50 700 Tm (before) Tj "
                    + change + " (after) Tj ET";
            page.getPdfDictionary().set(PdfName.CONTENTS,
                    new PdfStream(content.getBytes(StandardCharsets.US_ASCII)));
            doc.save(saved);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            absorber.visit(reopened.getPages().get(1));
            assertEquals(2, absorber.getTextFragments().size());
            return absorber.getTextFragments();
        }
    }
}
