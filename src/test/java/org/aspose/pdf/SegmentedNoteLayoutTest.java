package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.text.FontStyles;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextSegment;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SegmentedNoteLayoutTest {
    @Test
    void richFragmentAndSegmentOnlyNoteSurviveRoundTrip() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            TextFragment text = new TextFragment();
            text.getSegments().add(new TextSegment("ordinary "));
            TextSegment bold = new TextSegment("bold");
            bold.getTextState().setFontStyle(FontStyles.Bold);
            text.getSegments().add(bold);
            Note note = new Note(); note.setText("MARKER");
            TextFragment body = new TextFragment();
            body.getSegments().add(new TextSegment("note "));
            body.getSegments().add(new TextSegment("body"));
            note.getParagraphs().add(body); text.setFootNote(note);
            document.getPages().add().getParagraphs().add(text);
            document.save(bytes);
        }
        try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            TextAbsorber absorber = new TextAbsorber(); reopened.getPages().get(1).accept(absorber);
            assertTrue(absorber.getText().contains("MARKER"), absorber.getText());
            assertTrue(absorber.getText().contains("note body"), absorber.getText());
        }
    }
}
