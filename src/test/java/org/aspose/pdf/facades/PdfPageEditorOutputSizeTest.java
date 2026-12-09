package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.aspose.pdf.PageSize;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Output page size is a deferred facade setting, applied to selected pages. */
class PdfPageEditorOutputSizeTest {
    @Test void selectedPageSizeAndZoomSurviveSaveAndReopen() throws Exception {
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            doc.getPages().add().getParagraphs().add(new TextFragment("First page"));
            doc.getPages().add().getParagraphs().add(new TextFragment("Second page"));
            doc.getPages().get(2).setCropBox(new Rectangle(0, 0, 200, 300));
            double firstWidth = doc.getPages().get(1).getMediaBox().getWidth();
            PdfPageEditor editor = new PdfPageEditor();
            assertTrue(editor.bindPdf(doc));
            editor.setProcessPages(new int[] {2});
            editor.setZoom(0.5f);
            PageSize target = new PageSize(720, 480);
            editor.setPageSize(target);
            assertSame(target, editor.getPageSize());
            assertEquals(200, doc.getPages().get(2).getCropBox().getWidth(), 0.01,
                    "configuration must not resize the bound document before save");
            assertTrue(editor.save(result));
            try (Document reopened = new Document(new ByteArrayInputStream(result.toByteArray()))) {
                assertEquals(firstWidth, reopened.getPages().get(1).getMediaBox().getWidth(), 0.01);
                assertEquals(720, reopened.getPages().get(2).getMediaBox().getWidth(), 0.01);
                assertEquals(480, reopened.getPages().get(2).getMediaBox().getHeight(), 0.01);
                assertEquals(720, reopened.getPages().get(2).getCropBox().getWidth(), 0.01);
                assertEquals(480, reopened.getPages().get(2).getCropBox().getHeight(), 0.01);
            }
        }
    }

    @Test void nullResetsSettingAndInvalidSizesAreRejected() {
        PdfPageEditor editor = new PdfPageEditor();
        assertNull(editor.getPageSize());
        assertThrows(IllegalArgumentException.class, () -> editor.setPageSize(new PageSize(0, 10)));
        assertThrows(IllegalArgumentException.class, () -> editor.setPageSize(new PageSize(Double.NaN, 10)));
        editor.setPageSize(new PageSize(100, 200));
        editor.setPageSize(null);
        assertNull(editor.getPageSize());
    }

    @Test void changingSelectedPagesAndRepeatedSavePreserveRotationAndEarlierEdits() throws Exception {
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            doc.getPages().add().getParagraphs().add(new TextFragment("First"));
            doc.getPages().add().getParagraphs().add(new TextFragment("Second"));
            doc.getPages().get(2).setRotation(90);
            doc.save(input);
        }
        try (PdfPageEditor editor = new PdfPageEditor()) {
            assertTrue(editor.bindPdf(new ByteArrayInputStream(input.toByteArray())));
            editor.setProcessPages(new int[] {1});
            editor.setPageSize(new PageSize(720, 480));
            editor.setZoom(0.5f);
            assertTrue(editor.save(new ByteArrayOutputStream()));
            editor.setProcessPages(new int[] {2});
            editor.setPageSize(new PageSize(300, 400));
            ByteArrayOutputStream second = new ByteArrayOutputStream();
            assertTrue(editor.save(second));
            ByteArrayOutputStream third = new ByteArrayOutputStream();
            assertTrue(editor.save(third));
            try (Document twice = new Document(new ByteArrayInputStream(second.toByteArray()));
                 Document thrice = new Document(new ByteArrayInputStream(third.toByteArray()))) {
                assertEquals(720, thrice.getPages().get(1).getMediaBox().getWidth(), 0.01);
                assertEquals(480, thrice.getPages().get(1).getMediaBox().getHeight(), 0.01);
                assertEquals(300, thrice.getPages().get(2).getMediaBox().getWidth(), 0.01);
                assertEquals(400, thrice.getPages().get(2).getMediaBox().getHeight(), 0.01);
                assertEquals(90, thrice.getPages().get(2).getRotate());
                assertEquals(400, thrice.getPages().get(2).getPageRect(true).getWidth(), 0.01);
                assertEquals(300, thrice.getPages().get(2).getPageRect(true).getHeight(), 0.01);
                assertEquals(twice.getPages().get(1).getContents().size(),
                        thrice.getPages().get(1).getContents().size(), "zoom must not be applied again");
                assertEquals(twice.getPages().get(2).getContents().size(),
                        thrice.getPages().get(2).getContents().size(), "page-size save is idempotent");
            }
        }
    }
}
