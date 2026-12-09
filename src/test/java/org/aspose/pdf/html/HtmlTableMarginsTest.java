package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlTableMarginsTest {
    @Test void bottomMarginSeparatesFollowingTablesAndCanAffectPagination() throws Exception {
        assertEquals(15, secondY(0) - secondY(20), .1);
        assertEquals(1, pageCount(0));
        assertTrue(pageCount(20) > 1);
    }

    @Test void importantShorthandWinsOverLaterNormalLonghand() throws Exception {
        String markup = html(0, 2).replace("table{margin-bottom:0px}",
                "table{margin:0 0 20px!important} table{margin-bottom:0}");
        assertEquals(secondY(20), secondYFromHtml(markup), .1);
    }

    private static double secondY(int px) throws Exception {
        return secondYFromHtml(html(px, 2));
    }

    private static double secondYFromHtml(String html) throws Exception {
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options());
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.save(out);
            try (Document reopened = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                TextFragmentAbsorber found = new TextFragmentAbsorber("Item01");
                found.visit(reopened.getPages().get(1));
                assertEquals(1, found.getTextFragments().size());
                return found.getTextFragments().get(1).getPosition().getYIndent();
            }
        }
    }

    private static int pageCount(int px) throws Exception {
        try (Document doc = new Document(new ByteArrayInputStream(html(px, 16).getBytes(StandardCharsets.UTF_8)), options())) {
            return doc.getPages().size();
        }
    }

    private static String html(int px, int count) {
        StringBuilder result = new StringBuilder("<style>table{margin-bottom:").append(px).append("px}</style>");
        for (int i = 0; i < count; i++) result.append("<table><tr><td style='height:50px'>Item")
                .append(String.format("%02d", i)).append("</td></tr></table>");
        return result.toString();
    }

    private static HtmlLoadOptions options() {
        HtmlLoadOptions options = new HtmlLoadOptions(); options.getPageInfo().setWidth(595);
        options.getPageInfo().setHeight(842);
        options.getPageInfo().getMargin().setLeft(72); options.getPageInfo().getMargin().setRight(72);
        options.getPageInfo().getMargin().setTop(72); options.getPageInfo().getMargin().setBottom(72);
        return options;
    }
}
