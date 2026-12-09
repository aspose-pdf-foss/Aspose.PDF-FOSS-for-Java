package org.aspose.pdf;

import org.aspose.pdf.annotations.LinkAnnotation;
import org.aspose.pdf.annotations.TextAnnotation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnnotationSelectorTest {
    @Test
    void selectsAllOrOnlyTheRequestedType() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            Rectangle bounds = new Rectangle(10, 10, 30, 30);
            page.getAnnotations().add(new LinkAnnotation(page, bounds));
            page.getAnnotations().add(new TextAnnotation(page, bounds));
            AnnotationSelector all = new AnnotationSelector();
            page.accept(all);
            assertEquals(2, all.getSelected().size());
            AnnotationSelector links = new AnnotationSelector(new LinkAnnotation(page, bounds));
            page.accept(links);
            assertEquals(1, links.getSelected().size());
            assertInstanceOf(LinkAnnotation.class, links.getSelected().get(0));
            Page other = document.getPages().add();
            other.getAnnotations().add(new LinkAnnotation(other, bounds));
            AnnotationSelector documentLinks = new AnnotationSelector(new LinkAnnotation(page, bounds));
            document.getPages().accept(documentLinks);
            assertEquals(2, documentLinks.getSelected().size());
        }
    }
}
