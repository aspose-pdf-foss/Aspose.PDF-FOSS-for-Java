package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlCssGridTest {
    @Test void fixedAndFractionalTracksShareOneRow() throws Exception {
        double[][] p = positions(".box{display:grid;grid-template-columns:50pt 1fr 2fr;gap:10pt}", "", true);
        assertEquals(60, p[1][0] - p[0][0], .1);
        assertEquals(10 + 230.0 / 3, p[2][0] - p[1][0], .1);
        assertEquals(p[0][1], p[1][1], .1);
        assertEquals(p[0][1], p[2][1], .1);
        assertTrue(p[3][1] < p[0][1]);
    }

    @Test void importantTrackListWinsOverInlineNormal() throws Exception {
        double[][] p = positions(".box{display:grid;grid-template-columns:40pt 1fr!important;column-gap:10pt}"
                + "#target{grid-template-columns:1fr 1fr}", "grid-template-columns:1fr 1fr", false);
        assertEquals(50, p[1][0] - p[0][0], .1);
        assertEquals(p[0][1], p[1][1], .1);
    }

    @Test void unsupportedTrackFunctionKeepsNormalFlow() throws Exception {
        double[][] p = positions(".box{display:grid;grid-template-columns:repeat(2,1fr)}", "", false);
        assertTrue(p[1][1] < p[0][1]);
    }

    @Test void fractionalTracksBelowOneLeaveUnusedSpace() throws Exception {
        double[][] p = positions(".box{display:grid;grid-template-columns:.25fr .25fr}", "", false);
        assertEquals(75, p[1][0] - p[0][0], .1);
        assertEquals(p[0][1], p[1][1], .1);
    }

    private static double[][] positions(String css, String inline, boolean three) throws Exception {
        String html = "<style>" + css + "</style><div class='box' id='target' style='" + inline + "'>"
                + "<div>Alpha</div><div>Beta</div>" + (three ? "<div>Gamma</div>" : "")
                + "</div><div>After</div>";
        HtmlLoadOptions options = new HtmlLoadOptions(); options.getPageInfo().setWidth(300);
        options.getPageInfo().setHeight(400); options.getPageInfo().getMargin().setLeft(0);
        options.getPageInfo().getMargin().setRight(0);
        byte[] pdf;
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) { doc.save(out); pdf = out.toByteArray(); }
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            String[] labels = three ? new String[] {"Alpha", "Beta", "Gamma", "After"}
                    : new String[] {"Alpha", "Beta", "After"};
            double[][] result = new double[labels.length][2];
            assertEquals(1, doc.getPages().size());
            for (int i = 0; i < labels.length; i++) {
                TextFragmentAbsorber found = new TextFragmentAbsorber(labels[i]); found.visit(doc.getPages().get(1));
                assertEquals(1, found.getTextFragments().size());
                result[i][0] = found.getTextFragments().get(1).getPosition().getXIndent();
                result[i][1] = found.getTextFragments().get(1).getPosition().getYIndent();
            }
            return result;
        }
    }
}
