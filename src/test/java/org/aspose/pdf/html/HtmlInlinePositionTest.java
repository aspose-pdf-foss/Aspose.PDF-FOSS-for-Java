package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Inline margins, relative offsets and generated-content selectors in HTML. */
class HtmlInlinePositionTest {
    @Test void absolutelyPositionedGeneratedContentDoesNotMoveText() throws Exception {
        double[] baseline = pseudoPositions(false);
        double[] generated = pseudoPositions(true);
        assertEquals(baseline[0], generated[0], .05);
        assertEquals(-15, generated[1] - generated[0], .05);
    }

    private static double[] pseudoPositions(boolean generated) throws Exception {
        String css = generated ? "p::before{content:'*';position:absolute;left:-15pt}" : "";
        String html = "<html><head><style>" + css + "</style></head><body><p>Alpha</p></body></html>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextFragmentAbsorber alpha = new TextFragmentAbsorber("Alpha");
            alpha.visit(doc.getPages().get(1));
            double marker = 0;
            if (generated) {
                TextFragmentAbsorber star = new TextFragmentAbsorber("*");
                star.visit(doc.getPages().get(1));
                marker = star.getTextFragments().get(1).getPosition().getXIndent();
            }
            return new double[] {alpha.getTextFragments().get(1).getPosition().getXIndent(), marker};
        }
    }
    @Test void absoluteBlockUsesPositionedAncestorWithoutMovingFollowingText() throws Exception {
        double[] baseline = blockPositions(false);
        double[] positioned = blockPositions(true);
        assertEquals(baseline[0], positioned[0], .05, "absolute box must not consume flow height");
        assertEquals(140, positioned[1], .05, "left is relative to the positioned container");
    }

    private static double[] blockPositions(boolean withFloating) throws Exception {
        String floating = withFloating ? "<div style='position:absolute;left:40pt;top:20pt;width:100pt'>Floating</div>" : "";
        String html = "<div style='position:relative'><p>Before</p>" + floating + "<p>After</p></div>";
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.getPageInfo().getMargin().setLeft(100);
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options)) {
            TextFragmentAbsorber after = new TextFragmentAbsorber("After");
            after.visit(doc.getPages().get(1));
            double x = 0;
            if (withFloating) {
                TextFragmentAbsorber found = new TextFragmentAbsorber("Floating");
                found.visit(doc.getPages().get(1));
                x = found.getTextFragments().get(1).getPosition().getXIndent();
            }
            return new double[] {after.getTextFragments().get(1).getPosition().getYIndent(), x};
        }
    }
    @Test void relativeInlineSpanMovesInBothAxesWithoutChangingFollowingFlow() throws Exception {
        double[] baseline = spanPositions("");
        double[] shifted = spanPositions("position:relative;left:8pt;top:6pt");
        assertEquals(8, shifted[0] - baseline[0], .05);
        assertEquals(-6, shifted[1] - baseline[1], .05);
        assertEquals(baseline[2], shifted[2], .05);
        assertEquals(baseline[3], shifted[3], .05);
    }

    private static double[] spanPositions(String style) throws Exception {
        String html = "<html><body><p><span style='" + style + "'>Alpha</span> Tail</p></body></html>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            TextFragmentAbsorber alpha = new TextFragmentAbsorber("Alpha");
            TextFragmentAbsorber tail = new TextFragmentAbsorber("Tail");
            alpha.visit(doc.getPages().get(1));
            tail.visit(doc.getPages().get(1));
            return new double[] {alpha.getTextFragments().get(1).getPosition().getXIndent(),
                    alpha.getTextFragments().get(1).getPosition().getYIndent(),
                    tail.getTextFragments().get(1).getPosition().getXIndent(),
                    tail.getTextFragments().get(1).getPosition().getYIndent()};
        }
    }
    @Test void negativeMarginAffectsFlowButRelativeLeftOnlyMovesLink() throws Exception {
        double[] baseline = positions("");
        double[] shifted = positions("margin-left:-2em;position:relative;left:1em");
        // 'small' is 13 CSS px, or 9.75 PDF points.
        assertEquals(-9.75, shifted[0] - baseline[0], .05);
        assertEquals(-19.5, shifted[1] - baseline[1], .05);
    }

    private static double[] positions(String style) throws Exception {
        String html = "<html><head><style>body{font:small 'Verdana';} "
                + "a:before{position:relative;left:-5em;color:red}</style></head>"
                + "<body><p><a href='https://example.org' style='" + style
                + "'>Alpha</a> Tail</p></body></html>";
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.getPageInfo().getMargin().setLeft(100);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options)) {
            doc.save(output);
        }
        try (Document doc = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            TextFragmentAbsorber alpha = new TextFragmentAbsorber("Alpha");
            TextFragmentAbsorber tail = new TextFragmentAbsorber("Tail");
            alpha.visit(doc.getPages().get(1));
            tail.visit(doc.getPages().get(1));
            return new double[] {alpha.getTextFragments().get(1).getPosition().getXIndent(),
                    tail.getTextFragments().get(1).getPosition().getXIndent()};
        }
    }
}
