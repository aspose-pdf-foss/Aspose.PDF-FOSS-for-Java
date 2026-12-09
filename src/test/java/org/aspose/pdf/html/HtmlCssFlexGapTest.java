package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlCssFlexGapTest {
    @Test void rowGapShorthandUsesSecondComponentAndKeepsFollowingFlow() throws Exception {
        double[][] zero = positions(".box{display:flex;gap:0}", "");
        double[][] withGap = positions(".box{display:flex;gap:10px 40pt}", "");
        assertEquals(zero[0][0], withGap[0][0], .1);
        // Two equal columns split the extra 40pt gap between their widths.
        assertEquals(20, withGap[1][0] - zero[1][0], .1);
        assertEquals(withGap[0][1], withGap[1][1], .1);
        assertTrue(withGap[2][1] < withGap[1][1]);
    }

    @Test void importantLonghandWinsAndInvalidValuesDoNotOverride() throws Exception {
        double[][] reference = positions(".box{display:flex;column-gap:40pt}", "");
        double[][] actual = positions(".box{display:flex;gap:2pt 40pt!important}"
                + "#target{column-gap:3pt}", "column-gap:4pt;gap:-1px;column-gap:bogus");
        assertEquals(reference[1][0], actual[1][0], .1);
    }

    @Test void laterLonghandAndInitialOverrideShorthand() throws Exception {
        double[][] zero = positions(".box{display:flex;gap:0}", "");
        double[][] later = positions(".box{display:flex;gap:30pt;column-gap:initial}", "");
        assertEquals(zero[1][0], later[1][0], .1);
    }

    @Test void unresolvedPercentageDoesNotLeaveEarlierLengthActive() throws Exception {
        double[][] legacy = positions(".box{display:flex}", "");
        double[][] unresolved = positions(".box{display:flex;gap:40pt;column-gap:10%}", "");
        assertEquals(legacy[1][0], unresolved[1][0], .1);
    }

    @Test void tableHeuristicDoesNotUseFlexGap() throws Exception {
        double[][] legacy = positions(".box{display:table}", "");
        double[][] gap = positions(".box{display:table;gap:40pt}", "");
        assertEquals(legacy[1][0], gap[1][0], .1);
    }

    private static double[][] positions(String styles, String inline) throws Exception {
        String html = "<style>" + styles + "</style><div class='box' id='target' style='" + inline
                + "'><div>Alpha</div><div>Beta</div></div><div>After</div>";
        byte[] pdf;
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
                new HtmlLoadOptions()); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            doc.save(output);
            pdf = output.toByteArray();
        }
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            assertEquals(1, doc.getPages().size());
            double[][] result = new double[3][2];
            String[] labels = {"Alpha", "Beta", "After"};
            for (int i = 0; i < labels.length; i++) {
                TextFragmentAbsorber found = new TextFragmentAbsorber(labels[i]);
                found.visit(doc.getPages().get(1));
                assertEquals(1, found.getTextFragments().size());
                var position = found.getTextFragments().get(1).getPosition();
                result[i][0] = position.getXIndent();
                result[i][1] = position.getYIndent();
            }
            return result;
        }
    }
}
