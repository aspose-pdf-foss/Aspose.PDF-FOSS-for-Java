package org.aspose.pdf.facades;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.text.*;
import org.junit.jupiter.api.Test;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import static org.junit.jupiter.api.Assertions.*;

class PdfContentEditorReplaceLayoutTest {
    @Test
    void replaceOptionsReachAbsorberAndWrapText() throws Exception {
        byte[] source;
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextFragment fragment = new TextFragment("placeholder");
            fragment.setPosition(new Position(500, 700));
            new TextBuilder(page).appendText(fragment);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out); source = out.toByteArray();
        }
        PdfContentEditor editor = new PdfContentEditor();
        assertTrue(editor.bindPdf(new ByteArrayInputStream(source)));
        editor.setTextReplaceOptions(new TextReplaceOptions(TextReplaceOptions.ReplaceAdjustment.WholeWordsHyphenation));
        assertTrue(editor.replaceText("placeholder", "replacement text that needs several lines"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(editor.save(out));
        editor.close();
        try (Document document = new Document(new ByteArrayInputStream(out.toByteArray()))) {
            Page page = document.getPages().get(1);
            TextFragmentAbsorber all = new TextFragmentAbsorber();
            page.accept(all);
            assertTrue(all.getTextFragments().size() > 1, "Expected wrapped lines");
            for (TextFragment f : all.getTextFragments()) {
                assertFalse(f.getText().contains("placeholder"));
                assertTrue(f.getRectangle().getURX() <= page.getRect().getURX());
            }
        }
    }
}
