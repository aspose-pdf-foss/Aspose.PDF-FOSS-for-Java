package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.text.FontRepository;
import org.aspose.pdf.text.Position;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextBuilder;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DocumentPageImporterSnapshotTest {
    @Test
    void repeatedImportSnapshotsContentAndNewFontResources() throws Exception {
        byte[] sourceBytes;
        try (Document seed = new Document(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            append(seed.getPages().add(), "BASE", "Helvetica", 750);
            seed.save(bytes);
            sourceBytes = bytes.toByteArray();
        }
        byte[] importedBytes;
        try (Document source = new Document(new ByteArrayInputStream(sourceBytes));
                Document target = new Document(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            Page sourcePage = source.getPages().get(1);
            append(sourcePage, "FIRST", "Helvetica", 700);
            target.getPages().add(sourcePage);
            append(sourcePage, "SECOND", "Courier", 650);
            target.getPages().add(sourcePage);
            target.save(bytes);
            importedBytes = bytes.toByteArray();
        }
        try (Document imported = new Document(new ByteArrayInputStream(importedBytes))) {
            TextAbsorber first = new TextAbsorber();
            imported.getPages().get(1).accept(first);
            assertTrue(first.getText().contains("FIRST"));
            assertFalse(first.getText().contains("SECOND"));
            TextFragmentAbsorber second = new TextFragmentAbsorber("SECOND");
            imported.getPages().get(2).accept(second);
            assertEquals(1, second.getTextFragments().size());
            assertEquals("Courier", second.getTextFragments().get(1).getTextState().getFont().getName());
        }
    }

    private static void append(Page page, String text, String font, double y) throws Exception {
        TextFragment fragment = new TextFragment(text);
        fragment.setPosition(new Position(100, y));
        fragment.getTextState().setFont(FontRepository.findFont(font));
        new TextBuilder(page).appendText(fragment);
    }
}
