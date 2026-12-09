package org.aspose.pdf.tests;

import org.aspose.pdf.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Regression tests for the Document parser lifecycle after in-place commit. */
class InPlaceSaveLifecycleTest {

    @Test
    void sameDocumentMustSupportSaveUpdateSaveAndReopen(@TempDir Path tempDir) throws Exception {
        Path path = tempDir.resolve("relative-lifecycle.pdf").toAbsolutePath();
        createPdf(path);

        try (Document document = new Document(path.toString())) {
            document.getInfo().setTitle("change-A");
            document.save(path.toString());

            document.getInfo().setSubject("change-B");
            assertDoesNotThrow(() -> document.save(path.toString()));
        }

        try (Document reopened = new Document(path.toString())) {
            assertEquals("change-A", reopened.getInfo().getTitle());
            assertEquals("change-B", reopened.getInfo().getSubject());
        }
    }

    @Test
    void repeatedUnmodifiedInPlaceSaveMustRemainValid(@TempDir Path tempDir) throws Exception {
        Path path = tempDir.resolve("repeat.pdf").toAbsolutePath();
        createPdf(path);

        try (Document document = new Document(path.toString())) {
            document.save(path.toString());
            document.save(path.toString());
            document.save(path.toString());
        }

        try (Document reopened = new Document(path.toString())) {
            assertNotNull(reopened.getPages());
            assertTrue(reopened.getPages().size() > 0);
        }
    }

    @Test
    void closeRemainsIdempotentAfterInPlaceCommit(@TempDir Path tempDir) throws Exception {
        Path path = tempDir.resolve("close.pdf").toAbsolutePath();
        createPdf(path);
        Document document = new Document(path.toString());
        document.save(path.toString());
        assertDoesNotThrow(document::close);
        assertDoesNotThrow(document::close);
    }

    private static void createPdf(Path path) throws Exception {
        try (Document document = new Document()) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            Files.write(path, output.toByteArray());
        }
    }
}
