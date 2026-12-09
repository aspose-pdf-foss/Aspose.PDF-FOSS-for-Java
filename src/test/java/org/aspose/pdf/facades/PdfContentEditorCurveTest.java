package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.annotations.PolylineAnnotation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PdfContentEditorCurveTest {
    @Test void writesVerticesAndAppearanceAndRejectsInvalidCoordinates() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (Document doc = new Document(); PdfContentEditor editor = new PdfContentEditor()) {
            doc.getPages().add();
            assertTrue(editor.bindPdf(doc));
            LineInfo line = new LineInfo();
            line.setVerticeCoordinate(new float[] {20, 20, 30, 40, 50, 25});
            line.setLineColor(java.awt.Color.RED);
            line.setLineWidth(3);
            line.setBorderStyle(1);
            line.setLineDashPattern(new int[] {2, 1});
            assertTrue(editor.drawCurve(line, 1, new Rectangle(10, 10, 60, 50), "curve"));
            line.setVerticeCoordinate(new float[] {1, 2, 3});
            assertFalse(editor.drawCurve(line, 1, new Rectangle(10, 10, 60, 50), "bad"));
            assertTrue(editor.save(out));
        }
        try (Document doc = new Document(new ByteArrayInputStream(out.toByteArray()))) {
            var annots = doc.getPages().get(1).getAnnotations();
            assertEquals(1, annots.size());
            PolylineAnnotation curve = assertInstanceOf(PolylineAnnotation.class, annots.get(1));
            assertArrayEquals(new double[] {20, 20, 30, 40, 50, 25}, curve.getVertices(), 0.001);
            assertNotNull(curve.getPdfDictionary().get("AP"));
        }
    }
}
