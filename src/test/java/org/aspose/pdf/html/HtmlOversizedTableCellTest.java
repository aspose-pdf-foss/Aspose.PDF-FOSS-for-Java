package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlOversizedTableCellTest {
    @Test void nestedSingleCellTablesPreserveAllBlocksAcrossPages() throws Exception {
        StringBuilder html = new StringBuilder("<table><tr><td style='background-color:yellow'>"
                + "<table><tr><td><div>");
        for (int i = 0; i < 45; i++) html.append("<p>Item").append(String.format("%03d", i)).append("</p>");
        html.append("</div></td></tr></table></td></tr></table><p>Following</p>");
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.getPageInfo().setWidth(200); options.getPageInfo().setHeight(200);
        options.getPageInfo().getMargin().setLeft(10); options.getPageInfo().getMargin().setRight(10);
        options.getPageInfo().getMargin().setTop(10); options.getPageInfo().getMargin().setBottom(10);
        byte[] pdf;
        try (Document doc = new Document(new ByteArrayInputStream(html.toString().getBytes(StandardCharsets.UTF_8)), options);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) { doc.save(out); pdf = out.toByteArray(); }
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            assertTrue(doc.getPages().size() > 1);
            StringBuilder all = new StringBuilder();
            for (int i = 1; i <= doc.getPages().size(); i++) {
                TextAbsorber text = new TextAbsorber(); text.visit(doc.getPages().get(i));
                all.append(text.getText()).append('\n');
                ByteArrayOutputStream image = new ByteArrayOutputStream();
                new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                        .process(doc.getPages().get(i), image);
                java.awt.image.BufferedImage pixels = javax.imageio.ImageIO.read(
                        new ByteArrayInputStream(image.toByteArray()));
                assertEquals(0xffff00, pixels.getRGB(11, 20) & 0xffffff, "cell background on page " + i);
            }
            for (int i = 0; i < 45; i++) {
                String token = "Item" + String.format("%03d", i);
                int first = all.indexOf(token);
                assertTrue(first >= 0, token + " missing");
                assertEquals(-1, all.indexOf(token, first + token.length()), token + " duplicated");
            }
            assertTrue(all.indexOf("Following") > all.indexOf("Item044"));
        }
    }
}
