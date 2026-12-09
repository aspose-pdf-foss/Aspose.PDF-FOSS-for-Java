package org.aspose.pdf.facades;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.forms.CheckboxField;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormFdfCheckboxTest {
    @Test
    void noStringClearsOrdinaryCheckboxButPreservesMatchingExportState() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            CheckboxField ordinary = new CheckboxField(page, new Rectangle(10, 10, 30, 30));
            ordinary.setPartialName("ordinary");
            ordinary.setChecked(true);
            document.getForm().add(ordinary, 1);
            CheckboxField custom = new CheckboxField(page, new Rectangle(40, 10, 60, 30));
            custom.setPartialName("custom");
            custom.setExportValue("No");
            document.getForm().add(custom, 1);
            CheckboxField named = new CheckboxField(page, new Rectangle(70, 10, 90, 30));
            named.setPartialName("named");
            document.getForm().add(named, 1);

            String fdf = "%FDF-1.2\n1 0 obj\n<< /FDF << /Fields ["
                    + " << /T (ordinary) /V (No) >> << /T (custom) /V (No) >>"
                    + " << /T (named) /V /No >> ] >> >>\nendobj\n"
                    + "trailer\n<< /Root 1 0 R >>\n%%EOF\n";
            new Form(document).importFdf(new ByteArrayInputStream(fdf.getBytes(StandardCharsets.US_ASCII)));

            assertFalse(ordinary.isChecked());
            assertTrue(custom.isChecked());
            assertTrue(named.isChecked());
        }
    }
}
