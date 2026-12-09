package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import org.aspose.pdf.Document;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.engine.pdfobjects.PdfString;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FormXfaFillTest {
    @Test
    void fillsExistingXfaDataWithoutCreatingUnknownFields() throws Exception {
        byte[] saved;
        ByteArrayOutputStream initial = new ByteArrayOutputStream();
        try (Document empty = new Document()) {
            empty.getPages().add();
            empty.save(initial);
        }
        try (Document document = new Document(new ByteArrayInputStream(initial.toByteArray()))) {
            PdfArray packets = new PdfArray();
            packets.add(new PdfString("datasets"));
            PdfStream data = new PdfStream();
            data.setDecodedData(("<xfa:datasets xmlns:xfa='http://www.xfa.org/schema/xfa-data/1.0/'>"
                    + "<xfa:data><form1><name>old</name></form1></xfa:data></xfa:datasets>")
                    .getBytes(StandardCharsets.UTF_8));
            packets.add(data);
            document.getForm().getPdfDictionary().set(PdfName.of("XFA"), packets);
            try (Form facade = new Form()) {
                assertTrue(facade.bindPdf(document));
                assertFalse(facade.fillField("form1.missing", "ignored"));
                assertTrue(facade.fillField("form1.name", "updated"));
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                assertTrue(facade.save(out));
                saved = out.toByteArray();
            }
        }
        try (Document reopened = new Document(new ByteArrayInputStream(saved))) {
            assertEquals("updated", reopened.getForm().getXFA().get("form1.name"));
            assertNull(reopened.getForm().getXFA().get("form1.missing"));
        }
    }
}
