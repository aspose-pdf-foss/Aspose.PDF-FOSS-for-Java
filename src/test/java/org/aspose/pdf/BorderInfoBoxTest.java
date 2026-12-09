package org.aspose.pdf;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BorderInfoBoxTest {
    @Test
    void boxStylesAllFourOuterSides() {
        BorderInfo border = new BorderInfo(BorderSide.Box, 4, Color.getBlack());
        assertEquals(4, border.getTop().getLineWidth(), 0.001);
        assertEquals(4, border.getBottom().getLineWidth(), 0.001);
        assertEquals(4, border.getLeft().getLineWidth(), 0.001);
        assertEquals(4, border.getRight().getLineWidth(), 0.001);
    }
}
