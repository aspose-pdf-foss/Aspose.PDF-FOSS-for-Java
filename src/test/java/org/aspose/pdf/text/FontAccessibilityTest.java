package org.aspose.pdf.text;

import java.awt.GraphicsEnvironment;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FontAccessibilityTest {
    @Test
    void accessibilityChecksInstalledFontNameWithoutFontFallback() {
        java.awt.Font installed = GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts()[0];
        assertTrue(new Font(installed.getFontName(java.util.Locale.ROOT)).isAccessible());
        assertFalse(new Font("Nonexistent Font A5F35289-090B-4A1A-9FF8-124BA2B234BE").isAccessible());
        assertFalse(new Font().isAccessible());
    }
}
