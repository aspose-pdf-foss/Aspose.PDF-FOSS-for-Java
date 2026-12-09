package org.aspose.pdf.sdm.html;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.aspose.pdf.LoadOptions;
import org.aspose.pdf.sdm.Paragraph;
import org.aspose.pdf.sdm.Run;
import org.aspose.pdf.sdm.SdmDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HtmlCssImportTest {
    @TempDir Path root;

    private int color(HtmlSdmReader reader, String head, HtmlReadOptions options) {
        SdmDocument doc = reader.read("<html><head>" + head + "</head><body><p>Text</p></body></html>",
                root.toString(), options);
        return ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle().getColor();
    }

    @Test void importsNestedRelativeSheetsAndKeepsCascadeOrder() throws Exception {
        Files.createDirectories(root.resolve("styles/nested"));
        Files.writeString(root.resolve("styles/main.css"),
                "@import 'nested/child.css'; p {color:blue}");
        Files.writeString(root.resolve("styles/nested/child.css"),
                "@import url(../other.css); p {color:green}");
        Files.writeString(root.resolve("styles/other.css"), "p {color:red}");
        HtmlSdmReader reader = new HtmlSdmReader();
        assertEquals(0xFF0000FF, color(reader, "<link rel='stylesheet' href='styles/main.css'>", new HtmlReadOptions()));
        assertTrue(reader.getReport().getExternalStylesheets().isEmpty());
        Files.writeString(root.resolve("styles/main.css"), "@import 'nested/child.css';");
        assertEquals(0xFF008000, color(reader, "<link rel='stylesheet' href='styles/main.css'>", new HtmlReadOptions()));
    }

    @Test void handlesMissingCyclesMediaAndLateImports() throws Exception {
        Files.writeString(root.resolve("a.css"), "@import 'b.css'; p {color:green}");
        Files.writeString(root.resolve("b.css"), "@import 'a.css'; p {color:red}");
        HtmlSdmReader reader = new HtmlSdmReader();
        String css = "@import 'a.css' print; @import 'absent.css'; @import 'screen.css' screen; p {color:blue} @import 'late.css';";
        assertEquals(0xFF0000FF, color(reader, "<style>" + css + "</style>", new HtmlReadOptions()));
        assertEquals(java.util.Set.of("absent.css"), reader.getReport().getExternalStylesheets());
        assertTrue(reader.getReport().getUnsupportedCss().stream().anyMatch(s -> s.contains("cycle")));
        assertTrue(reader.getReport().getUnsupportedCss().contains("late or nested @import"));
    }

    @Test void customLoaderReceivesResolvedRelativeImportAndMaySupplyEncoding() {
        List<String> requests = new ArrayList<>();
        HtmlReadOptions options = new HtmlReadOptions();
        options.setResourceLoader(uri -> {
            requests.add(uri);
            String css = uri.equals("virtual/main.css") ? "@import 'nested.css';" : "p {color:green}";
            LoadOptions.ResourceLoadingResult result = new LoadOptions.ResourceLoadingResult(css.getBytes(StandardCharsets.UTF_8));
            result.setEncodingIfKnown(StandardCharsets.UTF_8);
            return result;
        });
        assertEquals(0xFF008000, color(new HtmlSdmReader(), "<link rel='stylesheet' href='virtual/main.css'>", options));
        assertEquals(List.of("virtual/main.css", "virtual/nested.css"), requests);
    }

    @Test void quotedSemicolonAndSameNamedNestedFilesResolveSeparately() throws Exception {
        Files.createDirectories(root.resolve("first"));
        Files.createDirectories(root.resolve("second"));
        Files.writeString(root.resolve("first/main.css"), "@import 'style;one.css';");
        Files.writeString(root.resolve("first/style;one.css"), "p {color:red}");
        Files.writeString(root.resolve("second/main.css"), "@import 'style;one.css';");
        Files.writeString(root.resolve("second/style;one.css"), "p {color:green}");
        String head = "<link rel='stylesheet' href='first/main.css'><link rel='stylesheet' href='second/main.css'>";
        assertEquals(0xFF008000, color(new HtmlSdmReader(), head, new HtmlReadOptions()));
    }

    @Test void screenMediaAndAbsoluteUrlImportsUseTheCorrectBase() {
        List<String> requests = new ArrayList<>();
        HtmlReadOptions options = new HtmlReadOptions();
        options.setMediaType(org.aspose.pdf.HtmlMediaType.Screen);
        options.setResourceLoader(uri -> {
            requests.add(uri);
            String css = uri.endsWith("main.css")
                    ? "@import '/shared.css' screen; @import 'print.css' print;"
                    : "p {color:green}";
            return new LoadOptions.ResourceLoadingResult(css.getBytes(StandardCharsets.UTF_8));
        });
        assertEquals(0xFF008000, color(new HtmlSdmReader(),
                "<link rel='stylesheet' href='https://example.invalid/css/main.css'>", options));
        assertEquals(List.of("https://example.invalid/css/main.css", "https://example.invalid/shared.css"), requests);
    }
}
