package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** display:none omits hidden text and controls while retaining visible siblings. */
class HtmlDisplayNoneTest {
    @Test void hiddenSubtreesAndTableRowsStayAbsentAfterSave() throws Exception {
        String html = "<html><head><style>.off{display:none}.hoverOnly:hover{display:none}"
                + ".force{display:none!important}.later{display:none}.later{display:block}</style></head><body>"
                + "<p>VisibleStart <span class='off'>HiddenInline</span> VisibleEnd</p>"
                + "<div class='off'><p>HiddenBlock</p><input name='hiddenControl' value='secret'/></div>"
                + "<input name='hiddenDirect' style='display:none' value='hidden'/>"
                + "<p class='hoverOnly'>VisibleWithoutHover</p>"
                + "<p class='later'>VisibleAfterCascade</p>"
                + "<p class='force' style='display:block'>HiddenImportant</p>"
                + "<p style='display:none!important'>HiddenInlineImportant</p>"
                + "<table><tr class='off'><td>HiddenRow</td></tr>"
                + "<tr><td>VisibleCell</td><td style='display:none'>HiddenCell</td></tr></table>"
                + "<ul><li class='off'>HiddenItem</li><li>VisibleItem</li></ul></body></html>";
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
                new HtmlLoadOptions())) {
            assertVisibleOnly(doc);
            doc.save(saved);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            assertVisibleOnly(reopened);
        }
    }

    private static void assertVisibleOnly(Document doc) throws Exception {
        TextFragmentAbsorber absorber = new TextFragmentAbsorber();
        for (int page = 1; page <= doc.getPages().size(); page++) absorber.visit(doc.getPages().get(page));
        StringBuilder text = new StringBuilder();
        for (TextFragment fragment : absorber.getTextFragments()) text.append(fragment.getText()).append(' ');
        assertTrue(text.toString().contains("VisibleStart"));
        assertTrue(text.toString().contains("VisibleEnd"));
        assertTrue(text.toString().contains("VisibleCell"));
        assertTrue(text.toString().contains("VisibleItem"));
        assertTrue(text.toString().contains("VisibleWithoutHover"));
        assertTrue(text.toString().contains("VisibleAfterCascade"));
        assertFalse(text.toString().contains("Hidden"));
        assertEquals(0, doc.getForm().getFields().length);
    }
}
