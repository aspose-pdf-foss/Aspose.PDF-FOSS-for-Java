package org.aspose.pdf.tests;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.engine.pdfobjects.PdfString;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Regression tests for path optimization preserving low-level COS mutations. */
class OptimizationPreservesCosMutationsTest {

    private static final String MARKER = "ConfidentialReviewMarker_" + "X".repeat(1200);

    @Test
    void optimizePathSaveMustPreserveEditedCatalogValue(@TempDir Path tempDir) throws Exception {
        Path source = tempDir.resolve("tiny.pdf");
        Path output = tempDir.resolve("optimized.pdf");
        Files.write(source, tinyPdf());
        long sourceSize = Files.size(source);

        try (Document document = new Document(source.toString())) {
            document.getCatalog().set(PdfName.of("ConfidentialReviewMarker"),
                    new PdfString(MARKER));
            document.optimizeResources();
            document.save(output.toString());
        }

        assertTrue(Files.size(output) > sourceSize,
                "a larger output is acceptable when it is the only way to preserve a mutation");
        try (Document reopened = new Document(output.toString())) {
            assertEquals(MARKER, ((PdfString) reopened.getCatalog()
                    .get(PdfName.of("ConfidentialReviewMarker"))).getString());
        }
    }

    @Test
    void optimizePathSaveMustPreserveNestedArrayDictionaryAndStream(@TempDir Path tempDir)
            throws Exception {
        Path source = tempDir.resolve("tiny.pdf");
        Path output = tempDir.resolve("nested.pdf");
        Files.write(source, tinyPdf());

        byte[] streamBytes = "nested-secret-stream-payload".getBytes(StandardCharsets.US_ASCII);
        try (Document document = new Document(source.toString())) {
            PdfDictionary nested = new PdfDictionary();
            nested.set(PdfName.of("Marker"), new PdfString("nested-marker"));
            PdfArray array = new PdfArray();
            array.add(nested);
            document.getCatalog().set(PdfName.of("NestedValues"), array);

            PdfStream stream = new PdfStream(streamBytes);
            stream.set(PdfName.of("Marker"), new PdfString("stream-marker"));
            document.getCatalog().set(PdfName.of("ReviewStream"), stream);
            document.optimizeResources();
            document.save(output.toString());
        }

        try (Document reopened = new Document(output.toString())) {
            PdfArray array = (PdfArray) reopened.getCatalog().get(PdfName.of("NestedValues"));
            PdfDictionary nested = (PdfDictionary) array.get(0);
            assertEquals("nested-marker", ((PdfString) nested.get(PdfName.of("Marker"))).getString());
            PdfStream stream = resolveStream(reopened.getCatalog().get(PdfName.of("ReviewStream")));
            assertArrayEquals(streamBytes, stream.getDecodedData());
            assertEquals("stream-marker", ((PdfString) stream.get(PdfName.of("Marker"))).getString());
        }
    }

    @Test
    void optimizePathSaveMustPreservePageKeyMutationAndDeletion(@TempDir Path tempDir)
            throws Exception {
        Path source = tempDir.resolve("page-source.pdf");
        Path output = tempDir.resolve("page-output.pdf");
        Files.write(source, tinyPdfWithPageKey());

        try (Document document = new Document(source.toString())) {
            Page page = document.getPages().get(1);
            page.getPdfDictionary().set(PdfName.of("LowLevelPageMarker"),
                    new PdfString("page-marker-updated"));
            page.getPdfDictionary().remove(PdfName.of("RemoveMe"));
            document.optimizeResources();
            document.save(output.toString());
        }

        try (Document reopened = new Document(output.toString())) {
            PdfDictionary page = reopened.getPages().get(1).getPdfDictionary();
            assertEquals("page-marker-updated",
                    ((PdfString) page.get(PdfName.of("LowLevelPageMarker"))).getString());
            assertNull(page.get(PdfName.of("RemoveMe")));
        }
    }

    @Test
    void optimizeStreamSaveAlsoPreservesCatalogMutation() throws Exception {
        byte[] source = tinyPdf();
        byte[] output;
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            document.getCatalog().set(PdfName.of("StreamMarker"), new PdfString(MARKER));
            document.optimizeResources();
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            document.save(buffer);
            output = buffer.toByteArray();
        }
        try (Document reopened = new Document(new ByteArrayInputStream(output))) {
            assertEquals(MARKER, ((PdfString) reopened.getCatalog()
                    .get(PdfName.of("StreamMarker"))).getString());
        }
    }

    @Test
    void optimizeInPlaceSaveMustPreserveCatalogMutation(@TempDir Path tempDir) throws Exception {
        Path source = tempDir.resolve("in-place.pdf");
        Files.write(source, tinyPdf());
        try (Document document = new Document(source.toString())) {
            document.getCatalog().set(PdfName.of("InPlaceMarker"), new PdfString(MARKER));
            document.optimizeResources();
            document.save(source.toString());
        }
        try (Document reopened = new Document(source.toString())) {
            assertEquals(MARKER, ((PdfString) reopened.getCatalog()
                    .get(PdfName.of("InPlaceMarker"))).getString());
        }
    }

    private static byte[] tinyPdf() throws Exception {
        try (Document document = new Document()) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            return output.toByteArray();
        }
    }

    private static byte[] tinyPdfWithPageKey() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.getPdfDictionary().set(PdfName.of("RemoveMe"), new PdfString("old"));
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            return output.toByteArray();
        }
    }

    private static PdfStream resolveStream(org.aspose.pdf.engine.pdfobjects.PdfBase value)
            throws Exception {
        if (value instanceof PdfObjectReference) {
            value = ((PdfObjectReference) value).dereference();
        }
        assertTrue(value instanceof PdfStream);
        return (PdfStream) value;
    }
}
