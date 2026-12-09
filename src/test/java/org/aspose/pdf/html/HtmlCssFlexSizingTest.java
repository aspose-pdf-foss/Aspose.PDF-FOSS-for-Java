package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlCssFlexSizingTest {
    @Test void distributesFreeSpaceByGrowFactorsAndGap() throws Exception {
        double[] x = positions(".a{flex-basis:100pt;flex-grow:1} .b{flex-basis:150pt;flex-grow:2}", "gap:10pt");
        assertEquals(100 + 40.0 / 3 + 10, x[1] - x[0], .1);
    }

    @Test void shrinksByScaledFactorsWhenMinimumsAreZero() throws Exception {
        double[] x = positions(".a{flex-basis:200pt;flex-shrink:1;min-width:0}"
                + ".b{flex-basis:100pt;flex-shrink:2;min-width:0}", "gap:60pt");
        assertEquals(170 + 60, x[1] - x[0], .1);
    }

    @Test void respectsImportantGrowAndDefaultsToZeroGap() throws Exception {
        double[] x = positions(".a{flex-basis:100pt;flex-grow:1!important}"
                + "#first{flex-grow:0} .b{flex-basis:100pt;flex-grow:1}", "");
        assertEquals(150, x[1] - x[0], .1);
    }

    @Test void partialGrowFactorsLeaveSomeSpaceUnallocated() throws Exception {
        double[] x = positions(".a{flex-basis:100pt;flex-grow:.25}"
                + ".b{flex-basis:100pt;flex-grow:.25}", "gap:0");
        assertEquals(125, x[1] - x[0], .1);
    }

    @Test void fractionalShrinkFactorsCanLeaveOverflow() throws Exception {
        double[] x = positions(".a{flex-basis:200pt;flex-shrink:.25;min-width:0}"
                + ".b{flex-basis:100pt;flex-shrink:.25;min-width:0}", "gap:60pt");
        assertEquals(180 + 60, x[1] - x[0], .1);
    }

    @Test void unresolvedAutomaticMinimumKeepsLegacyLayout() throws Exception {
        double[] x = positions(".a{flex-basis:200pt;flex-shrink:1}"
                + ".b{flex-basis:100pt;flex-shrink:2}", "gap:60pt");
        assertEquals(180, x[1] - x[0], .1);
    }

    @Test void numericFlexShorthandDistributesByProportion() throws Exception {
        double[] x = positions(".a{flex:1;min-width:0}.b{flex:2;min-width:0}", "gap:0");
        assertEquals(100, x[1] - x[0], .1);
    }

    @Test void threePartShorthandResolvesDefiniteBases() throws Exception {
        double[] x = positions(".a{flex:1 1 50pt;min-width:0}.b{flex:2 1 100pt;min-width:0}", "gap:0");
        assertEquals(100, x[1] - x[0], .1);
    }

    @Test void shorthandAndLonghandCascadePerComponent() throws Exception {
        double[] x = positions(".a{flex-grow:2!important;flex:1;min-width:0}"
                + ".b{flex:1;min-width:0}", "gap:0");
        assertEquals(200, x[1] - x[0], .1);
        double[] later = positions(".a{flex:2;flex-basis:50pt;flex-grow:0;min-width:0}"
                + ".b{flex:1;min-width:0}", "gap:0");
        assertEquals(50, later[1] - later[0], .1);
    }

    @Test void importantShorthandOverridesInlineNormalLonghand() throws Exception {
        double[] x = positions(".a{flex:1!important;min-width:0}.b{flex:2;min-width:0}", "gap:0");
        assertEquals(100, x[1] - x[0], .1);
    }

    @Test void zeroPercentAndTwoNumberShorthandAreDefiniteInSimpleRow() throws Exception {
        double[] x = positions(".a{flex:1 0%;min-width:0}.b{flex:2 1;min-width:0}", "gap:0");
        assertEquals(100, x[1] - x[0], .1);
    }

    @Test void orderChangesVisualPositionWithoutChangingItemWidths() throws Exception {
        double[] x = positions(".a{flex:1;min-width:0;order:2}.b{flex:2;min-width:0;order:-1}", "gap:0");
        assertEquals(200, x[0] - x[1], .1);
    }

    @Test void importantOrderWinsOverMoreSpecificNormalRule() throws Exception {
        double[] x = positions(".a{flex:1!important;min-width:0;order:2!important}"
                + "#first{order:-1}.b{flex:2;min-width:0;order:0}", "gap:0");
        assertEquals(200, x[0] - x[1], .1);
    }

    @Test void equalOrderPreservesSourceOrder() throws Exception {
        double[] x = positions(".a{flex:1;min-width:0;order:-1}.b{flex:2;min-width:0;order:-1}", "gap:0");
        assertEquals(100, x[1] - x[0], .1);
    }

    private static double[] positions(String itemCss, String parentStyle) throws Exception {
        String html = "<style>.box{display:flex}" + itemCss + "</style><div class='box' style='" + parentStyle
                + "'><div class='a' id='first' style='flex-grow:0'>Alpha</div><div class='b'>Beta</div></div><div>After</div>";
        // Tests which do not check inline precedence must leave grow to their stylesheet.
        if (!itemCss.contains("!important")) html = html.replace(" style='flex-grow:0'", "");
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.getPageInfo().setWidth(300); options.getPageInfo().setHeight(400);
        options.getPageInfo().getMargin().setLeft(0); options.getPageInfo().getMargin().setRight(0);
        byte[] pdf;
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) { doc.save(out); pdf = out.toByteArray(); }
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            assertEquals(1, doc.getPages().size());
            double[] x = new double[3], y = new double[3];
            String[] labels = {"Alpha", "Beta", "After"};
            for (int i = 0; i < labels.length; i++) {
                TextFragmentAbsorber found = new TextFragmentAbsorber(labels[i]); found.visit(doc.getPages().get(1));
                assertEquals(1, found.getTextFragments().size());
                x[i] = found.getTextFragments().get(1).getPosition().getXIndent();
                y[i] = found.getTextFragments().get(1).getPosition().getYIndent();
            }
            assertEquals(y[0], y[1], .1); assertTrue(y[2] < y[1]);
            return x;
        }
    }
}
