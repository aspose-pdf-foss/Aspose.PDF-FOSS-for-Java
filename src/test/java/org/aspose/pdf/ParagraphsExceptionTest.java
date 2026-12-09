package org.aspose.pdf;

import org.aspose.pdf.exceptions.PdfException;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ParagraphsExceptionTest {
    @Test
    void rejectingNullDoesNotChangeTheCollection() {
        Paragraphs paragraphs = new Paragraphs();
        paragraphs.add(new TextFragment("before"));
        PdfException exception = assertThrows(PdfException.class,
                () -> paragraphs.add((BaseParagraph) null));
        assertTrue(exception.getMessage().contains("paragraph"));
        assertEquals(1, paragraphs.size());
    }
}
