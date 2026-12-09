package org.aspose.pdf.text;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.OperatorCollection;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.engine.pdfobjects.PdfString;
import org.aspose.pdf.operators.SetGlyphsPositionShowText;
import org.aspose.pdf.operators.SelectFont;
import org.aspose.pdf.operators.ShowText;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Sprint 28 Part A/B — correctness of {@link TextFragmentAbsorber} search and the
 * extract→replace→save→reload pipeline. Written "tests first" to triage which
 * behaviours are actually broken before changing the matching engine.
 */
public class TextFragmentAbsorberCorrectnessTest {

    @Test
    void replaceLogicalRtlMatchStoredInVisualOrder() throws Exception {
        byte[] source;
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            PdfDictionary cid = new PdfDictionary();
            cid.set("Subtype", PdfName.of("CIDFontType2"));
            PdfArray descendants = new PdfArray(); descendants.add(cid);
            PdfDictionary font = new PdfDictionary();
            font.set("Subtype", PdfName.of("Type0"));
            font.set("Encoding", PdfName.of("Identity-H"));
            font.set("DescendantFonts", descendants);
            String cmap = "1 begincodespacerange <0000> <FFFF> endcodespacerange "
                    + "5 beginbfchar <0001> <0627> <0002> <0628> <0003> <0031> "
                    + "<0004> <0032> <0005> <0033> endbfchar";
            font.set("ToUnicode", new PdfStream(cmap.getBytes(StandardCharsets.US_ASCII)));
            PdfDictionary fonts = new PdfDictionary(); fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary(); resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream("BT /F1 12 Tf 72 700 Td <00020001> Tj ET"
                    .getBytes(StandardCharsets.US_ASCII));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out); source = out.toByteArray();
        }
        byte[] result;
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("\u0627\u0628");
            document.getPages().get(1).accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            absorber.getTextFragments().get(1).setText("123");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out); result = out.toByteArray();
        }
        assertEquals(1, find(result, "123", null));
        assertEquals(0, find(result, "\u0627\u0628", null));
    }

    @Test
    void wrappedReplacementUsesPageSpaceBeyondShortPlaceholder() throws Exception {
        byte[] source = buildSameLine("slot", " ", 72, 110);
        String replacement = "A replacement that fits on one line";
        byte[] result;
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("slot");
            absorber.setTextReplaceOptions(new TextReplaceOptions(
                    TextReplaceOptions.ReplaceAdjustment.WholeWordsHyphenation));
            document.getPages().get(1).accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            absorber.getTextFragments().get(1).setText(replacement);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out); result = out.toByteArray();
        }
        assertEquals(1, find(result, replacement, null));
        assertEquals(0, find(result, "slot", null));
    }

    @Test
    void wrappedReplacementKeepsFirstLineLowerEdgeAfterReopening() throws Exception {
        byte[] source = buildPdf("placeholder");
        double originalY;
        byte[] result;
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("placeholder");
            absorber.setTextReplaceOptions(new TextReplaceOptions(
                    TextReplaceOptions.ReplaceAdjustment.WholeWordsHyphenation));
            document.getPages().get(1).accept(absorber);
            TextFragment match = absorber.getTextFragments().get(1);
            originalY = match.getRectangle().getLLY();
            match.setText("replacement");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out); result = out.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(result))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("replacement");
            document.getPages().get(1).accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            assertEquals(originalY, absorber.getTextFragments().get(1).getRectangle().getLLY(), 0.02);
        }
    }

    @Test
    void extractionPreservesSpaceWhenContentStreamReturnsToEarlierColumn() throws Exception {
        byte[] source;
        try (Document document = new Document(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Page page = document.getPages().add();
            TextBuilder builder = new TextBuilder(page);
            for (int i = 0; i < 3; i++) {
                TextFragment fragment = new TextFragment(new String[] {"right", " ", "left"}[i]);
                fragment.setPosition(new Position(new double[] {100, 200, 50}[i], 700));
                builder.appendText(fragment);
            }
            document.save(output);
            source = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            document.getPages().get(1).accept(absorber);
            assertEquals(3, absorber.getTextFragments().size());
            assertEquals(" ", absorber.getTextFragments().get(2).getText());
        }
    }

    @Test
    void regexSearchSeparatesNonAdjacentColumnsInReverseContentOrder() throws Exception {
        byte[] source = buildSameLine("right", "left", 300, 50);
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("\\S+", new TextSearchOptions(true));
            document.getPages().get(1).accept(absorber);
            assertEquals(2, absorber.getTextFragments().size());
            assertEquals("right", absorber.getTextFragments().get(1).getText());
            assertEquals("left", absorber.getTextFragments().get(2).getText());
        }
    }

    @Test
    void regexDoesNotReturnSyntheticLeadingSpaceBetweenColumns() throws Exception {
        byte[] source = buildSameLine("@", "test", 300, 50);
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("[a-zA-Z0-9 ]+", new TextSearchOptions(true));
            document.getPages().get(1).accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            assertEquals("test", absorber.getTextFragments().get(1).getText());
            assertEquals(1, absorber.getTextFragments().get(1).getSegments().size());
        }
    }

    @Test
    void textExtractionKeepsSpacesBetweenShortUppercaseWords() throws Exception {
        byte[] source = buildPdf("DO NOT INSTALL THE FOLLOWING COMPONENTS: R1,", "R3 AND R4.");
        for (TextExtractionOptions.TextFormattingMode mode : new TextExtractionOptions.TextFormattingMode[] {
                TextExtractionOptions.TextFormattingMode.Pure, TextExtractionOptions.TextFormattingMode.Raw}) {
            try (Document document = new Document(new ByteArrayInputStream(source))) {
                TextAbsorber absorber = new TextAbsorber(new TextExtractionOptions(mode));
                document.getPages().accept(absorber);
                assertTrue(absorber.getText().contains("DO NOT INSTALL THE FOLLOWING COMPONENTS: R1,"));
                assertTrue(absorber.getText().contains("R3 AND R4."));
            }
        }
    }

    @Test
    void pureExtractionRetainsGapFollowingAnExplicitSpace() throws Exception {
        byte[] source = buildSameLine("A ", "B", 100, 150);
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            TextAbsorber absorber = new TextAbsorber(new TextExtractionOptions(
                    TextExtractionOptions.TextFormattingMode.Pure));
            document.getPages().accept(absorber);
            assertTrue(absorber.getText().contains("A  "), absorber.getText());
        }
    }

    @Test
    void pureExtractionFindsWordsInIndividuallyPositionedGlyphs() throws Exception {
        byte[] source;
        try (Document document = new Document(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Page page = document.getPages().add();
            TextBuilder builder = new TextBuilder(page);
            String glyphs = "ABCD";
            double[] positions = {100, 108.1, 118, 126.1};
            for (int i = 0; i < glyphs.length(); i++) {
                TextFragment fragment = new TextFragment(glyphs.substring(i, i + 1));
                fragment.setPosition(new Position(positions[i], 700));
                builder.appendText(fragment);
            }
            document.save(output);
            source = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            TextAbsorber absorber = new TextAbsorber(new TextExtractionOptions(
                    TextExtractionOptions.TextFormattingMode.Pure));
            document.getPages().accept(absorber);
            assertEquals("AB CD", absorber.getText());
        }
    }

    @Test
    void replacementFallsBackWhenSimpleFontCannotEncodeSuffix() throws Exception {
        byte[] source;
        try (Document document = new Document(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Page page = document.getPages().add();
            String cmap = "/CIDInit /ProcSet findresource begin\n12 dict begin\nbegincmap\n"
                    + "1 begincodespacerange\n<00> <FF>\nendcodespacerange\n"
                    + "2 beginbfrange\n<00> <00> <0100>\n<05> <FF> <0105>\nendbfrange\n"
                    + "4 beginbfchar\n<01> <0041>\n<02> <0020>\n<03> <0050>\n<04> <0048>\nendbfchar\n"
                    + "endcmap\nCMapName currentdict /CMap defineresource pop\nend\nend\n";
            PdfDictionary font = new PdfDictionary();
            font.set("Type", PdfName.of("Font"));
            font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            font.set("ToUnicode", new PdfStream(cmap.getBytes(StandardCharsets.US_ASCII)));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream("BT /F1 12 Tf 72 700 Td [<0102> -100 <0304>] TJ <01> Tj ET"
                    .getBytes(StandardCharsets.US_ASCII));
            document.save(output);
            source = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("PH");
            document.getPages().get(1).accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            absorber.getTextFragments().get(1).setText("2");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            byte[] updated = output.toByteArray();
            assertEquals(1, find(updated, "2", null));
            assertEquals(0, find(updated, "PH", null));
            assertEquals(2, find(updated, "A", null));
            absorber.getTextFragments().get(1).setText("3");
            ByteArrayOutputStream second = new ByteArrayOutputStream();
            document.save(second);
            assertEquals(1, find(second.toByteArray(), "3", null));
            assertEquals(0, find(second.toByteArray(), "2", null));
            assertEquals(2, find(second.toByteArray(), "A", null));
        }
    }

    @Test
    void subsetFallbackPreservesNeighborPositionAndTextAfterReopening() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(FontRepository.findFont("Times New Roman")
                .hasGlyphs("XX"), "Times New Roman is required for this fallback");
        byte[] source;
        try (Document document = new Document(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Page page = document.getPages().add();
            PdfDictionary descriptor = new PdfDictionary();
            descriptor.set("CharSet", new PdfString("/A/B/C/space"));
            PdfDictionary font = new PdfDictionary();
            font.set("Type", PdfName.of("Font"));
            font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            font.set("Encoding", PdfName.of("WinAnsiEncoding"));
            font.set("FontDescriptor", descriptor);
            font.set("FirstChar", PdfInteger.valueOf(32));
            font.set("LastChar", PdfInteger.valueOf(90));
            PdfArray widths = new PdfArray();
            for (int i = 32; i <= 90; i++) widths.add(PdfInteger.valueOf(600));
            font.set("Widths", widths);
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            fonts.set("F2", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream("BT /F1 12 Tf 72 700 Td [(AA ) -100 (B) 50 (B) -70] TJ /F2 12 Tf ( CC) Tj ET"
                    .getBytes(StandardCharsets.US_ASCII));
            document.save(out);
            source = out.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            Page page = document.getPages().get(1);
            TextFragmentAbsorber neighbor = new TextFragmentAbsorber("CC");
            page.accept(neighbor);
            double originalX = neighbor.getTextFragments().get(1).getPosition().getXIndent();
            TextFragmentAbsorber target = new TextFragmentAbsorber("BB");
            target.setTextReplaceOptions(new TextReplaceOptions(TextReplaceOptions.ReplaceAdjustment.AdjustSpaceWidth));
            page.accept(target);
            assertEquals(1, target.getTextFragments().size());
            target.getTextFragments().get(1).setText("XX");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            try (Document reopened = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                Page result = reopened.getPages().get(1);
                TextFragmentAbsorber check = new TextFragmentAbsorber("XX");
                result.accept(check);
                assertEquals(1, check.getTextFragments().size());
                assertEquals("TimesNewRoman", check.getTextFragments().get(1).getTextState().getFont().getName());
                neighbor = new TextFragmentAbsorber("CC");
                result.accept(neighbor);
                assertEquals(1, neighbor.getTextFragments().size());
                assertEquals(originalX, neighbor.getTextFragments().get(1).getPosition().getXIndent(), 0.02);
                TextFragmentAbsorber prefix = new TextFragmentAbsorber("AA");
                result.accept(prefix);
                assertEquals(1, prefix.getTextFragments().size());
            }
        }
    }

    /** Builds a one-page PDF whose page carries the given lines as TextFragments. */
    private static byte[] buildPdf(String... lines) throws IOException {
        Document doc = new Document();
        Page page = doc.getPages().add();
        TextBuilder builder = new TextBuilder(page);
        double y = 700;
        for (String line : lines) {
            TextFragment tf = new TextFragment(line);
            tf.getTextState().setFontName("Helvetica");
            tf.getTextState().setFontSize(12);
            tf.setPosition(new Position(72, y));
            builder.appendText(tf);
            y -= 20;
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        doc.save(baos);
        doc.close();
        return baos.toByteArray();
    }

    /** Builds a one-page PDF with two fragments on the SAME baseline (adjacent words). */
    private static byte[] buildSameLine(String left, String right, double leftX, double rightX) throws IOException {
        Document doc = new Document();
        Page page = doc.getPages().add();
        TextBuilder builder = new TextBuilder(page);
        TextFragment a = new TextFragment(left);
        a.getTextState().setFontName("Helvetica");
        a.getTextState().setFontSize(12);
        a.setPosition(new Position(leftX, 700));
        builder.appendText(a);
        TextFragment b = new TextFragment(right);
        b.getTextState().setFontName("Helvetica");
        b.getTextState().setFontSize(12);
        b.setPosition(new Position(rightX, 700));
        builder.appendText(b);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        doc.save(baos);
        doc.close();
        return baos.toByteArray();
    }

    private static int find(byte[] pdf, String phrase, TextSearchOptions opts) throws IOException {
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            TextFragmentAbsorber tfa = opts == null
                    ? new TextFragmentAbsorber(phrase)
                    : new TextFragmentAbsorber(phrase, opts);
            doc.getPages().get(1).accept(tfa);
            return tfa.getTextFragments().size();
        }
    }

    // ── Part A: search correctness ──

    @Test
    void exactMatch_singleFragment_findsOnce() throws Exception {
        assertEquals(1, find(buildPdf("Hello World"), "Hello", null));
    }

    @Test
    void exactTabSearchMatchesMixedSpacingAndPreservesNeighborWhenEdited() throws Exception {
        assertEquals(0, find(buildPdf("one two"), "one\ttwo", null));
        byte[] source = buildPdf("before one\t\r \u00a0two after");
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber search = new TextFragmentAbsorber("one\ttwo");
            doc.getPages().get(1).accept(search);
            assertEquals(1, search.getTextFragments().size());
            search.getTextFragments().get(1).setText("replacement");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            assertEquals(1, find(out.toByteArray(), "before", null));
            assertEquals(1, find(out.toByteArray(), "replacement", null));
            assertEquals(1, find(out.toByteArray(), "after", null));
            assertEquals(0, find(out.toByteArray(), "two", null));
        }
    }

    @Test
    void exactSpaceSearchMatchesExpandedUnicodeWithoutLosingSourceRange() throws Exception {
        byte[] source = buildPdf("one two; before one\t\r \u00a0two after");
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber search = new TextFragmentAbsorber("one two");
            doc.getPages().get(1).accept(search);
            assertEquals(2, search.getTextFragments().size());
            search.getTextFragments().get(2).setText("replacement");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            assertEquals(1, find(out.toByteArray(), "one two", null));
            assertEquals(1, find(out.toByteArray(), "replacement", null));
            assertEquals(1, find(out.toByteArray(), "before", null));
            assertEquals(1, find(out.toByteArray(), "after", null));
        }
    }

    @Test
    void exactSpaceSearch_keepsDocumentOrderWithMixedWhitespace() throws Exception {
        byte[] source = buildPdf("one\t\r \u00a0two then one two");
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber search = new TextFragmentAbsorber("one two");
            doc.getPages().get(1).accept(search);
            assertEquals(2, search.getTextFragments().size());
            assertTrue(search.getTextFragments().get(1).getText().contains("\t"));
            assertEquals("one two", search.getTextFragments().get(2).getText());
        }
    }

    @Test
    void exactSpaceSearch_replacesMultiUnicodeMappingWithoutDeletingNeighbors() throws Exception {
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            PdfDictionary font = new PdfDictionary();
            font.set("Type", PdfName.of("Font"));
            font.set("Subtype", PdfName.of("Type1"));
            font.set("BaseFont", PdfName.of("Helvetica"));
            String cmap = "/CIDInit /ProcSet findresource begin 12 dict begin begincmap "
                    + "1 begincodespacerange <00> <FF> endcodespacerange "
                    + "2 beginbfrange <20> <3F> <0020> <41> <7E> <0041> endbfrange "
                    + "1 beginbfchar <40> <0009000d002000a0> endbfchar endcmap end end";
            font.set("ToUnicode", new PdfStream(cmap.getBytes(StandardCharsets.US_ASCII)));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream("BT /F1 12 Tf 72 700 Td (before one@two after) Tj ET"
                    .getBytes(StandardCharsets.US_ASCII));
            TextAbsorber pure = new TextAbsorber(new TextExtractionOptions(
                    TextExtractionOptions.TextFormattingMode.Pure));
            page.accept(pure);
            assertTrue(pure.getText().contains("before one two after"));
            TextAbsorber raw = new TextAbsorber(new TextExtractionOptions(
                    TextExtractionOptions.TextFormattingMode.Raw));
            page.accept(raw);
            assertTrue(raw.getText().contains("one \r  two"));
            TextFragmentAbsorber search = new TextFragmentAbsorber("one two");
            page.accept(search);
            assertEquals(1, search.getTextFragments().size());
            search.getTextFragments().get(1).setText("replacement");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            assertEquals(1, find(out.toByteArray(), "before", null));
            assertEquals(1, find(out.toByteArray(), "replacement", null));
            assertEquals(1, find(out.toByteArray(), "after", null));
            assertEquals(0, find(out.toByteArray(), "one two", null));
        }
    }

    @Test
    void exactMatch_crlfAcrossLines_findsAndReplacesAllSourceLines() throws Exception {
        byte[] pdf = buildPdf("before first line", "second line after");
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            TextFragmentAbsorber search = new TextFragmentAbsorber("first line\r\nsecond line");
            search.setTextReplaceOptions(new TextReplaceOptions(
                    TextReplaceOptions.ReplaceAdjustment.WholeWordsHyphenation));
            doc.getPages().get(1).accept(search);
            assertEquals(1, search.getTextFragments().size());
            search.getTextFragments().get(1).setText("replacement");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            try (Document reopened = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                TextAbsorber text = new TextAbsorber();
                reopened.getPages().get(1).accept(text);
                assertTrue(text.getText().contains("replacement"));
                assertTrue(text.getText().contains("before"));
                assertTrue(text.getText().contains("after"));
                assertFalse(text.getText().contains("first line"));
                assertFalse(text.getText().contains("second line"));
            }
        }
    }

    @Test
    void wrappedReplacement_fontChangedAfterText_reflowsBeforeSaving() throws Exception {
        byte[] pdf = buildPdf("placeholder");
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            TextFragmentAbsorber search = new TextFragmentAbsorber("placeholder");
            search.setTextReplaceOptions(new TextReplaceOptions(
                    TextReplaceOptions.ReplaceAdjustment.WholeWordsHyphenation));
            doc.getPages().get(1).accept(search);
            TextFragment match = search.getTextFragments().get(1);
            match.setText("prefix ABCDEFGHIJKLMNOPQRSTUVWXYZ");
            match.getTextState().setFontSize(4);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            try (Document reopened = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                TextFragmentAbsorber check = new TextFragmentAbsorber("ABCDEFGHIJKLMNOPQRSTUVWXYZ");
                reopened.getPages().get(1).accept(check);
                assertEquals(1, check.getTextFragments().size());
            }
        }
    }

    @Test
    void exactMatch_multipleOccurrences_findsAll() throws Exception {
        assertEquals(3, find(buildPdf("foo bar foo baz foo"), "foo", null));
    }

    @Test
    void exactMatch_phraseNotPresent_findsNone() throws Exception {
        assertEquals(0, find(buildPdf("Hello World"), "Goodbye", null));
    }

    @Test
    void regexMatch_thisOrThat_findsBoth() throws Exception {
        assertEquals(4, find(buildPdf("this is that and this is that"), "this|that",
                new TextSearchOptions(true)));
    }

    @Test
    void caseInsensitive_findsBothCases() throws Exception {
        TextSearchOptions opts = new TextSearchOptions(false);
        opts.setCaseSensitive(false);
        assertEquals(4, find(buildPdf("Hello hello HELLO HeLLo"), "hello", opts));
    }

    @Test
    void emptySearchPhrase_returnsAllFragments() throws Exception {
        try (Document doc = new Document(new ByteArrayInputStream(buildPdf("Hello World")))) {
            TextFragmentAbsorber tfa = new TextFragmentAbsorber();
            doc.getPages().get(1).accept(tfa);
            assertTrue(tfa.getTextFragments().size() >= 1);
        }
    }

    @Test
    void exactMatch_spanningTwoFragmentsWithSpace_findsAcrossBoundary() throws Exception {
        // "Hello" and "World" as two separate Tj fragments with a visual gap;
        // the extractor should synthesise a space so "Hello World" matches.
        byte[] pdf = buildSameLine("Hello", "World", 72, 110);
        assertEquals(1, find(pdf, "Hello World", null));
    }

    @Test
    void exactMatch_spanningTwoAdjacentFragments_findsConcatenated() throws Exception {
        // Two abutting fragments with (almost) no gap → "HelloWorld".
        byte[] pdf = buildSameLine("Hello", "World", 72, 100);
        // Accept either concatenated or space-joined extraction.
        int joined = find(pdf, "HelloWorld", null);
        int spaced = find(pdf, "Hello World", null);
        assertEquals(1, joined + spaced, "phrase should match exactly once across the two fragments");
    }

    // ── Part B: replace persistence ──

    @Test
    void replace_singleFragment_persistsAfterSave() throws Exception {
        byte[] pdf = buildPdf("Hello World");
        byte[] replaced;
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            TextFragmentAbsorber tfa = new TextFragmentAbsorber("Hello");
            doc.getPages().get(1).accept(tfa);
            assertEquals(1, tfa.getTextFragments().size());
            tfa.getTextFragments().get(1).setText("Goodbye");
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            doc.save(baos);
            replaced = baos.toByteArray();
        }
        assertEquals(1, find(replaced, "Goodbye", null), "Replacement should persist after save");
        assertEquals(0, find(replaced, "Hello", null), "Old text should be gone");
    }

    @Test
    void replace_multipleOccurrences_replacesAll() throws Exception {
        byte[] pdf = buildPdf("foo bar foo baz foo");
        byte[] replaced;
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            TextFragmentAbsorber tfa = new TextFragmentAbsorber("foo");
            doc.getPages().get(1).accept(tfa);
            int n = tfa.getTextFragments().size();
            for (int i = 1; i <= n; i++) {
                tfa.getTextFragments().get(i).setText("FOO");
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            doc.save(baos);
            replaced = baos.toByteArray();
        }
        assertEquals(0, find(replaced, "foo", null), "all 'foo' should be replaced");
        assertEquals(3, find(replaced, "FOO", null), "three 'FOO' expected");
    }

    @Test
    void replaceSeveralMatchesInOneKerningArray_preservesOtherTextAfterReload() throws Exception {
        byte[] source = buildPdf("this alpha that beta this");
        byte[] withKerning;
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            OperatorCollection operators = doc.getPages().get(1).getContents();
            boolean replaced = false;
            for (int i = 0; i < operators.size(); i++) {
                if (operators.getAt(i) instanceof ShowText) {
                    PdfArray array = new PdfArray();
                    array.add(new PdfString("this alpha ".getBytes(StandardCharsets.ISO_8859_1)));
                    array.add(PdfInteger.valueOf(-20));
                    array.add(new PdfString("that beta ".getBytes(StandardCharsets.ISO_8859_1)));
                    array.add(PdfInteger.valueOf(10));
                    array.add(new PdfString("this".getBytes(StandardCharsets.ISO_8859_1)));
                    operators.set(i + 1, new SetGlyphsPositionShowText(
                            Collections.<PdfBase>singletonList(array)));
                    replaced = true;
                    break;
                }
            }
            assertTrue(replaced, "fixture should contain a text-show operator");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            withKerning = bytes.toByteArray();
        }

        byte[] result;
        try (Document doc = new Document(new ByteArrayInputStream(withKerning))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("this|that", new TextSearchOptions(true));
            doc.getPages().get(1).accept(absorber);
            assertEquals(3, absorber.getTextFragments().size());
            for (TextFragment match : absorber.getTextFragments()) {
                match.setText("REPLACED");
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            result = bytes.toByteArray();
        }
        assertEquals(0, find(result, "this|that", new TextSearchOptions(true)));
        assertEquals(3, find(result, "REPLACED", null));
        assertEquals(1, find(result, "alpha", null));
        assertEquals(1, find(result, "beta", null));
    }

    @Test
    void deletingTextWithNoAdjustmentPreservesPositionAfterKerningArray() throws Exception {
        byte[] source;
        try (Document doc = new Document(new ByteArrayInputStream(buildPdf("REMOVEKEEP")))) {
            OperatorCollection operators = doc.getPages().get(1).getContents();
            boolean changed = false;
            for (int i = 0; i < operators.size(); i++) {
                if (operators.getAt(i) instanceof ShowText) {
                    PdfArray array = new PdfArray();
                    array.add(new PdfString("REM".getBytes(StandardCharsets.ISO_8859_1)));
                    array.add(PdfInteger.valueOf(-70));
                    array.add(new PdfString("OVE".getBytes(StandardCharsets.ISO_8859_1)));
                    array.add(PdfInteger.valueOf(25));
                    operators.set(i + 1, new SetGlyphsPositionShowText(
                            Collections.<PdfBase>singletonList(array)));
                    operators.insert(i + 2, new ShowText("KEEP"));
                    changed = true;
                    break;
                }
            }
            assertTrue(changed);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            source = bytes.toByteArray();
        }
        double before;
        byte[] result;
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            Page page = doc.getPages().get(1);
            TextFragmentAbsorber kept = new TextFragmentAbsorber("KEEP");
            page.accept(kept);
            assertEquals(1, kept.getTextFragments().size());
            before = kept.getTextFragments().get(1).getRectangle().getLLX();
            TextFragmentAbsorber removed = new TextFragmentAbsorber("REMOVE");
            removed.setTextReplaceOptions(new TextReplaceOptions(TextReplaceOptions.ReplaceAdjustment.None));
            page.accept(removed);
            assertEquals(1, removed.getTextFragments().size());
            removed.getTextFragments().get(1).setText("");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            result = bytes.toByteArray();
        }
        try (Document doc = new Document(new ByteArrayInputStream(result))) {
            TextFragmentAbsorber kept = new TextFragmentAbsorber("KEEP");
            doc.getPages().get(1).accept(kept);
            assertEquals(1, kept.getTextFragments().size());
            assertEquals(before, kept.getTextFragments().get(1).getRectangle().getLLX(), 0.01);
            assertEquals(0, find(result, "REMOVE", null));
        }
    }

    @Test
    void deletingFragmentWithSyntheticTrailingSpacePreservesFollowingTjText() throws Exception {
        byte[] source;
        try (Document doc = new Document(new ByteArrayInputStream(buildPdf("REMOVEKEEP")))) {
            OperatorCollection operators = doc.getPages().get(1).getContents();
            for (int i = 0; i < operators.size(); i++) {
                if (operators.getAt(i) instanceof ShowText) {
                    PdfArray array = new PdfArray();
                    array.add(new PdfString("REMOVE".getBytes(StandardCharsets.ISO_8859_1)));
                    array.add(PdfInteger.valueOf(-1500));
                    array.add(new PdfString("KEEP".getBytes(StandardCharsets.ISO_8859_1)));
                    operators.set(i + 1, new SetGlyphsPositionShowText(
                            Collections.<PdfBase>singletonList(array)));
                    break;
                }
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            source = bytes.toByteArray();
        }
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            Page page = doc.getPages().get(1);
            TextFragmentAbsorber all = new TextFragmentAbsorber();
            all.setTextReplaceOptions(new TextReplaceOptions(TextReplaceOptions.ReplaceAdjustment.None));
            page.accept(all);
            TextFragment first = all.getTextFragments().get(1);
            assertEquals("REMOVE ", first.getText());
            first.setText("");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            assertEquals(0, find(bytes.toByteArray(), "REMOVE", null));
            assertEquals(1, find(bytes.toByteArray(), "KEEP", null));
        }
    }

    @Test
    void changingFontAfterCompositeReplacementUsesReplacementUnicode() throws Exception {
        byte[] source;
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            PdfDictionary cid = new PdfDictionary();
            cid.set("Subtype", PdfName.of("CIDFontType2"));
            cid.set("DW", PdfInteger.valueOf(1000));
            PdfArray descendants = new PdfArray();
            descendants.add(cid);
            PdfDictionary font = new PdfDictionary();
            font.set("Subtype", PdfName.of("Type0"));
            font.set("Encoding", PdfName.of("Identity-H"));
            font.set("DescendantFonts", descendants);
            // Code 0x0055 decodes as 'r', so blindly encoding a missing 'U'
            // with its Unicode value would lose the intended replacement.
            String cmap = "/CIDInit /ProcSet findresource begin 12 dict begin begincmap "
                    + "1 begincodespacerange <0000> <FFFF> endcodespacerange "
                    + "3 beginbfchar <0001> <0041> <0020> <0020> <0055> <0072> endbfchar "
                    + "endcmap end end";
            font.set("ToUnicode", new PdfStream(cmap.getBytes(StandardCharsets.US_ASCII)));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream("BT /F1 12 Tf 1 0 0 1 72 700 Tm <00010020> Tj ET"
                    .getBytes(StandardCharsets.US_ASCII));
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            source = bytes.toByteArray();
        }

        byte[] result;
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("A");
            doc.getPages().get(1).accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            TextFragment match = absorber.getTextFragments().get(1);
            match.setText("U");
            match.getTextState().setFont(new Font("Helvetica"));
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            result = bytes.toByteArray();
        }
        assertEquals(1, find(result, "U", null));
        assertEquals(0, find(result, "r", null));
        assertEquals(0, find(result, "A", null));
    }

    @Test
    void replaceMatchAcrossShowOperators_keepsUnmatchedNeighbour() throws Exception {
        byte[] source = buildSameLine("Hello", "World again", 72, 100);
        byte[] result;
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("Hello\\s*World",
                    new TextSearchOptions(true));
            doc.getPages().get(1).accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            absorber.getTextFragments().get(1).setText("Changed");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            result = bytes.toByteArray();
        }
        assertEquals(1, find(result, "Changed", null));
        assertEquals(0, find(result, "Hello", null));
        assertEquals(0, find(result, "World", null));
        assertEquals(1, find(result, "again", null));
    }

    @Test
    void removeCompositeMatchAcrossOperators_preservesFollowingGlyph() throws Exception {
        byte[] source;
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            PdfDictionary cid = new PdfDictionary();
            cid.set("Subtype", PdfName.of("CIDFontType2"));
            cid.set("DW", PdfInteger.valueOf(1000));
            PdfArray descendants = new PdfArray();
            descendants.add(cid);
            PdfDictionary font = new PdfDictionary();
            font.set("Subtype", PdfName.of("Type0"));
            font.set("Encoding", PdfName.of("Identity-H"));
            font.set("DescendantFonts", descendants);
            String cmap = "/CIDInit /ProcSet findresource begin 12 dict begin begincmap "
                    + "1 begincodespacerange <0000> <FFFF> endcodespacerange "
                    + "3 beginbfchar <0001> <0041> <0002> <0042> <0003> <0043> endbfchar "
                    + "endcmap end end";
            font.set("ToUnicode", new PdfStream(cmap.getBytes(StandardCharsets.US_ASCII)));
            PdfDictionary fonts = new PdfDictionary();
            fonts.set("F1", font);
            PdfDictionary resources = new PdfDictionary();
            resources.set("Font", fonts);
            page.getPdfDictionary().set("Resources", resources);
            page.appendToContentStream(("BT /F1 12 Tf 1 0 0 1 72 700 Tm "
                    + "<0001> Tj 12 0 Td <0002> Tj 12 0 Td <0003> Tj ET")
                    .getBytes(StandardCharsets.US_ASCII));
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            source = bytes.toByteArray();
        }
        byte[] result;
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("AB");
            doc.getPages().get(1).accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            absorber.getTextFragments().get(1).setText("");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            result = bytes.toByteArray();
        }
        assertEquals(0, find(result, "AB", null));
        assertEquals(0, find(result, "A", null));
        assertEquals(0, find(result, "B", null));
        assertEquals(1, find(result, "C", null));
    }

    @Test
    void regexWhitespace_distinguishesSourceGlyphsFromInferredGap() throws Exception {
        TextSearchOptions regex = new TextSearchOptions(true);
        assertEquals(1, find(buildPdf("   "), " +", regex),
                "spaces stored in a text operator should be searchable");
        assertEquals(0, find(buildSameLine("A", "B", 72, 250), " +", regex),
                "a layout separator must not be reported as a source glyph");
    }

    @Test
    void searchAcrossRealSpaceAndGeometricGap_doesNotDuplicateSpace() throws Exception {
        byte[] source = buildSameLine("the ", "nostrils", 72, 115);
        assertEquals(1, find(source, "the nostrils", null));
    }

    @Test
    void replacingFragmentWhoseOperatorWasRemoved_doesNotEditAnotherOperator() throws Exception {
        byte[] source = buildPdf("Hello", "Keep");
        byte[] result;
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            Page page = doc.getPages().get(1);
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("Hello");
            page.accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            TextFragment match = absorber.getTextFragments().get(1);
            page.getContents().delete(match.getSourceOperatorIndex() + 1);
            match.setText("Wrong");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            result = bytes.toByteArray();
        }
        assertEquals(1, find(result, "Keep", null));
        assertEquals(0, find(result, "Wrong", null));
    }

    @Test
    void wrappedReplacementPersistsAcrossRepeatedSaves() throws Exception {
        byte[] source = buildPdf("Hello", "Keep");
        byte[] first;
        byte[] second;
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("Hello");
            absorber.setTextReplaceOptions(new TextReplaceOptions(
                    TextReplaceOptions.ReplaceAdjustment.WholeWordsHyphenation));
            doc.getPages().get(1).accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            TextFragment replacement = absorber.getTextFragments().get(1);
            replacement.setText("New");
            replacement.getTextState().setFontSize(18);
            ByteArrayOutputStream one = new ByteArrayOutputStream();
            doc.save(one);
            first = one.toByteArray();
            ByteArrayOutputStream two = new ByteArrayOutputStream();
            doc.save(two);
            second = two.toByteArray();
        }
        for (byte[] pdf : new byte[][] {first, second}) {
            assertEquals(0, find(pdf, "Hello", null));
            assertEquals(1, find(pdf, "New", null));
            assertEquals(1, find(pdf, "Keep", null));
            try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
                TextFragmentAbsorber absorber = new TextFragmentAbsorber("New");
                doc.getPages().get(1).accept(absorber);
                assertEquals(18, absorber.getTextFragments().get(1).getTextState().getFontSize(), 0.01);
            }
        }
    }

    @Test
    void changingFontForOneShowOperatorKeepsFontAndTextOfNextOperator() throws Exception {
        byte[] source;
        try (Document doc = new Document(new ByteArrayInputStream(buildPdf("Hello ")))) {
            OperatorCollection operators = doc.getPages().get(1).getContents();
            boolean inserted = false;
            for (int i = 0; i < operators.size(); i++) {
                if (operators.getAt(i) instanceof ShowText) {
                    operators.insert(i + 2, new ShowText("Keep"));
                    inserted = true;
                    break;
                }
            }
            assertTrue(inserted);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            source = bytes.toByteArray();
        }
        byte[] result;
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            Page page = doc.getPages().get(1);
            TextFragmentAbsorber neighbour = new TextFragmentAbsorber("Keep");
            page.accept(neighbour);
            assertEquals(1, neighbour.getTextFragments().size());
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("Hello");
            page.accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            TextFragment match = absorber.getTextFragments().get(1);
            match.getTextState().setFont(new Font("Courier"));
            match.setText("New");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            result = bytes.toByteArray();
        }
        try (Document doc = new Document(new ByteArrayInputStream(result))) {
            Page page = doc.getPages().get(1);
            TextFragmentAbsorber neighbour = new TextFragmentAbsorber("Keep");
            page.accept(neighbour);
            assertEquals(1, neighbour.getTextFragments().size());
            assertEquals("Helvetica", neighbour.getTextFragments().get(1).getTextState().getFontName());
            assertEquals(1, find(result, "New", null));
            assertEquals(0, find(result, "Hello", null));
        }
    }

    @Test
    void changingFontRestoresTextStateAcrossTextObjectsAndSavedGraphicsScope() throws Exception {
        byte[] source;
        try (Document doc = new Document(new ByteArrayInputStream(buildPdf("seed")))) {
            Page page = doc.getPages().get(1);
            String originalFont = null;
            for (org.aspose.pdf.Operator op : page.getContents()) {
                if (op instanceof SelectFont) {
                    originalFont = ((SelectFont) op).getFontName();
                    break;
                }
            }
            assertNotNull(originalFont);
            PdfDictionary otherFont = new PdfDictionary();
            otherFont.set("Type", PdfName.of("Font"));
            otherFont.set("Subtype", PdfName.of("Type1"));
            otherFont.set("BaseFont", PdfName.of("Courier"));
            page.getResources().getFonts().set("Other", otherFont);
            String content = "BT /" + originalFont + " 12 Tf 1 0 0 1 72 740 Tm (Start) Tj ET "
                    + "q BT /Other 12 Tf 1 0 0 1 72 720 Tm (scope) Tj ET Q "
                    + "BT 1 0 0 1 72 700 Tm (Hello) Tj ET "
                    + "BT 1 0 0 1 72 680 Tm (Keep) Tj ET";
            page.getPdfDictionary().set("Contents", new PdfStream(content.getBytes(StandardCharsets.US_ASCII)));
            page.clearContentsCache();
            doc.requestFullRewrite();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            source = bytes.toByteArray();
        }
        byte[] result;
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            Page page = doc.getPages().get(1);
            TextFragmentAbsorber neighbour = new TextFragmentAbsorber("Keep");
            page.accept(neighbour);
            assertEquals(1, neighbour.getTextFragments().size());
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("Hello");
            page.accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
            TextFragment match = absorber.getTextFragments().get(1);
            match.getTextState().setFont(new Font("Courier"));
            match.setText("New");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            result = bytes.toByteArray();
        }
        try (Document doc = new Document(new ByteArrayInputStream(result))) {
            Page page = doc.getPages().get(1);
            TextFragmentAbsorber neighbour = new TextFragmentAbsorber("Keep");
            page.accept(neighbour);
            assertEquals(1, neighbour.getTextFragments().size());
            // The Q restores Helvetica even though the previous q-scope used Courier.
            assertEquals("Helvetica", neighbour.getTextFragments().get(1).getTextState().getFontName());
            assertEquals(1, find(result, "New", null));
        }
    }

    @Test
    void rawExtractionUsesPlatformLineSeparatorBetweenTextLines() throws Exception {
        byte[] source = buildPdf("First", "Second");
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            TextAbsorber absorber = new TextAbsorber(
                    new TextExtractionOptions(TextExtractionOptions.TextFormattingMode.Raw));
            doc.getPages().get(1).accept(absorber);
            assertTrue(absorber.getText().contains("First" + System.lineSeparator() + "Second"),
                    absorber.getText());
        }
    }
}
