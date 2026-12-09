package org.aspose.pdf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TocInfoLevelFormatTest {
    @Test
    void formatLevelsProvideIndependentEditableDefaults() {
        TocInfo toc = new TocInfo();
        toc.setFormatArrayLength(2);

        TocInfo.LevelFormat first = toc.getFormatArray()[0];
        TocInfo.LevelFormat second = toc.getFormatArray()[1];
        assertNotNull(first.getTextState());
        assertNotNull(first.getMargin());
        assertNotNull(second.getTextState());
        assertNotNull(second.getMargin());
        assertNotSame(first.getTextState(), second.getTextState());
        assertNotSame(first.getMargin(), second.getMargin());

        double otherSize = second.getTextState().getFontSize();
        double otherLeft = second.getMargin().getLeft();
        first.getTextState().setFontSize(10);
        first.getMargin().setLeft(20);
        assertEquals(10, first.getTextState().getFontSize());
        assertEquals(20, first.getMargin().getLeft());
        assertEquals(otherSize, second.getTextState().getFontSize());
        assertEquals(otherLeft, second.getMargin().getLeft());
    }
}
