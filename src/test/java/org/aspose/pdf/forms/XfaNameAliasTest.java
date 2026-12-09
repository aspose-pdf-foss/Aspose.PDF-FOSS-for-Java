package org.aspose.pdf.forms;

import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.engine.pdfobjects.PdfString;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** XFA aliases may omit anonymous layout containers only when unambiguous. */
class XfaNameAliasTest {
    @Test void abbreviatedNameResolvesUniqueFieldButRejectsAmbiguousName() {
        PdfDictionary dictionary = new PdfDictionary();
        PdfArray fields = new PdfArray();
        fields.add(field("form1[0].#subform[0].unique[0]"));
        fields.add(field("form1[0].#subform[0].repeated[0]"));
        fields.add(field("form1[0].#subform[1].repeated[0]"));
        dictionary.set("Fields", fields);
        dictionary.set("XFA", new PdfStream(new byte[0]));
        Form form = new Form(dictionary, null, null);
        assertNotNull(form.get("form1[0].unique[0]"));
        assertNull(form.get("form1[0].repeated[0]"));
        assertNotNull(form.get("form1[0].#subform[1].repeated[0]"));
    }

    private PdfDictionary field(String name) {
        PdfDictionary field = new PdfDictionary();
        field.set("FT", PdfName.of("Tx")); field.set("T", new PdfString(name));
        return field;
    }
}
