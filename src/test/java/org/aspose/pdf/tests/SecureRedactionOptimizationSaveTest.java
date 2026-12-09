package org.aspose.pdf.tests;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.PdfSaveOptions;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.annotations.RedactionAnnotation;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfObjectKey;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.text.Position;
import org.aspose.pdf.text.TextBuilder;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Regression coverage for the interaction of secure redaction and save strategies. */
class SecureRedactionOptimizationSaveTest {
    private static final String SECRET = "UNIQUE_S12_SECRET_683741";
    private static final byte[] PIXELS = {(byte) 255, 0, 1, 0, (byte) 255, 2, 3, 4, 5, 6, 7, 8};
    @TempDir Path temp;

    @Test void redactThenOptimizePath() throws Exception { pathSave(false, false, false); }
    @Test void optimizeThenRedactPath() throws Exception { pathSave(true, false, false); }
    @Test void inPlaceSave() throws Exception { pathSave(false, true, false); }
    @Test void explicitCompressedOptions() throws Exception { pathSave(false, false, true); }

    private void pathSave(boolean reverse, boolean inPlace, boolean options) throws Exception {
        Path source = temp.resolve("source.pdf");
        Path target = inPlace ? source : temp.resolve("output.pdf");
        Files.write(source, fixture());
        try (Document doc = new Document(source.toString())) {
            if (reverse) doc.optimize();
            redact(doc);
            if (!reverse) doc.optimize();
            if (options) doc.save(target.toString(), compressed());
            else doc.save(target.toString());
            if (inPlace) {
                assertEquals(2, doc.getPages().size());
                ByteArrayOutputStream second = new ByteArrayOutputStream();
                doc.save(second);
                assertSecure(second.toByteArray());
            }
        }
        assertSecure(Files.readAllBytes(target));
    }

    @Test void streamSaves() throws Exception {
        byte[] source = fixture();
        for (boolean options : new boolean[]{false, true}) {
            try (Document doc = new Document(new ByteArrayInputStream(source))) {
                redact(doc);
                doc.optimize();
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                if (options) doc.save(output, compressed()); else doc.save(output);
                assertSecure(output.toByteArray());
                ByteArrayOutputStream repeated = new ByteArrayOutputStream();
                doc.save(repeated);
                assertSecure(repeated.toByteArray());
            }
        }
    }

    @Test void optimizationPreservesModifications() throws Exception {
        Path target = temp.resolve("optimized.pdf");
        try (Document doc = new Document(new ByteArrayInputStream(fixture()))) {
            doc.getInfo().setTitle("S12 modification");
            doc.optimize();
            doc.save(target.toString());
        }
        try (Document reopened = new Document(target.toString())) {
            assertEquals("S12 modification", reopened.getInfo().getTitle());
            assertEquals(2, reopened.getPages().size());
        }
    }

    @Test void redactionWithoutOptimization() throws Exception {
        try (Document doc = new Document(new ByteArrayInputStream(fixture()))) {
            redact(doc);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            doc.save(output);
            assertSecure(output.toByteArray());
        }
    }

    @Test void failedSaveRetainsSecureRewriteForRetry() throws Exception {
        try (Document doc = new Document(new ByteArrayInputStream(fixture()))) {
            redact(doc);
            doc.optimize();
            OutputStream failing = new OutputStream() {
                @Override public void write(int value) throws IOException {
                    throw new IOException("simulated write failure");
                }
            };
            assertThrows(IOException.class, () -> doc.save(failing));
            ByteArrayOutputStream retry = new ByteArrayOutputStream();
            doc.save(retry, compressed());
            assertSecure(retry.toByteArray());
        }
    }

    private static PdfSaveOptions compressed() {
        return new PdfSaveOptions().setUseObjectStreams(true).setUseXRefStream(true);
    }

    private static byte[] fixture() throws Exception {
        ByteArrayOutputStream initial = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            TextFragment secret = new TextFragment(SECRET);
            secret.getTextState().setFontName("Helvetica");
            secret.getTextState().setFontSize(12);
            secret.setPosition(new Position(100, 700));
            new TextBuilder(page).appendText(secret);
            TextFragmentAbsorber absorber = new TextFragmentAbsorber(SECRET);
            page.accept(absorber);
            assertEquals(1, absorber.getTextFragments().getCount());
            page.getAnnotations().add(new RedactionAnnotation(page,
                    absorber.getTextFragments().get(1).getRectangle()));
            page = doc.getPages().add();
            PdfStream image = new PdfStream(PIXELS);
            image.set(PdfName.TYPE, PdfName.of("XObject"));
            image.set(PdfName.SUBTYPE, PdfName.of("Image"));
            image.set(PdfName.of("Width"), PdfInteger.valueOf(2));
            image.set(PdfName.of("Height"), PdfInteger.valueOf(2));
            image.set(PdfName.of("BitsPerComponent"), PdfInteger.valueOf(8));
            image.set(PdfName.of("ColorSpace"), PdfName.of("DeviceRGB"));
            PdfDictionary xobjects = new PdfDictionary();
            xobjects.set(PdfName.of("Im1"), image);
            PdfDictionary resources = page.getResources().getPdfDictionary();
            resources.set(PdfName.of("XObject"), xobjects);
            page.appendToContentStream("q 100 0 0 100 0 0 cm /Im1 Do Q".getBytes(StandardCharsets.US_ASCII));
            page.getAnnotations().add(new RedactionAnnotation(page, new Rectangle(0, 0, 100, 100)));
            doc.save(initial);
        }
        try (Document doc = new Document(new ByteArrayInputStream(initial.toByteArray()))) {
            doc.getInfo().setTitle("second revision");
            ByteArrayOutputStream revised = new ByteArrayOutputStream();
            doc.save(revised);
            assertEquals(2, count(new String(revised.toByteArray(), StandardCharsets.ISO_8859_1), "startxref"));
            return revised.toByteArray();
        }
    }

    private static void redact(Document doc) throws Exception {
        Page page = doc.getPages().get(1);
        assertEquals(1, page.getAnnotations().getCount());
        ((RedactionAnnotation) page.getAnnotations().get(1)).redact();
        ((RedactionAnnotation) doc.getPages().get(2).getAnnotations().get(1)).redact();
    }

    private static void assertSecure(byte[] bytes) throws Exception {
        String raw = new String(bytes, StandardCharsets.ISO_8859_1);
        assertEquals(1, count(raw, "startxref"), "must contain a single revision");
        assertFalse(raw.contains(SECRET));
        assertFalse(contains(bytes, PIXELS));
        try (Document doc = new Document(new ByteArrayInputStream(bytes))) {
            assertEquals(2, doc.getPages().size());
            TextFragmentAbsorber absorber = new TextFragmentAbsorber(SECRET);
            doc.getPages().get(1).accept(absorber);
            assertEquals(0, absorber.getTextFragments().getCount());
            for (PdfObjectKey key : doc.getParser().getAllObjectKeys()) {
                PdfBase object = doc.getParser().getObject(key);
                if (object instanceof PdfStream) {
                    byte[] decoded = ((PdfStream) object).getDecodedData();
                    assertFalse(contains(decoded, SECRET.getBytes(StandardCharsets.ISO_8859_1)), "decoded stream " + key);
                    assertFalse(contains(decoded, PIXELS), "original pixels in stream " + key);
                }
            }
            assertFalse(contains(doc.getPages().get(2).getResources().getImages().get("Im1").getDecodedData(), PIXELS));
        }
    }

    private static boolean contains(byte[] data, byte[] needle) {
        outer: for (int i = 0; i <= data.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) if (data[i + j] != needle[j]) continue outer;
            return true;
        }
        return false;
    }
    private static int count(String value, String needle) {
        int count = 0;
        for (int i = 0; (i = value.indexOf(needle, i)) >= 0; i += needle.length()) count++;
        return count;
    }
}
