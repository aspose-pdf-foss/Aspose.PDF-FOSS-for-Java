package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OutlineDeleteSelfTest {
    @Test
    void deletesTheSelectedItemAndKeepsItsSiblings() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            document.getPages().add();
            OutlineCollection root = document.getOutlines();
            OutlineItemCollection chapter = new OutlineItemCollection(root);
            chapter.setTitle("chapter");
            OutlineItemCollection first = new OutlineItemCollection(root);
            first.setTitle("first");
            OutlineItemCollection second = new OutlineItemCollection(root);
            second.setTitle("second");
            chapter.add(first);
            chapter.add(second);
            root.add(chapter);
            OutlineItemCollection other = new OutlineItemCollection(root);
            other.setTitle("other");
            root.add(other);
            first.delete();
            assertEquals(1, chapter.getCount());
            assertEquals("second", chapter.get(1).getTitle());
            chapter.delete();
            assertEquals(1, root.getCount());
            assertEquals("other", root.get(1).getTitle());
            document.save(output);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals(1, reopened.getOutlines().getCount());
            assertEquals("other", reopened.getOutlines().get(1).getTitle());
        }
    }
}
