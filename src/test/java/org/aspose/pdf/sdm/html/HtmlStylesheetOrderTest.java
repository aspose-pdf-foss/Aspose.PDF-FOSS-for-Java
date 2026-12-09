package org.aspose.pdf.sdm.html;

import java.nio.file.Files;
import java.nio.file.Path;
import org.aspose.pdf.sdm.Paragraph;
import org.aspose.pdf.sdm.Run;
import org.aspose.pdf.sdm.SdmDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlStylesheetOrderTest {
    @TempDir Path root;

    private int color(HtmlSdmReader reader, String source) {
        SdmDocument doc = reader.read(source, root.toString(), new HtmlReadOptions());
        Paragraph p = (Paragraph) doc.getChildren().get(0);
        return ((Run) p.getInline().get(0)).getStyle().getColor();
    }

    @Test void laterStyleOrLinkWinsAtEqualSpecificity() throws Exception {
        Files.writeString(root.resolve("blue.css"), "p {color:blue}");
        String link = "<link rel='stylesheet' href='blue.css'>";
        String style = "<style>p {color:red}</style>";
        HtmlSdmReader reader = new HtmlSdmReader();
        assertEquals(0xFF0000FF, color(reader, "<html><head>" + style + link + "</head><body><p>X</p></body></html>"));
        assertEquals(0xFFFF0000, color(reader, "<html><head>" + link + style + "</head><body><p>X</p></body></html>"));
    }

    @Test void repeatedLinkIsAppliedAtEachPositionAndImportsExpandThere() throws Exception {
        Files.writeString(root.resolve("outer.css"), "@import 'inner.css';");
        Files.writeString(root.resolve("inner.css"), "p {color:green}");
        String link = "<link rel='stylesheet' href='outer.css'>";
        String style = "<style>p {color:red}</style>";
        HtmlSdmReader reader = new HtmlSdmReader();
        assertEquals(0xFF008000, color(reader, "<html><head>" + link + style + link + "</head><body><p>X</p></body></html>"));
        assertTrue(reader.getReport().getExternalStylesheets().isEmpty());
    }

    @Test void laterRuleDoesNotOverrideGreaterSpecificityAndMissingSheetIsReported() {
        String source = "<html><head><style>#target {color:red}</style><link rel='stylesheet' href='missing.css'>"
                + "<style>p {color:blue}</style></head><body><p id='target'>X</p></body></html>";
        HtmlSdmReader reader = new HtmlSdmReader();
        assertEquals(0xFFFF0000, color(reader, source));
        assertTrue(reader.getReport().getExternalStylesheets().contains("missing.css"));
    }
}
