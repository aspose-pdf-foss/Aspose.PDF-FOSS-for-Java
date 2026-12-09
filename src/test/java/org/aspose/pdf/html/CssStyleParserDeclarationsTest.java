package org.aspose.pdf.html;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CssStyleParserDeclarationsTest {
    @Test void fontFamilyListPreservesCommasWithinQuotedNames() {
        assertEquals("Family, One", CssStyleParser.parseFont(" 'Family, One', serif"));
        assertEquals("Family, Two", CssStyleParser.parseFont("\"Family, Two\", sans-serif"));
        assertEquals("Arial", CssStyleParser.parseFont("Arial, serif"));
    }
    @Test void splitsOnlyAtTopLevelAndPreservesStringsAndNestedBlocks() {
        assertEquals(Arrays.asList("font-family: 'A;B'", " value: fn([a;b], {x:y;z:q})", " color:red"),
                CssStyleParser.splitDeclarations("font-family: 'A;B'; value: fn([a;b], {x:y;z:q}); color:red"));
        assertEquals(Arrays.asList("x: a\\;b", " y: 'a\\'b;c'", " color: red"),
                CssStyleParser.splitDeclarations("x: a\\;b; y: 'a\\'b;c'; color: red"));
    }

    @Test void skipsCommentsAndRecoversAfterMalformedDeclaration() {
        assertEquals(Arrays.asList("color : red", "width: 10px"),
                CssStyleParser.splitDeclarations("color/**/: red;broken: );width: 10px"));
        assertEquals(Arrays.asList("color: red", " width: 10px"),
                CssStyleParser.splitDeclarations("color: red; bad:'line\nbreak; width: 10px"));
        assertEquals(Arrays.asList("color:red"), CssStyleParser.splitDeclarations("color:red; x: fn(unclosed"));
    }

    @Test void appliesFollowingStylesWithoutSplittingQuotedFamily() {
        CssContext context = new CssContext();
        CssStyleParser.applyInlineStyle(context, "font-family:'Family;Name'; color/**/:red; width:25px");
        assertEquals("Family;Name", context.getFontFamily());
        assertEquals(25, context.getWidth(), 0.001);
        assertArrayEquals(org.aspose.pdf.Color.RED.getComponents(), context.getColor().getComponents(), 0.001);
    }
}
