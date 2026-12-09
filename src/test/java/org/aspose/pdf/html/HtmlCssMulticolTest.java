package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlCssMulticolTest {
    @Test void forcedColumnBreakPlacesSimpleBlocksInSeparateColumns() throws Exception {
        double[][] p = positions(".box{column-count:2;column-gap:20pt}.next{break-before:column}", "");
        assertEquals(160, p[1][0] - p[0][0], .1);
        assertEquals(p[0][1], p[1][1], .1);
        assertTrue(p[2][1] < p[1][1]);
    }

    @Test void importantCountWinsAndNormalGapUsesFontSize() throws Exception {
        double[][] p = positions(".box{column-count:2!important;font-size:12pt}.next{break-before:column}"
                + "#target{column-count:3}", "column-count:3");
        assertEquals(156, p[1][0] - p[0][0], .1);
        assertEquals(p[0][1], p[1][1], .1);
    }

    @Test void withoutColumnBreakUsesExistingFlow() throws Exception {
        double[][] p = positions(".box{column-count:2;column-gap:20pt}", "");
        assertTrue(p[1][1] < p[0][1]);
    }

    @Test void multilineContentFallsBackToExistingFlow() throws Exception {
        double[][] p = positions(".box{column-count:2;column-gap:20pt}.next{break-before:column}",
                "", "Alpha " + "longword ".repeat(15));
        assertTrue(p[1][1] < p[0][1]);
    }

    private static double[][] positions(String css, String inline) throws Exception {
        return positions(css, inline, "Alpha");
    }

    private static double[][] positions(String css, String inline, String first) throws Exception {
        String html = "<style>" + css + "</style><div class='box' id='target' style='" + inline + "'>"
                + "<div>" + first + "</div><div class='next'>Beta</div></div><div>After</div>";
        HtmlLoadOptions options = new HtmlLoadOptions(); options.getPageInfo().setWidth(300);
        options.getPageInfo().setHeight(400); options.getPageInfo().getMargin().setLeft(0);
        options.getPageInfo().getMargin().setRight(0);
        byte[] pdf;
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) { doc.save(out); pdf = out.toByteArray(); }
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            assertEquals(1, doc.getPages().size());
            String[] labels = {"Alpha", "Beta", "After"}; double[][] p = new double[3][2];
            for (int i = 0; i < labels.length; i++) {
                TextFragmentAbsorber found = new TextFragmentAbsorber(labels[i]); found.visit(doc.getPages().get(1));
                assertEquals(1, found.getTextFragments().size());
                p[i][0] = found.getTextFragments().get(1).getPosition().getXIndent();
                p[i][1] = found.getTextFragments().get(1).getPosition().getYIndent();
            }
            return p;
        }
    }
}
