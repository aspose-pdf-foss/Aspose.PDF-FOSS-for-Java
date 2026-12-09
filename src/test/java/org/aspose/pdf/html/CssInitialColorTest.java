package org.aspose.pdf.html;

import org.aspose.pdf.Color;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CssInitialColorTest {
    @Test void initialResetsInheritedColorAndBackground() {
        CssContext parent = new CssContext();
        CssStyleParser.applyInlineStyle(parent, "color:red");
        CssContext child = parent.inherit();
        CssStyleParser.applyInlineStyle(child, "background-color:red; color:INITIAL; background-color:initial");
        assertSame(Color.BLACK, child.getColor());
        assertNull(child.getBackgroundColor());
    }
}
