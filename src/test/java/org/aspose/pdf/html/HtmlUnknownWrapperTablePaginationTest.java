package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlUnknownWrapperTablePaginationTest {
    @Test void tableInsideUnknownWrapperRetainsEveryRowAndRepeatsHeader() throws Exception {
        StringBuilder html = new StringBuilder("<style>@page{size:180pt 130pt;margin:10pt}</style>"
                + "<div><part><article><table><thead><tr><th>Heading</th></tr></thead><tbody>");
        for (int i = 0; i < 14; i++) html.append(String.format("<tr><td>Row%02d</td></tr>", i));
        html.append("</tbody></table></article></part></div>");
        HtmlLoadOptions options = new HtmlLoadOptions(); options.setPriorityCssPageRule(true);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(html.toString().getBytes(StandardCharsets.UTF_8)), options)) {
            doc.save(bytes);
        }
        try (Document doc = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertTrue(doc.getPages().size() >= 2);
            for (int page = 1; page <= doc.getPages().size(); page++) {
                assertEquals(180, doc.getPages().get(page).getPageRect(true).getWidth(), .01);
                assertEquals(130, doc.getPages().get(page).getPageRect(true).getHeight(), .01);
                TextFragmentAbsorber header = new TextFragmentAbsorber("Heading"); header.visit(doc.getPages().get(page));
                assertEquals(1, header.getTextFragments().size(), "one repeated header on page " + page);
            }
            for (int i = 0; i < 14; i++) {
                int count = 0;
                for (int page = 1; page <= doc.getPages().size(); page++) {
                    TextFragmentAbsorber row = new TextFragmentAbsorber(String.format("Row%02d", i));
                    row.visit(doc.getPages().get(page)); count += row.getTextFragments().size();
                }
                assertEquals(1, count, "row " + i + " must appear exactly once");
            }
        }
    }
}
