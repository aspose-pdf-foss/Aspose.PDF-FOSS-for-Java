package org.aspose.pdf.forms;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.text.TextAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FormFlattenNeedAppearancesTest {
    @Test
    void documentFlattenBuildsMissingAppearanceBeforeRemovingWidgets() throws Exception {
        checkFlatten(false);
        checkFlatten(true);
    }

    @Test
    void updateAppearancesKeepsExistingNonLatinAppearance() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextBoxField field = new TextBoxField(page, new Rectangle(50, 600, 250, 625));
            field.setPartialName("name");
            field.setValue("مرحبا");
            document.getForm().add(field);
            field.getNormalAppearance().getPdfStream().setDecodedData(
                    "BT /Helv 12 Tf 2 5 Td (preserved) Tj ET"
                            .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            Form.FlattenSettings settings = new Form.FlattenSettings();
            settings.setUpdateAppearances(true);
            document.flatten(settings);
            TextAbsorber absorber = new TextAbsorber();
            page.accept(absorber);
            assertTrue(absorber.getText().contains("preserved"), absorber.getText());
        }
    }

    @Test
    void disablingUpdatePreservesExistingAppearance() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextBoxField field = new TextBoxField(page, new Rectangle(50, 600, 250, 625));
            field.setPartialName("name");
            field.setValue("new value");
            document.getForm().add(field);
            field.getNormalAppearance().getPdfStream().setDecodedData(
                    "BT /Helv 12 Tf 2 5 Td (original) Tj ET"
                            .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            document.getForm().setNeedAppearances(true);
            Form.FlattenSettings settings = new Form.FlattenSettings();
            settings.setUpdateAppearances(false);
            document.flatten(settings);
            TextAbsorber absorber = new TextAbsorber();
            page.accept(absorber);
            assertTrue(absorber.getText().contains("original"), absorber.getText());
        }
    }

    private void checkFlatten(boolean withSettings) throws Exception {
        ByteArrayOutputStream original = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            TextBoxField field = new TextBoxField(page, new Rectangle(50, 600, 250, 625));
            field.setPartialName("recipient");
            field.setValue("Ralf Anacker");
            document.getForm().add(field);
            field.getPdfDictionary().remove(PdfName.of("AP"));
            document.getForm().setNeedAppearances(true);
            document.save(original);
        }
        ByteArrayOutputStream flattened = new ByteArrayOutputStream();
        try (Document document = new Document(new ByteArrayInputStream(original.toByteArray()))) {
            if (withSettings) document.flatten(new Form.FlattenSettings());
            else document.flatten();
            document.save(flattened);
        }
        try (Document document = new Document(new ByteArrayInputStream(flattened.toByteArray()))) {
            TextAbsorber absorber = new TextAbsorber();
            document.getPages().get(1).accept(absorber);
            assertTrue(absorber.getText().contains("Ralf Anacker"), absorber.getText());
            assertEquals(0, document.getForm().size());
            assertNull(document.getPages().get(1).getPdfDictionary().get("Annots"));
        }
    }
}
