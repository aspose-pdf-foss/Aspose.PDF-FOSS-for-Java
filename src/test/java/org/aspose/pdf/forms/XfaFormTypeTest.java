package org.aspose.pdf.forms;

import org.aspose.pdf.Document;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBoolean;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfString;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks the form-type classification of standard, hybrid and dynamic XFA forms. */
class XfaFormTypeTest {
    @Test void standardFormHasNoXfa() {
        assertEquals(Form.FormType.Standard, new Form(new PdfDictionary(), null, null).getType());
    }

    @Test void hybridFormWithFieldsIsStatic() {
        PdfDictionary acro = xfaDictionary();
        PdfArray fields = new PdfArray(); fields.add(new PdfDictionary()); acro.set("Fields", fields);
        assertEquals(Form.FormType.Static, new Form(acro, null, null).getType());
    }

    @Test void needsRenderingMarksDynamicXfa() throws Exception {
        try (Document doc = new Document()) {
            doc.getCatalog().set("NeedsRendering", PdfBoolean.valueOf(true));
            assertEquals(Form.FormType.Dynamic, new Form(xfaDictionary(), doc, null).getType());
        }
    }

    @Test void ambiguousXfaRemainsGeneric() {
        assertEquals(Form.FormType.XFA, new Form(xfaDictionary(), null, null).getType());
    }

    private static PdfDictionary xfaDictionary() {
        PdfDictionary acro = new PdfDictionary(); acro.set("XFA", new PdfString("xfa")); return acro;
    }
}
