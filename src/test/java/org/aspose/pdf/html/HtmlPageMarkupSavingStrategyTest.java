package org.aspose.pdf.html;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlSaveOptions;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HtmlPageMarkupSavingStrategyTest {
    @TempDir Path dir;

    @Test void splitStreamDeliversIndependentPagesInSelectedOrder() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions options = split();
            List<String> pages = new ArrayList<>();
            List<Integer> htmlNumbers = new ArrayList<>(), pdfNumbers = new ArrayList<>();
            options.setCustomHtmlSavingStrategy(new HtmlSaveOptions.HtmlPageMarkupSavingStrategy() {
                public void invoke(HtmlSaveOptions.HtmlPageMarkupSavingInfo info) {
                    try { pages.add(new String(info.getContentStream().readAllBytes(), StandardCharsets.UTF_8)); }
                    catch (IOException e) { throw new RuntimeException(e); }
                    htmlNumbers.add(info.getHtmlHostPageNumber());
                    pdfNumbers.add(info.getPdfHostPageNumber());
                }
            });
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            doc.save(output, options);
            assertEquals(List.of(1, 2), htmlNumbers);
            assertEquals(List.of(3, 1), pdfNumbers);
            assertTrue(pages.get(0).contains("ThirdMarker"));
            assertFalse(pages.get(0).contains("FirstMarker"));
            assertTrue(pages.get(1).contains("FirstMarker"));
            assertFalse(pages.get(1).contains("ThirdMarker"));
            assertEquals(0, output.size());
            output.write(42);
        }
    }

    @Test void cancelledFilePageFallsBackAndStreamCancellationFailsClearly() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions options = split();
            options.setCustomHtmlSavingStrategy(new HtmlSaveOptions.HtmlPageMarkupSavingStrategy() {
                public void invoke(HtmlSaveOptions.HtmlPageMarkupSavingInfo info) {
                    info.setCustomProcessingCancelled(info.getHtmlHostPageNumber() == 2);
                }
            });
            doc.save(dir.resolve("out.html").toString(), options);
            assertFalse(Files.exists(dir.resolve("out1.html")));
            assertTrue(Files.readString(dir.resolve("out2.html")).contains("FirstMarker"));
            IOException e = assertThrows(IOException.class, () -> doc.save(new ByteArrayOutputStream(), options));
            assertTrue(e.getMessage().contains("no default file destination"));
            options.setCustomHtmlSavingStrategy(null);
            assertThrows(UnsupportedOperationException.class, () -> doc.save(new ByteArrayOutputStream(), options));
        }
    }

    @Test void unsplitCallbackAndCancellationPreserveFallbackAndExceptions() throws Exception {
        try (Document doc = fixture()) {
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setCustomHtmlSavingStrategy(new HtmlSaveOptions.HtmlPageMarkupSavingStrategy() {
                public void invoke(HtmlSaveOptions.HtmlPageMarkupSavingInfo info) {
                    assertEquals(1, info.getHtmlHostPageNumber());
                    assertEquals(0, info.getPdfHostPageNumber());
                    info.setCustomProcessingCancelled(true);
                }
            });
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            doc.save(output, options);
            assertTrue(output.toString(StandardCharsets.UTF_8).contains("ThirdMarker"));
            options.setCustomHtmlSavingStrategy(new HtmlSaveOptions.HtmlPageMarkupSavingStrategy() {
                public void invoke(HtmlSaveOptions.HtmlPageMarkupSavingInfo info) { throw new IllegalStateException("callback failed"); }
            });
            assertThrows(IllegalStateException.class, () -> doc.save(new ByteArrayOutputStream(), options));
        }
    }

    private static HtmlSaveOptions split() {
        HtmlSaveOptions options = new HtmlSaveOptions();
        options.setSplitIntoPages(true);
        options.setExplicitListOfSavedPages(new int[] {3, 1});
        return options;
    }
    private static Document fixture() throws IOException {
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            for (String marker : new String[] {"FirstMarker", "SecondMarker", "ThirdMarker"})
                doc.getPages().add().getParagraphs().add(new TextFragment(marker));
            doc.save(pdf);
        }
        return new Document(new java.io.ByteArrayInputStream(pdf.toByteArray()));
    }
}
