package org.aspose.pdf.facades;

import org.aspose.pdf.Document;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PdfBookmarkEditorTreeTest {
    @Test void cyclicOrInvalidTreeIsRejectedWithoutModifyingTheDocument() throws Exception {
        try (Document doc = new Document(); PdfBookmarkEditor editor = new PdfBookmarkEditor(doc)) {
            doc.getPages().add();
            Bookmark root = new Bookmark();
            root.setTitle("root");
            root.setPageNumber(1);
            Bookmark child = new Bookmark();
            child.setTitle("child");
            root.getChildItems().add(child);
            child.getChildItems().add(root);
            assertFalse(editor.createBookmarks(root));
            assertEquals(0, doc.getOutlines().getCount());
            child.getChildItems().clear();
            child.setPageNumber(99);
            assertFalse(editor.createBookmarks(root));
            assertEquals(0, doc.getOutlines().getCount());
        }
    }
}
