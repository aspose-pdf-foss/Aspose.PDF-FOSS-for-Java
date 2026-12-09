package org.aspose.pdf.tests;

import org.aspose.pdf.Document;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Regression tests for sibling temporary files with relative in-place paths. */
class RelativeInPlaceSaveTest {

    @Test
    void bareDotAndNestedRelativePathsMustSaveInPlace() throws Exception {
        Path root = Path.of("target", "s09-relative-inplace");
        Files.createDirectories(root.resolve("nested"));
        List<Path> created = new ArrayList<>();
        try {
            // These two are deliberately created in the Maven working
            // directory so Path.of("file.pdf") has a null parent.
            Path bare = Path.of("s09-relative-bare.pdf");
            Path dot = Path.of("s09-relative-dot.pdf");
            Path nested = root.resolve("nested").resolve("file.pdf");
            created.add(bare);
            created.add(dot);
            created.add(nested);

            saveRelative(root, bare, bare.toString());
            saveRelative(root, dot, "." + java.io.File.separator + dot.toString());
            saveRelative(root, nested, nested.toString());
        } finally {
            for (Path path : created) {
                Files.deleteIfExists(path);
            }
            Files.deleteIfExists(root.resolve("nested"));
            Files.deleteIfExists(root);
        }
    }

    @Test
    void absolutePathMustStillSaveInPlace() throws Exception {
        Path path = Files.createTempFile("s09-absolute-", ".pdf").toAbsolutePath();
        try {
            writePdf(path);
            saveAndCheck(path, path.toString());
        } finally {
            Files.deleteIfExists(path);
        }
    }

    private static void saveRelative(Path workspaceRoot, Path relativeTarget,
                                     String documentPath) throws Exception {
        Path absolute = relativeTarget.toAbsolutePath();
        writePdf(absolute);
        saveAndCheck(absolute, documentPath);
    }

    private static void saveAndCheck(Path absolutePath, String documentPath) throws Exception {
        try (Document document = new Document(documentPath)) {
            assertDoesNotThrow(() -> document.save(documentPath));
        }
        try (Document reopened = new Document(absolutePath.toString())) {
            assertTrue(reopened.getPages().size() > 0, "in-place result must remain a valid PDF");
        }
    }

    private static void writePdf(Path path) throws Exception {
        try (Document document = new Document()) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            Files.write(path, output.toByteArray());
        }
    }
}
