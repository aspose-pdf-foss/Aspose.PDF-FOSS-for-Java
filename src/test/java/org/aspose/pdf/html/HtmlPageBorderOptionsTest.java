package org.aspose.pdf.html;

import java.awt.Color;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlSaveOptions;
import org.aspose.pdf.SaveOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** HTML page paper borders use independent sides and preserve page contents. */
class HtmlPageBorderOptionsTest {
    @TempDir Path dir;

    @Test void commonStyleCopiesEachSideAndValidatesArguments() {
        SaveOptions.BorderPartStyle common = style(Color.BLUE, 2, SaveOptions.HtmlBorderLineType.Solid);
        SaveOptions.BorderInfo border = new SaveOptions.BorderInfo(common);
        assertNotSame(common, border.getTopStyleIfAny());
        assertNotSame(border.getTopStyleIfAny(), border.getRightStyleIfAny());
        common.setColor(Color.RED);
        border.getTopStyleIfAny().setWidthInPoints(3);
        assertEquals(Color.BLUE, border.getRightStyleIfAny().getColor());
        assertEquals(2, border.getRightStyleIfAny().getWidthInPoints());
        assertThrows(IllegalArgumentException.class, () -> common.setWidthInPoints(0));
        assertThrows(IllegalArgumentException.class, () -> common.setLineType(null));
        assertThrows(IllegalArgumentException.class, () -> common.setColor(null));
        assertNull(new SaveOptions.BorderInfo().getLeftStyleIfAny());
    }

    @Test void distinctSidesAndMarginAreScaledAndRemainInBodyFragment() throws Exception {
        try (Document doc = new Document()) {
            doc.getPages().add();
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setScale(2);
            options.setRasterizeVectorGraphics(false);
            options.setAdditionalMarginWidthInPoints(10);
            SaveOptions.BorderInfo border = new SaveOptions.BorderInfo();
            border.setTopStyleIfAny(style(Color.BLUE, 5, SaveOptions.HtmlBorderLineType.Solid));
            border.setRightStyleIfAny(style(Color.RED, 3, SaveOptions.HtmlBorderLineType.Dotted));
            border.setBottomStyleIfAny(style(Color.BLACK, 10, SaveOptions.HtmlBorderLineType.Dashed));
            border.setLeftStyleIfAny(style(new Color(0, 128, 0, 128), 3, SaveOptions.HtmlBorderLineType.Double));
            options.setPageBorderIfAny(border);
            Path html = dir.resolve("mixed.html"); doc.save(html.toString(), options);
            String text = Files.readString(html, StandardCharsets.UTF_8);
            assertTrue(text.contains("margin:20.00px auto;"));
            assertTrue(text.contains("border-top:10.00px solid rgb(0,0,255);"));
            assertTrue(text.contains("border-right:6.00px dotted rgb(255,0,0);"));
            assertTrue(text.contains("border-bottom:20.00px dashed rgb(0,0,0);"));
            assertTrue(text.contains("border-left:6.00px double rgba(0,128,0,0.502);"));
            border.setRightStyleIfAny(style(Color.RED, 3, SaveOptions.HtmlBorderLineType.None));
            border.setLeftStyleIfAny(null);
            options.setHtmlMarkupGenerationMode(HtmlSaveOptions.HtmlMarkupGenerationModes.WriteOnlyBodyContent);
            doc.save(html.toString(), options);
            text = Files.readString(html, StandardCharsets.UTF_8);
            assertFalse(text.contains("<html"));
            assertTrue(text.contains("border-right:none;"));
            assertFalse(text.contains("border-left:"));
        }
    }

    @Test void splitPagesKeepPaperBordersAndNullMeansNone() throws Exception {
        try (Document doc = new Document()) {
            doc.getPages().add(); doc.getPages().add();
            HtmlSaveOptions options = new HtmlSaveOptions(); options.setRasterizeVectorGraphics(false);
            options.setSplitIntoPages(true);
            options.setPageBorderIfAny(new SaveOptions.BorderInfo(style(Color.RED, 1, SaveOptions.HtmlBorderLineType.Solid)));
            doc.save(dir.resolve("split.html").toString(), options);
            for (int i = 1; i <= 2; i++) {
                String page = Files.readString(dir.resolve("split" + i + ".html"), StandardCharsets.UTF_8);
                assertTrue(page.contains("border-top:1.00px solid rgb(255,0,0);"));
                assertTrue(page.contains("border-left:1.00px solid rgb(255,0,0);"));
            }
            options.setPageBorderIfAny(null);
            doc.save(dir.resolve("none.html").toString(), options);
            assertFalse(Files.readString(dir.resolve("none1.html")).contains("border-top:"));
        }
    }

    private SaveOptions.BorderPartStyle style(Color color, int width, SaveOptions.HtmlBorderLineType type) {
        SaveOptions.BorderPartStyle s = new SaveOptions.BorderPartStyle();
        s.setColor(color); s.setWidthInPoints(width); s.setLineType(type); return s;
    }
}
