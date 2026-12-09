package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlFloatPaginationTest {
    @Test void oversizedFloatRowDoesNotPaintTextOutsidePages() throws Exception {
        StringBuilder html = new StringBuilder("<style>.left{float:left;width:30%}.right{float:left;width:70%}</style>"
                + "<div><div class='left'><p>Sidebar</p></div><div class='right'>");
        for (int i = 0; i < 45; i++) html.append("<p>Item").append(String.format("%03d", i)).append("</p>");
        html.append("</div></div><p>Following</p>");
        HtmlLoadOptions options = new HtmlLoadOptions(); options.getPageInfo().setWidth(300);
        options.getPageInfo().setHeight(200); options.getPageInfo().getMargin().setTop(10);
        options.getPageInfo().getMargin().setBottom(10); options.getPageInfo().getMargin().setLeft(10);
        options.getPageInfo().getMargin().setRight(10);
        byte[] pdf;
        try (Document doc = new Document(new ByteArrayInputStream(html.toString().getBytes(StandardCharsets.UTF_8)), options);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) { doc.save(out); pdf = out.toByteArray(); }
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            assertTrue(doc.getPages().size() > 1);
            StringBuilder all = new StringBuilder();
            for (int i = 1; i <= doc.getPages().size(); i++) {
                TextAbsorber text = new TextAbsorber(); text.visit(doc.getPages().get(i)); all.append(text.getText()).append('\n');
                TextFragmentAbsorber fragments = new TextFragmentAbsorber(); fragments.visit(doc.getPages().get(i));
                for (TextFragment fragment : fragments.getTextFragments()) {
                    double y = fragment.getPosition().getYIndent();
                    assertTrue(y >= 0 && y <= 200, "text must be on the page: " + fragment.getText());
                }
            }
            for (int i = 0; i < 45; i++) {
                String token = "Item" + String.format("%03d", i);
                int first = all.indexOf(token);
                assertTrue(first >= 0, token + " missing");
                assertEquals(-1, all.indexOf(token, first + token.length()), token + " duplicated");
            }
            assertTrue(all.indexOf("Sidebar") < all.indexOf("Item000"));
            assertTrue(all.indexOf("Following") > all.indexOf("Item044"));
        }
    }
}
