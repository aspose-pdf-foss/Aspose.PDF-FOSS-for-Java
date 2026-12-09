package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlOutputMode;
import org.aspose.pdf.HtmlSaveOptions;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** HTML file splitting and 1-based source-page selection. */
class HtmlPageSelectionTest {
    @TempDir Path directory;

    @Test
    void splitUsesOutputOrderAndDoesNotCreateBaseFile() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setSplitIntoPages(true);
            options.setExplicitListOfSavedPages(new int[] {3, 1});
            Path output = directory.resolve("result.html");
            doc.save(output.toString(), options);
            assertFalse(Files.exists(output));
            assertPage(directory.resolve("result1.html"), "ThirdMarker", "FirstMarker", "SecondMarker");
            assertPage(directory.resolve("result2.html"), "FirstMarker", "ThirdMarker", "SecondMarker");
            try (Stream<Path> files = Files.list(directory)) {
                assertEquals(2, files.count());
            }
        }
    }

    @Test
    void unsplitWritesOnlySelectedPagesAndNoOtherFiles() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setExplicitListOfSavedPages(new int[] {3, 1});
            Path output = directory.resolve("result.html");
            doc.save(output.toString(), options);
            String html = Files.readString(output, StandardCharsets.UTF_8);
            assertTrue(html.contains("ThirdMarker"));
            assertTrue(html.contains("FirstMarker"));
            assertTrue(html.indexOf("ThirdMarker") < html.indexOf("FirstMarker"));
            assertFalse(html.contains("SecondMarker"));
            try (Stream<Path> files = Files.list(directory)) {
                assertEquals(1, files.count());
            }
        }
    }

    @Test
    void validatesListsBeforeCreatingOutput() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setSplitIntoPages(true);
            Path output = directory.resolve("result.html");
            int[][] invalid = { {}, {0}, {-1}, {2, 2}, {4} };
            for (int[] pages : invalid) {
                options.setExplicitListOfSavedPages(pages);
                assertThrows(IllegalArgumentException.class, () -> doc.save(output.toString(), options));
            }
            try (Stream<Path> files = Files.list(directory)) {
                assertEquals(0, files.count());
            }
        }
    }

    @Test
    void streamHonoursSelectionAndRejectsSplitting() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setExplicitListOfSavedPages(new int[] {2});
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            doc.save(output, options);
            String html = output.toString(StandardCharsets.UTF_8);
            assertTrue(html.contains("SecondMarker"));
            assertFalse(html.contains("FirstMarker"));
            assertFalse(html.contains("ThirdMarker"));
            options.setSplitIntoPages(true);
            assertThrows(UnsupportedOperationException.class,
                    () -> doc.save(new ByteArrayOutputStream(), options));
        }
    }

    @Test
    void structuralModePreservesDefaultAndSupportsSelectedPages() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setOutputMode(HtmlOutputMode.STRUCTURAL);
            Path output = directory.resolve("structural.html");
            doc.save(output.toString(), options);
            String html = Files.readString(output, StandardCharsets.UTF_8);
            assertTrue(html.contains("FirstMarker"));
            assertTrue(html.contains("ThirdMarker"));
            options.setExplicitListOfSavedPages(new int[] {2});
            Path selected = directory.resolve("selected.html");
            doc.save(selected.toString(), options);
            assertPage(selected, "SecondMarker", "FirstMarker", "ThirdMarker");
            options.setExplicitListOfSavedPages(new int[] {3, 1});
            options.setSplitIntoPages(true);
            doc.save(directory.resolve("split.html").toString(), options);
            assertPage(directory.resolve("split1.html"), "ThirdMarker", "FirstMarker", "SecondMarker");
            assertPage(directory.resolve("split2.html"), "FirstMarker", "ThirdMarker", "SecondMarker");
        }
    }

    private static void assertPage(Path file, String expected, String... excluded) throws Exception {
        String html = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(html.contains(expected));
        for (String absent : excluded) assertFalse(html.contains(absent));
    }

    private static Document fixture() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            for (String text : new String[] {"FirstMarker", "SecondMarker", "ThirdMarker"}) {
                doc.getPages().add().getParagraphs().add(new TextFragment(text));
            }
            doc.save(bytes);
        }
        return new Document(new ByteArrayInputStream(bytes.toByteArray()));
    }
}
