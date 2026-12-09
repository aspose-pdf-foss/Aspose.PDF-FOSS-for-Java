package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Print stylesheet page breaks and repeated fixed boxes through PDF round-trip. */
class HtmlPrintFixedLayoutTest {
    @Test
    void printFixedBlocksRepeatOutsideFlowAndBreakRulesCreatePages() throws Exception {
        String html = "<html><head><style>"
                + "@media screen {header {position:static}}"
                + "@media print {header {position:fixed;top:0} footer {position:fixed;bottom:0}"
                + ".newpage {page-break-before:always}}"
                + "</style></head><body><header>Running header</header>"
                + "<p>First body</p><p class='newpage'>Second body</p>"
                + "<footer>Running footer</footer></body></html>";
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document original = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
                new HtmlLoadOptions())) {
            original.save(bytes);
        }
        try (Document pdf = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertEquals(2, pdf.getPages().size());
            for (int i = 1; i <= 2; i++) {
                TextFragmentAbsorber absorber = new TextFragmentAbsorber();
                absorber.visit(pdf.getPages().get(i));
                StringBuilder text = new StringBuilder();
                double headerY = -1, footerY = -1;
                for (TextFragment fragment : absorber.getTextFragments()) {
                    text.append(fragment.getText()).append('|');
                    if (fragment.getText().contains("Running header")) headerY = fragment.getRectangle().getLLY();
                    if (fragment.getText().contains("Running footer")) footerY = fragment.getRectangle().getLLY();
                }
                assertTrue(text.toString().contains(i == 1 ? "First body" : "Second body"));
                assertFalse(text.toString().contains(i == 1 ? "Second body" : "First body"));
                assertEquals(1, count(text.toString(), "Running header"));
                assertEquals(1, count(text.toString(), "Running footer"));
                assertTrue(headerY > footerY && footerY >= 0, text.toString());
            }
        }
    }

    @Test
    void inlinePositionOverrideDoesNotRepeatScreenOnlyFixedBox() throws Exception {
        String html = "<html><head><style>@media screen {header {position:fixed;top:0}}"
                + "@media print {header {position:fixed;top:0}}</style></head><body>"
                + "<header style='position:static'>Normal header</header><p>First</p>"
                + "<p style='page-break-before:always'>Second</p></body></html>";
        try (Document pdf = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
                new HtmlLoadOptions())) {
            assertEquals(2, pdf.getPages().size());
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            absorber.visit(pdf.getPages().get(2));
            for (TextFragment fragment : absorber.getTextFragments()) {
                assertFalse(fragment.getText().contains("Normal header"));
            }
        }
    }

    private static int count(String text, String part) {
        int n = 0;
        for (int i = 0; (i = text.indexOf(part, i)) >= 0; i += part.length()) n++;
        return n;
    }
}
