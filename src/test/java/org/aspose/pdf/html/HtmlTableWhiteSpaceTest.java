package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.sdm.Table;
import org.aspose.pdf.sdm.html.HtmlSdmReader;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Tests no-wrap table cell sizing and the author cascade. */
class HtmlTableWhiteSpaceTest {
    @Test void inlineNowrapKeepsTheLabelAndValueOnOneLineAfterReopen() throws Exception {
        check("", "style='width:1%;white-space:nowrap'", true);
    }

    @Test void stylesheetImportantWinsAndNormalCanOverrideTheHtmlAttribute() throws Exception {
        check("td{white-space:nowrap!important}", "style='width:1%;white-space:normal'", true);
        check("td{white-space:normal}", "nowrap style='width:1%'", false);
    }

    @Test void cascadeUsesSelectorsSpecificityAndIgnoresInvalidValues() throws Exception {
        check("td{white-space:normal} .label{white-space:nowrap} td{white-space:bogus}",
                "class='label' style='width:1%'", true);
        check(".other{white-space:nowrap}", "style='width:1%'", false);
    }

    private static void check(String css, String attributes, boolean nowrap) throws Exception {
        String html = "<style>" + css + "</style><table width='70%'>"
                + "<tr><td style='width:30%'> </td><td colspan='2'>"
                + "A long introduction that shares two columns and provides enough text to wrap naturally."
                + "</td></tr><tr><td> </td><td " + attributes
                + ">Filing Date:</td><td>VALUE</td></tr></table>";
        Table table = (Table) new HtmlSdmReader().read(html, null, null).getChildren().get(0);
        assertEquals(nowrap, Boolean.TRUE.equals(table.getRows().get(1).getCells().get(1)
                .getAttributes().get("nowrap")), "cascade for the target cell");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), new HtmlLoadOptions())) {
            doc.save(bytes);
        }
        try (Document doc = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            absorber.visit(doc.getPages().get(1));
            TextFragment label = null, value = null;
            for (TextFragment fragment : absorber.getTextFragments()) {
                if ("Filing Date:".equals(fragment.getText())) label = fragment;
                if ("VALUE".equals(fragment.getText())) value = fragment;
            }
            if (nowrap) {
                assertNotNull(label, "the label must stay on one line");
                assertNotNull(value);
                assertEquals(label.getPosition().getYIndent(), value.getPosition().getYIndent(), 0.1);
                assertTrue(value.getPosition().getXIndent() > label.getPosition().getXIndent());
            }
        }
    }
}
