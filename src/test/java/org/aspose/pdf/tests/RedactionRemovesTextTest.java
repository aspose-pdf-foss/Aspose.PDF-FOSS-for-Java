package org.aspose.pdf.tests;

import org.aspose.pdf.*;
import org.aspose.pdf.annotations.RedactionAnnotation;
import org.aspose.pdf.text.*;
import org.aspose.pdf.engine.pdfobjects.*;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Redaction must REMOVE the underlying text under the redacted region, not merely
 * paint a box over it (ISO 32000-1 §12.5.6.23) — otherwise the "redacted" text stays
 * extractable and searchable. Guards the G3 fix (PDFNET_40853).
 */
public class RedactionRemovesTextTest {

    private static Document docWithTwoLines() throws Exception {
        Document doc = new Document();
        Page page = doc.getPages().add();
        TextBuilder tb = new TextBuilder(page);

        TextFragment secret = new TextFragment("SECRET-2222");
        secret.getTextState().setFontName("Helvetica");
        secret.getTextState().setFontSize(12);
        secret.setPosition(new Position(100, 700));
        tb.appendText(secret);

        TextFragment keep = new TextFragment("PUBLIC-9999");
        keep.getTextState().setFontName("Helvetica");
        keep.getTextState().setFontSize(12);
        keep.setPosition(new Position(100, 600));
        tb.appendText(keep);
        return doc;
    }

    @Test
    public void redactRemovesUnderlyingText() throws Exception {
        Document doc = docWithTwoLines();

        // find the secret fragment's rectangle and redact it
        TextFragmentAbsorber find = new TextFragmentAbsorber("SECRET-2222");
        doc.getPages().get(1).accept(find);
        assertEquals(1, find.getTextFragments().getCount(), "precondition: secret text present");
        Rectangle secretRect = find.getTextFragments().get(1).getRectangle();

        Page page = doc.getPages().get(1);
        RedactionAnnotation ra = new RedactionAnnotation(page, secretRect);
        ra.setFillColor(Color.getBlack());
        page.getAnnotations().add(ra);
        ra.redact();

        // round-trip through save so we assert on persisted content, not in-memory state
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        doc.save(baos);
        doc.close();

        try (Document reopened = new Document(new ByteArrayInputStream(baos.toByteArray()))) {
            TextFragmentAbsorber gone = new TextFragmentAbsorber("2222");
            gone.setTextSearchOptions(new TextSearchOptions(true));
            reopened.getPages().get(1).accept(gone);
            assertEquals(0, gone.getTextFragments().getCount(),
                    "redacted text must not be extractable/searchable after redact()");

            // the non-redacted text is untouched
            TextFragmentAbsorber kept = new TextFragmentAbsorber("PUBLIC-9999");
            reopened.getPages().get(1).accept(kept);
            assertEquals(1, kept.getTextFragments().getCount(),
                    "text outside the redaction region must survive");
        }
    }

    @Test
    public void narrowVerticalOverlapRemovesIntersectingText() throws Exception {
        try (Document doc = docWithTwoLines()) {
            Page page = doc.getPages().get(1);
            TextFragmentAbsorber find = new TextFragmentAbsorber("SECRET-2222");
            page.accept(find);
            Rectangle r = find.getTextFragments().get(1).getRectangle();
            Rectangle strip = new Rectangle(r.getLLX(), r.getURY() - r.getHeight() * 0.1,
                    r.getURX(), r.getURY());
            RedactionAnnotation annotation = new RedactionAnnotation(page, strip);
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            try (Document saved = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                TextFragmentAbsorber secret = new TextFragmentAbsorber("SECRET-2222");
                saved.getPages().get(1).accept(secret);
                assertEquals(0, secret.getTextFragments().getCount(),
                        "even partial glyph coverage must remove the original text");
                TextAbsorber text = new TextAbsorber();
                text.visit(saved.getPages().get(1));
                assertFalse(text.getText().contains("SECRET"));
                assertTrue(text.getText().contains("PUBLIC-9999"));
            }
        }
    }

    @Test
    public void redactionRectangleKeepsDoublePrecisionBeforeApplying() throws Exception {
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            Rectangle rect = new Rectangle(320.43992, 12.34567, 323.39864, 20.12345);
            RedactionAnnotation annotation = new RedactionAnnotation(page, rect);
            assertEquals(rect.getLLX(), annotation.getRect().getLLX(), 1e-10);
            assertEquals(rect.getURY(), annotation.getRect().getURY(), 1e-10);
        }
    }

    @Test
    public void multipleQuadPointsRemoveBothEndsOfOneTextFragment() throws Exception {
        try (Document doc = docWithTwoLines()) {
            Page page = doc.getPages().get(1);
            TextFragmentAbsorber all = new TextFragmentAbsorber();
            page.accept(all);
            TextFragment secret = null;
            for (TextFragment f : all.getTextFragments()) {
                if ("SECRET-2222".equals(f.getText())) { secret = f; break; }
            }
            assertNotNull(secret);
            double[] x = secret.getCharXPositions();
            assertNotNull(x);
            Rectangle r = secret.getRectangle();
            RedactionAnnotation annotation = new RedactionAnnotation(page, r);
            annotation.setQuadPoint(new Point[]{
                    new Point(x[0], r.getURY()), new Point(x[1], r.getURY()),
                    new Point(x[0], r.getLLY()), new Point(x[1], r.getLLY()),
                    new Point(x[x.length - 2], r.getURY()), new Point(x[x.length - 1], r.getURY()),
                    new Point(x[x.length - 2], r.getLLY()), new Point(x[x.length - 1], r.getLLY())});
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            try (Document saved = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                TextAbsorber text = new TextAbsorber();
                text.visit(saved.getPages().get(1));
                assertTrue(text.getText().contains("ECRET-222"));
                assertFalse(text.getText().contains("SECRET-2222"));
                assertTrue(text.getText().contains("PUBLIC-9999"));
            }
        }
    }

    @Test
    public void compositeLigatureRedactionPreservesFollowingGlyphAndPosition() throws Exception {
        for (boolean adjusted : new boolean[]{false, true}) {
            try (Document document = documentWithCompositeLigatures(adjusted)) {
                Page page = document.getPages().get(1);
                TextFragmentAbsorber before = new TextFragmentAbsorber();
                before.visit(page);
                TextFragment source = before.getTextFragments().get(1);
                assertEquals("ffff", source.getText());
                double[][] ink = source.getCharacterInkXBounds();
                assertNotNull(ink);
                assertArrayEquals(ink[0], ink[1]);
                double keptX = ink[2][0];
                RedactionAnnotation annotation = new RedactionAnnotation(page,
                        new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                                (ink[0][0] + ink[2][0]) / 2, ink[0][3] + 0.01));
                page.getAnnotations().add(annotation);
                annotation.redact();
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                document.save(output);
                try (Document reopened = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                    TextFragmentAbsorber after = new TextFragmentAbsorber();
                    after.visit(reopened.getPages().get(1));
                    assertEquals(1, after.getTextFragments().getCount());
                    TextFragment surviving = after.getTextFragments().get(1);
                    assertEquals("ff", surviving.getText());
                    assertEquals(keptX, surviving.getCharacterInkXBounds()[0][0], 0.001);
                }
            }
        }
    }

    @Test
    public void compositeGlyphEditRollsBackWhenAnotherContentCannotBeRedacted() throws Exception {
        try (Document document = documentWithCompositeLigatures(true)) {
            Page page = document.getPages().get(1);
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(page);
            double[][] ink = before.getTextFragments().get(1).getCharacterInkXBounds();
            PdfStream unsupported = new PdfStream("q Q".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            unsupported.set("Subtype", PdfName.of("Form"));
            unsupported.set("BBox", new Rectangle(0, 0, 100, 100).toPdfArray());
            PdfDictionary objects = new PdfDictionary();
            objects.set("Fm1", unsupported);
            page.getResources().getPdfDictionary().set("XObject", objects);
            page.appendToContentStream("/Fm1 Do".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            RedactionAnnotation annotation = new RedactionAnnotation(page,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            (ink[0][0] + ink[2][0]) / 2, ink[0][3] + 0.01));
            page.getAnnotations().add(annotation);
            assertThrows(IllegalStateException.class, () -> annotation.redact());
            TextFragmentAbsorber after = new TextFragmentAbsorber();
            after.visit(page);
            assertEquals("ffff", after.getTextFragments().get(1).getText());
        }
    }

    @Test
    public void emptyNonbreakingSpaceGlyphDoesNotForceWholeFragmentRemoval() throws Exception {
        try (Document document = documentWithCompositeLigatures(false, true)) {
            Page page = document.getPages().get(1);
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(page);
            TextFragment text = before.getTextFragments().get(1);
            assertEquals("ff\u00A0ff", text.getText());
            double[][] ink = text.getCharacterInkXBounds();
            assertNotNull(ink);
            assertTrue(Double.isNaN(ink[2][0]));
            double keepX = ink[3][0];
            RedactionAnnotation annotation = new RedactionAnnotation(page,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            (ink[0][0] + ink[3][0]) / 2, ink[0][3] + 0.01));
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            document.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                TextFragmentAbsorber after = new TextFragmentAbsorber();
                after.visit(reopened.getPages().get(1));
                TextFragment surviving = after.getTextFragments().get(1);
                assertEquals("\u00A0ff", surviving.getText());
                assertEquals(keepX, surviving.getCharacterInkXBounds()[1][0], 0.001);
            }
        }
    }

    @Test
    public void compositeTextInsideSingleUseFormPreservesOtherGlyphs() throws Exception {
        try (Document document = documentWithCompositeLigatures(true, true, true)) {
            Page page = document.getPages().get(1);
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(page);
            TextFragment source = before.getTextFragments().get(1);
            assertNotNull(source.getSourceContentStream());
            double[][] ink = source.getCharacterInkXBounds();
            assertNotNull(ink);
            double retainedX = ink[3][0];
            RedactionAnnotation annotation = new RedactionAnnotation(page,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            (ink[0][0] + ink[3][0]) / 2, ink[0][3] + 0.01));
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document reopened = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                TextFragmentAbsorber after = new TextFragmentAbsorber();
                after.visit(reopened.getPages().get(1));
                TextFragment retained = after.getTextFragments().get(1);
                assertEquals("\u00A0ff", retained.getText());
                assertEquals(retainedX, retained.getCharacterInkXBounds()[1][0], 0.001);
            }
        }
    }

    @Test
    public void uniGbFormUsesCidMappingToRedactEmbeddedGlyph() throws Exception {
        try (Document document = documentWithCompositeLigatures(false, false, true)) {
            Page page = document.getPages().get(1);
            PdfStream form = (PdfStream) page.getResources().getXObjects().get("Fm1");
            PdfDictionary font = form.getDictionary("Resources").getDictionary("Font").getDictionary("F1");
            PdfDictionary cid = font.getArray("DescendantFonts").getDictionary(0);
            PdfStream fontFile = (PdfStream) cid.getDictionary("FontDescriptor").get("FontFile2");
            int gid = new org.aspose.pdf.engine.font.ttf.TrueTypeReader(fontFile.getDecodedData()).getGlyphId('A');
            assertTrue(gid > 0);
            // UniGB-UCS2-H maps character code U+0041 to Adobe-GB1 CID 34.
            byte[] cidToGid = new byte[70];
            cidToGid[68] = (byte) (gid >>> 8);
            cidToGid[69] = (byte) gid;
            cid.set("CIDToGIDMap", new PdfStream(cidToGid));
            font.set("Encoding", PdfName.of("UniGB-UCS2-H"));
            font.remove(PdfName.of("ToUnicode"));
            form.setDecodedData("BT /F1 12 Tf 2 Tc 1 0 0 1 10 20 Tm <00410041> Tj ET"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(page);
            TextFragment source = before.getTextFragments().get(1);
            assertEquals("AA", source.getText());
            double[][] ink = source.getCharacterInkXBounds();
            assertNotNull(ink);
            double retainedX = ink[1][0];
            assertTrue(ink[0][0] + 0.1 < ink[1][0]);
            RedactionAnnotation annotation = new RedactionAnnotation(page,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            ink[0][0] + 0.1, ink[0][3] + 0.01));
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                TextFragmentAbsorber after = new TextFragmentAbsorber();
                after.visit(saved.getPages().get(1));
                assertEquals("A", after.getTextFragments().get(1).getText());
                assertEquals(retainedX, after.getTextFragments().get(1).getCharacterInkXBounds()[0][0], 0.001);
            }
        }
    }

    @Test
    public void sharedCompositeTextFormFailsBeforeItsGlyphsAreChanged() throws Exception {
        try (Document document = documentWithCompositeLigatures(false, true, true)) {
            Page page = document.getPages().get(1);
            page.appendToContentStream("q 1 0 0 1 200 0 cm /Fm1 Do Q"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(page);
            double[][] ink = before.getTextFragments().get(1).getCharacterInkXBounds();
            RedactionAnnotation annotation = new RedactionAnnotation(page,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            (ink[0][0] + ink[3][0]) / 2, ink[0][3] + 0.01));
            page.getAnnotations().add(annotation);
            assertThrows(IllegalStateException.class, () -> annotation.redact());
            TextFragmentAbsorber after = new TextFragmentAbsorber();
            after.visit(page);
            assertEquals("ff\u00A0ff", after.getTextFragments().get(1).getText());
            assertEquals("ff\u00A0ff", after.getTextFragments().get(2).getText());
        }
    }

    @Test
    public void sharedCompositeTextFormCopiesOnlySelectedPage() throws Exception {
        try (Document document = documentWithCompositeLigatures(false, true, true)) {
            Page first = document.getPages().get(1);
            Page second = document.getPages().add();
            second.getPdfDictionary().set("Resources", first.getResources().getPdfDictionary());
            second.appendToContentStream("/Fm1 Do".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(first);
            double[][] ink = before.getTextFragments().get(1).getCharacterInkXBounds();
            RedactionAnnotation annotation = new RedactionAnnotation(first,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            (ink[0][0] + ink[3][0]) / 2, ink[0][3] + 0.01));
            first.getAnnotations().add(annotation);
            org.aspose.pdf.annotations.RedactionResult result = annotation.redact(
                    new org.aspose.pdf.annotations.RedactionOptions());
            assertTrue(result.isSharedFormRetained());
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                TextFragmentAbsorber changed = new TextFragmentAbsorber();
                changed.visit(saved.getPages().get(1));
                assertEquals("\u00A0ff", changed.getTextFragments().get(1).getText());
                TextFragmentAbsorber untouched = new TextFragmentAbsorber();
                untouched.visit(saved.getPages().get(2));
                assertEquals("ff\u00A0ff", untouched.getTextFragments().get(1).getText());
            }
        }
    }

    @Test
    public void compositeTextFormAcceptsNeutralExtendedGraphicsState() throws Exception {
        try (Document document = documentWithCompositeLigatures(false, true, true)) {
            Page page = document.getPages().get(1);
            PdfStream form = (PdfStream) page.getResources().getXObjects().get("Fm1");
            PdfDictionary state = new PdfDictionary();
            state.set("TR2", PdfName.of("Default"));
            state.set("AIS", PdfBoolean.FALSE);
            state.set("BM", PdfName.of("Normal"));
            state.set("ca", PdfInteger.ONE);
            state.set("CA", PdfInteger.ONE);
            state.set("SMask", PdfName.of("None"));
            PdfDictionary states = new PdfDictionary();
            states.set("GS1", state);
            form.getDictionary("Resources").set("ExtGState", states);
            String original = new String(form.getDecodedData(), java.nio.charset.StandardCharsets.US_ASCII);
            form.setDecodedData(("q 1 0 0 1 0 0 cm 0 J [] 0 d 0 j 1 w 10 M /GS1 gs "
                    + original + " Q").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(page);
            double[][] ink = before.getTextFragments().get(1).getCharacterInkXBounds();
            RedactionAnnotation annotation = new RedactionAnnotation(page,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            (ink[0][0] + ink[3][0]) / 2, ink[0][3] + 0.01));
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                TextFragmentAbsorber after = new TextFragmentAbsorber();
                after.visit(saved.getPages().get(1));
                assertEquals("\u00A0ff", after.getTextFragments().get(1).getText());
            }
        }
    }

    @Test
    public void compositeTextFormRejectsUnverifiedSoftMask() throws Exception {
        try (Document document = documentWithCompositeLigatures(false, true, true)) {
            Page page = document.getPages().get(1);
            PdfStream form = (PdfStream) page.getResources().getXObjects().get("Fm1");
            PdfDictionary state = new PdfDictionary();
            state.set("SMask", new PdfDictionary());
            PdfDictionary states = new PdfDictionary();
            states.set("GS1", state);
            form.getDictionary("Resources").set("ExtGState", states);
            byte[] content = ("q /GS1 gs " + new String(form.getDecodedData(), java.nio.charset.StandardCharsets.US_ASCII)
                    + " Q").getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            form.setDecodedData(content);
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(page);
            double[][] ink = before.getTextFragments().get(1).getCharacterInkXBounds();
            RedactionAnnotation annotation = new RedactionAnnotation(page,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            (ink[0][0] + ink[3][0]) / 2, ink[0][3] + 0.01));
            page.getAnnotations().add(annotation);
            assertThrows(IllegalStateException.class, () -> annotation.redact());
            assertArrayEquals(content, form.getDecodedData());
        }
    }

    @Test
    public void compositeFormReferencedElsewhereInCatalogIsCopiedAndReported() throws Exception {
        try (Document document = documentWithCompositeLigatures(false, true, true)) {
            Page page = document.getPages().get(1);
            PdfStream form = (PdfStream) page.getResources().getXObjects().get("Fm1");
            document.getCatalog().set("ExtraFormReference", form);
            byte[] original = form.getDecodedData().clone();
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(page);
            double[][] ink = before.getTextFragments().get(1).getCharacterInkXBounds();
            RedactionAnnotation annotation = new RedactionAnnotation(page,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            (ink[0][0] + ink[3][0]) / 2, ink[0][3] + 0.01));
            page.getAnnotations().add(annotation);
            org.aspose.pdf.annotations.RedactionResult result = annotation.redact(
                    new org.aspose.pdf.annotations.RedactionOptions());
            assertTrue(result.isSharedFormRetained());
            assertArrayEquals(original, form.getDecodedData());
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                PdfBase referenced = saved.getCatalog().get("ExtraFormReference");
                if (referenced instanceof PdfObjectReference) referenced = ((PdfObjectReference) referenced).dereference();
                assertArrayEquals(original, ((PdfStream) referenced).getDecodedData());
                TextFragmentAbsorber after = new TextFragmentAbsorber();
                after.visit(saved.getPages().get(1));
                assertEquals("\u00A0ff", after.getTextFragments().get(1).getText());
            }
        }
    }

    @Test
    public void compositeFormWithDistantVectorContentCanBeRedacted() throws Exception {
        try (Document document = documentWithCompositeLigatures(false, true, true)) {
            Page page = document.getPages().get(1);
            PdfStream form = (PdfStream) page.getResources().getXObjects().get("Fm1");
            byte[] original = form.getDecodedData();
            form.setDecodedData((new String(original, java.nio.charset.StandardCharsets.US_ASCII)
                    + " q 0 0 1 rg 80 80 10 10 re f Q").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(page);
            double[][] ink = before.getTextFragments().get(1).getCharacterInkXBounds();
            RedactionAnnotation annotation = new RedactionAnnotation(page,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            (ink[0][0] + ink[3][0]) / 2, ink[0][3] + 0.01));
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                TextFragmentAbsorber after = new TextFragmentAbsorber();
                after.visit(saved.getPages().get(1));
                assertEquals("\u00A0ff", after.getTextFragments().get(1).getText());
                PdfBase object = saved.getPages().get(1).getResources().getXObjects().get("Fm1");
                if (object instanceof PdfObjectReference) object = ((PdfObjectReference) object).dereference();
                assertTrue(new String(((PdfStream) object).getDecodedData(), java.nio.charset.StandardCharsets.US_ASCII)
                        .contains("80 80 10 10 re"));
            }
        }
    }

    @Test
    public void compositeFormWithIntersectingVectorFailsWithoutChangingStream() throws Exception {
        try (Document document = documentWithCompositeLigatures(false, true, true)) {
            Page page = document.getPages().get(1);
            PdfStream form = (PdfStream) page.getResources().getXObjects().get("Fm1");
            byte[] original = form.getDecodedData();
            form.setDecodedData((new String(original, java.nio.charset.StandardCharsets.US_ASCII)
                    + " q 0 0 1 rg 10 15 10 10 re f Q").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            byte[] expected = form.getDecodedData().clone();
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(page);
            double[][] ink = before.getTextFragments().get(1).getCharacterInkXBounds();
            RedactionAnnotation annotation = new RedactionAnnotation(page,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            (ink[0][0] + ink[3][0]) / 2, ink[0][3] + 0.01));
            page.getAnnotations().add(annotation);
            assertThrows(IllegalStateException.class, () -> annotation.redact());
            assertArrayEquals(expected, form.getDecodedData());
        }
    }

    @Test
    public void compositeFormCanKeepADistantImage() throws Exception {
        try (Document document = compositeFormWithImage(80, 80)) {
            Page page = document.getPages().get(1);
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(page);
            double[][] ink = before.getTextFragments().get(1).getCharacterInkXBounds();
            RedactionAnnotation annotation = new RedactionAnnotation(page,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            (ink[0][0] + ink[3][0]) / 2, ink[0][3] + 0.01));
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                TextFragmentAbsorber after = new TextFragmentAbsorber();
                after.visit(saved.getPages().get(1));
                assertEquals("\u00A0ff", after.getTextFragments().get(1).getText());
                PdfBase value = saved.getPages().get(1).getResources().getXObjects().get("Fm1");
                if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
                PdfDictionary images = ((PdfStream) value).getDictionary("Resources").getDictionary("XObject");
                value = images.get("Im1");
                if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
                assertArrayEquals(new byte[]{1, 2, 3}, ((PdfStream) value).getDecodedData());
            }
        }
    }

    @Test
    public void compositeFormWithOverlappingImageFailsWithoutChangingStream() throws Exception {
        try (Document document = compositeFormWithImage(10, 15)) {
            Page page = document.getPages().get(1);
            PdfStream form = (PdfStream) page.getResources().getXObjects().get("Fm1");
            byte[] original = form.getDecodedData().clone();
            TextFragmentAbsorber before = new TextFragmentAbsorber();
            before.visit(page);
            double[][] ink = before.getTextFragments().get(1).getCharacterInkXBounds();
            RedactionAnnotation annotation = new RedactionAnnotation(page,
                    new Rectangle(ink[0][0] - 0.01, ink[0][2] - 0.01,
                            (ink[0][0] + ink[3][0]) / 2, ink[0][3] + 0.01));
            page.getAnnotations().add(annotation);
            assertThrows(IllegalStateException.class, () -> annotation.redact());
            assertArrayEquals(original, form.getDecodedData());
        }
    }

    private static Document compositeFormWithImage(int x, int y) throws Exception {
        Document document = documentWithCompositeLigatures(false, true, true);
        PdfStream form = (PdfStream) document.getPages().get(1).getResources().getXObjects().get("Fm1");
        PdfStream image = new PdfStream(new byte[]{1, 2, 3});
        image.set("Subtype", PdfName.of("Image"));
        image.set("Width", PdfInteger.valueOf(1));
        image.set("Height", PdfInteger.valueOf(1));
        image.set("ColorSpace", PdfName.of("DeviceRGB"));
        image.set("BitsPerComponent", PdfInteger.valueOf(8));
        PdfDictionary images = new PdfDictionary();
        images.set("Im1", image);
        form.getDictionary("Resources").set("XObject", images);
        String old = new String(form.getDecodedData(), java.nio.charset.StandardCharsets.US_ASCII);
        String imageOp = String.format(java.util.Locale.ROOT, " q 10 0 0 10 %d %d cm /Im1 Do Q", x, y);
        form.setDecodedData((old + imageOp).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        return document;
    }

    private static Document documentWithCompositeLigatures(boolean adjusted) throws Exception {
        return documentWithCompositeLigatures(adjusted, false);
    }

    private static Document documentWithCompositeLigatures(boolean adjusted, boolean replacementSpace) throws Exception {
        return documentWithCompositeLigatures(adjusted, replacementSpace, false);
    }

    private static Document documentWithCompositeLigatures(boolean adjusted, boolean replacementSpace,
                                                             boolean formContent) throws Exception {
        byte[] bytes;
        try (java.io.InputStream input = RedactionRemovesTextTest.class.getResourceAsStream(
                "/wpt-css/css/css-fonts/resources/markA.ttf")) {
            assertNotNull(input);
            bytes = input.readAllBytes();
        }
        org.aspose.pdf.engine.font.ttf.TrueTypeReader reader =
                new org.aspose.pdf.engine.font.ttf.TrueTypeReader(bytes);
        int gid = reader.getGlyphId('A');
        assertTrue(gid > 0);
        PdfDictionary descriptor = new PdfDictionary();
        descriptor.set("FontFile2", new PdfStream(bytes));
        PdfDictionary cid = new PdfDictionary();
        cid.set("Subtype", PdfName.of("CIDFontType2"));
        cid.set("FontDescriptor", descriptor);
        cid.set("DW", PdfInteger.valueOf(1000));
        PdfArray descendants = new PdfArray();
        descendants.add(cid);
        PdfDictionary font = new PdfDictionary();
        font.set("Subtype", PdfName.of("Type0"));
        font.set("Encoding", PdfName.of("Identity-H"));
        font.set("DescendantFonts", descendants);
        int emptyGid = reader.getGlyphId(' ');
        assertTrue(emptyGid > 0);
        String mappings = replacementSpace ? String.format(java.util.Locale.ROOT,
                "2 beginbfchar <%04X> <00660066> <%04X> <00A0> endbfchar", gid, emptyGid)
                : String.format(java.util.Locale.ROOT, "1 beginbfchar <%04X> <00660066> endbfchar", gid);
        String cmap = String.format(java.util.Locale.ROOT,
                "/CIDInit /ProcSet findresource begin 12 dict begin begincmap "
                + "1 begincodespacerange <0000> <FFFF> endcodespacerange "
                + "%s endcmap end end", mappings);
        font.set("ToUnicode", new PdfStream(cmap.getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
        PdfDictionary fonts = new PdfDictionary();
        fonts.set("F1", font);
        PdfDictionary resources = new PdfDictionary();
        resources.set("Font", fonts);
        Document document = new Document();
        Page page = document.getPages().add();
        String showing = replacementSpace ? String.format(java.util.Locale.ROOT, "<%04X%04X%04X> Tj", gid, emptyGid, gid)
                : adjusted ? String.format(java.util.Locale.ROOT, "[<%04X> 40 <%04X>] TJ", gid, gid)
                : String.format(java.util.Locale.ROOT, "<%04X%04X> Tj", gid, gid);
        byte[] content = ("BT /F1 12 Tf 2 Tc 1 0 0 1 10 20 Tm " + showing + " ET")
                .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        if (formContent) {
            PdfStream form = new PdfStream(content);
            form.set("Subtype", PdfName.of("Form"));
            form.set("BBox", new Rectangle(0, 0, 100, 100).toPdfArray());
            form.set("Resources", resources);
            PdfDictionary objects = new PdfDictionary();
            objects.set("Fm1", form);
            PdfDictionary pageResources = new PdfDictionary();
            pageResources.set("XObject", objects);
            page.getPdfDictionary().set("Resources", pageResources);
            content = "/Fm1 Do".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        } else page.getPdfDictionary().set("Resources", resources);
        page.appendToContentStream(content);
        return document;
    }
}
