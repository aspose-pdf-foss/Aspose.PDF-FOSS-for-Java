package org.aspose.pdf.facades;

import org.aspose.pdf.Document;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PdfFileSignatureCertificationTest {
    @Test
    void distinguishesCertificationFromUsageRights() throws Exception {
        try (Document document = new Document(); PdfFileSignature signature = new PdfFileSignature(document)) {
            document.getPages().add();
            assertFalse(signature.isCertified());
            PdfDictionary permissions = new PdfDictionary();
            permissions.set("UR3", new PdfDictionary());
            document.getCatalog().set("Perms", permissions);
            assertFalse(signature.isCertified());
            PdfDictionary certification = new PdfDictionary();
            PdfArray references = new PdfArray();
            PdfDictionary transform = new PdfDictionary();
            transform.set("TransformMethod", PdfName.of("DocMDP"));
            references.add(transform);
            certification.set("Reference", references);
            permissions.set("DocMDP", certification);
            assertTrue(signature.isCertified());
        }
    }
}
