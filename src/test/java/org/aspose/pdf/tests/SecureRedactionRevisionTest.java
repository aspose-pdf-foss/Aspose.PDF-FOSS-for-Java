package org.aspose.pdf.tests;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.PdfSaveOptions;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.annotations.Annotation;
import org.aspose.pdf.annotations.RedactionAnnotation;
import org.aspose.pdf.text.Position;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.aspose.pdf.text.TextBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Security regression tests for redaction over documents with an existing
 * serialized /Redact annotation.
 */
class SecureRedactionRevisionTest {

    private static final String SECRET = "VERY_SECRET_ABC";

    @Test
    void redactSaveStreamMustRemoveSecretFromAllRevisions() throws Exception {
        byte[] source = createAnnotatedPdf(1);
        byte[] redacted = applyRedactionAndSaveStream(source, 1);

        assertFalse(raw(redacted).contains(SECRET),
                "The saved PDF must not retain the secret in any revision");
        assertEquals(1, count(raw(redacted), "startxref"),
                "Secure redaction must produce one self-contained revision");
        assertSecretNotExtractable(redacted);
    }

    @Test
    void redactSavePathMustRemoveSecretFromAllRevisions(@TempDir Path tempDir) throws Exception {
        Path sourcePath = tempDir.resolve("source.pdf");
        Path outputPath = tempDir.resolve("redacted.pdf");
        Files.write(sourcePath, createAnnotatedPdf(1));

        try (Document document = new Document(sourcePath.toString())) {
            redactExistingAnnotation(document, 1);
            document.save(outputPath.toString());
        }

        byte[] redacted = Files.readAllBytes(outputPath);
        assertFalse(raw(redacted).contains(SECRET));
        assertEquals(1, count(raw(redacted), "startxref"));
        assertSecretNotExtractable(redacted);
    }

    @Test
    void twoRedactionsMustRemoveBothSecretsWithoutLeavingHistory() throws Exception {
        byte[] source = createAnnotatedPdf(2);
        byte[] redacted = applyRedactionAndSaveStream(source, 2);

        assertFalse(raw(redacted).contains(SECRET));
        assertEquals(1, count(raw(redacted), "startxref"));
        assertSecretNotExtractable(redacted);
    }

    @Test
    void redactInPlaceMustReplaceTheOriginalWithoutHistory(@TempDir Path tempDir) throws Exception {
        Path sourcePath = tempDir.resolve("in-place.pdf");
        Files.write(sourcePath, createAnnotatedPdf(1));

        try (Document document = new Document(sourcePath.toString())) {
            redactExistingAnnotation(document, 1);
            document.save(sourcePath.toString());
        }

        byte[] redacted = Files.readAllBytes(sourcePath);
        assertFalse(raw(redacted).contains(SECRET));
        assertEquals(1, count(raw(redacted), "startxref"));
        assertSecretNotExtractable(redacted);
    }

    @Test
    void redactRevisionedSourceMustDiscardEarlierRevisions() throws Exception {
        byte[] source = createRevisionedAnnotatedPdf();
        assertEquals(2, count(raw(source), "startxref"),
                "Precondition: fixture must contain an earlier incremental revision");

        byte[] redacted = applyRedactionAndSaveStream(source, 1);
        assertFalse(raw(redacted).contains(SECRET));
        assertEquals(1, count(raw(redacted), "startxref"));
        assertSecretNotExtractable(redacted);
    }

    @Test
    void redactCompressedSourceMustDiscardObjectStreamHistory() throws Exception {
        byte[] source = createAnnotatedPdf(1, new PdfSaveOptions()
                .setUseXRefStream(true).setUseObjectStreams(true));
        byte[] redacted = applyRedactionAndSaveStream(source, 1);

        assertFalse(raw(redacted).contains(SECRET));
        assertEquals(1, count(raw(redacted), "startxref"));
        assertSecretNotExtractable(redacted);
    }

    @Test
    void secureRedactionMustOverrideCompressedSaveOptions() throws Exception {
        byte[] source = createAnnotatedPdf(1);
        PdfSaveOptions options = new PdfSaveOptions()
                .setUseXRefStream(true).setUseObjectStreams(true);
        byte[] redacted = applyRedactionAndSaveStream(source, 1, options);

        assertFalse(raw(redacted).contains(SECRET));
        assertEquals(1, count(raw(redacted), "startxref"));
        assertSecretNotExtractable(redacted);
    }

    @Test
    void partialRedactionMustRemoveCoveredCharactersWithoutHistory() throws Exception {
        byte[] source = createPartiallyAnnotatedPdf();
        byte[] redacted = applyRedactionAndSaveStream(source, 1);

        assertFalse(raw(redacted).contains(SECRET));
        assertEquals(1, count(raw(redacted), "startxref"));
        assertSecretNotExtractable(redacted);
    }

    private static byte[] createAnnotatedPdf(int annotationCount) throws IOException {
        return createAnnotatedPdf(annotationCount, null);
    }

    private static byte[] createAnnotatedPdf(int annotationCount, PdfSaveOptions options)
            throws IOException {
        Document document = new Document();
        for (int i = 0; i < annotationCount; i++) {
            Page page = document.getPages().add();
            TextBuilder builder = new TextBuilder(page);
            TextFragment secret = new TextFragment(SECRET);
            secret.getTextState().setFontName("Helvetica");
            secret.getTextState().setFontSize(12);
            secret.setPosition(new Position(100, 700));
            builder.appendText(secret);

            TextFragmentAbsorber absorber = new TextFragmentAbsorber(SECRET);
            page.accept(absorber);
            assertEquals(1, absorber.getTextFragments().getCount());
            Rectangle rect = absorber.getTextFragments().get(1).getRectangle();
            page.getAnnotations().add(new RedactionAnnotation(page, rect));
        }

        ByteArrayOutputStream initial = new ByteArrayOutputStream();
        document.save(initial);
        document.close();
        if (options == null) {
            return initial.toByteArray();
        }
        try (Document reopened = new Document(new ByteArrayInputStream(initial.toByteArray()))) {
            ByteArrayOutputStream compressed = new ByteArrayOutputStream();
            reopened.save(compressed, options);
            return compressed.toByteArray();
        }
    }

    private static byte[] createRevisionedAnnotatedPdf() throws Exception {
        byte[] firstRevision = createAnnotatedPdf(1);
        try (Document document = new Document(new ByteArrayInputStream(firstRevision))) {
            document.getInfo().setTitle("benign second revision");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            return output.toByteArray();
        }
    }

    private static byte[] createPartiallyAnnotatedPdf() throws IOException {
        Document document = new Document();
        Page page = document.getPages().add();
        TextBuilder builder = new TextBuilder(page);
        TextFragment secret = new TextFragment(SECRET);
        secret.getTextState().setFontName("Helvetica");
        secret.getTextState().setFontSize(12);
        secret.setPosition(new Position(100, 700));
        builder.appendText(secret);

        TextFragmentAbsorber absorber = new TextFragmentAbsorber(SECRET);
        page.accept(absorber);
        Rectangle full = absorber.getTextFragments().get(1).getRectangle();
        double midpoint = (full.getLLX() + full.getURX()) / 2.0;
        page.getAnnotations().add(new RedactionAnnotation(page,
                new Rectangle(full.getLLX(), full.getLLY(), midpoint, full.getURY())));

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        document.save(output);
        document.close();
        return output.toByteArray();
    }

    private static byte[] applyRedactionAndSaveStream(byte[] source, int annotationCount)
            throws Exception {
        return applyRedactionAndSaveStream(source, annotationCount, null);
    }

    private static byte[] applyRedactionAndSaveStream(byte[] source, int annotationCount,
                                                       PdfSaveOptions options) throws Exception {
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            redactExistingAnnotation(document, annotationCount);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (options == null) {
                document.save(output);
            } else {
                document.save(output, options);
            }
            return output.toByteArray();
        }
    }

    private static void redactExistingAnnotation(Document document, int annotationCount)
            throws IOException {
        assertEquals(annotationCount, document.getPages().size());
        for (int pageNumber = 1; pageNumber <= annotationCount; pageNumber++) {
            Page page = document.getPages().get(pageNumber);
            assertEquals(1, page.getAnnotations().getCount());
            Annotation annotation = page.getAnnotations().get(1);
            assertTrue(annotation instanceof RedactionAnnotation,
                    "Fixture must contain a serialized RedactionAnnotation");
            ((RedactionAnnotation) annotation).redact();
        }
    }

    private static void assertSecretNotExtractable(byte[] pdf) throws IOException {
        try (Document reopened = new Document(new ByteArrayInputStream(pdf))) {
            for (int pageNumber = 1; pageNumber <= reopened.getPages().size(); pageNumber++) {
                TextFragmentAbsorber absorber = new TextFragmentAbsorber(SECRET);
                reopened.getPages().get(pageNumber).accept(absorber);
                assertEquals(0, absorber.getTextFragments().getCount(),
                        "Redacted secret must not remain extractable");
            }
        }
    }

    private static String raw(byte[] bytes) {
        return new String(bytes, StandardCharsets.ISO_8859_1);
    }

    private static int count(String text, String needle) {
        int result = 0;
        for (int offset = 0; (offset = text.indexOf(needle, offset)) >= 0; offset += needle.length()) {
            result++;
        }
        return result;
    }
}
