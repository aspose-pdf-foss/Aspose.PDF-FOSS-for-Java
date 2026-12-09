package org.aspose.pdf.tests;

import org.aspose.pdf.Document;
import org.aspose.pdf.Operator;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfFloat;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfString;
import org.aspose.pdf.operators.GlyphPosition;
import org.aspose.pdf.operators.SetGlyphsPositionShowText;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SetGlyphsPositionShowTextTest {
    @Test void originalPairsSurviveSaveAndReopen() throws Exception {
        GlyphPosition[] positions = {new GlyphPosition("ABC", 1.1),
                new GlyphPosition("DEF", 2.2), new GlyphPosition("XYZ")};
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            document.getPages().add().getContents().add(new SetGlyphsPositionShowText(positions));
            document.save(output);
        }
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            SetGlyphsPositionShowText tj = null;
            for (Operator operator : document.getPages().get(1).getContents()) {
                if (operator instanceof SetGlyphsPositionShowText) tj = (SetGlyphsPositionShowText) operator;
            }
            assertNotNull(tj);
            List<GlyphPosition> actual = tj.getGlyphPositions();
            assertEquals(3, actual.size());
            assertEquals("ABC", actual.get(0).getText());
            assertEquals(1.1, actual.get(0).getPosition(), 0.00001);
            assertEquals("DEF", actual.get(1).getText());
            assertEquals(2.2, actual.get(1).getPosition(), 0.00001);
            assertEquals("XYZ", actual.get(2).getText());
            assertFalse(actual.get(2).isUsePosition());
            assertEquals("ABCDEFXYZ", tj.getText());
        }
    }

    @Test void positionsIncludeUnpairedNumbersAndExplicitZero() {
        PdfArray array = new PdfArray();
        array.add(PdfInteger.valueOf(12));
        array.add(new PdfString("a"));
        array.add(PdfInteger.ZERO);
        array.add(new PdfString("b"));
        array.add(new PdfString("c"));
        array.add(new PdfFloat(-2.5));
        array.add(PdfInteger.valueOf(3));
        SetGlyphsPositionShowText tj = new SetGlyphsPositionShowText(Collections.singletonList(array));
        List<GlyphPosition> p = tj.getGlyphPositions();
        assertEquals(5, p.size());
        assertFalse(p.get(0).isText());
        assertEquals(12, p.get(0).getPosition());
        assertEquals("a", p.get(1).getText());
        assertTrue(p.get(1).isUsePosition());
        assertEquals(0, p.get(1).getPosition());
        assertEquals("b", p.get(2).getText());
        assertFalse(p.get(2).isUsePosition());
        assertEquals("c", p.get(3).getText());
        assertEquals(-2.5, p.get(3).getPosition());
        assertFalse(p.get(4).isText());
        assertEquals(3, p.get(4).getPosition());
        assertEquals("abc", tj.getText());
        assertThrows(UnsupportedOperationException.class, () -> p.clear());
    }

    @Test void emptyAndInvalidArrays() {
        SetGlyphsPositionShowText empty = new SetGlyphsPositionShowText(new GlyphPosition[0]);
        assertTrue(empty.getGlyphPositions().isEmpty());
        assertEquals("", empty.getText());
        SetGlyphsPositionShowText zero = new SetGlyphsPositionShowText(
                new GlyphPosition[]{new GlyphPosition("a", 0)});
        assertEquals(2, zero.getArray().size());
        assertTrue(zero.getGlyphPositions().get(0).isUsePosition());
        PdfArray invalid = new PdfArray();
        invalid.add(PdfName.of("bad"));
        assertThrows(IllegalStateException.class, () ->
                new SetGlyphsPositionShowText(Collections.singletonList(invalid)).getGlyphPositions());
    }

    @Test void textShowingBytesAreNotDecodedAsPdfDocumentStrings() throws Exception {
        String codes = new String(new char[]{0xfe, 0xff, 0, 0x41, 0x80, 0xff});
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            document.getPages().add().getContents().add(new SetGlyphsPositionShowText(
                    new GlyphPosition[]{new GlyphPosition(codes, -10)}));
            document.save(output);
        }
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            for (Operator operator : document.getPages().get(1).getContents()) {
                if (operator instanceof SetGlyphsPositionShowText) {
                    SetGlyphsPositionShowText tj = (SetGlyphsPositionShowText) operator;
                    assertEquals(codes, tj.getGlyphPositions().get(0).getText());
                    assertEquals(codes, tj.getText());
                    return;
                }
            }
            fail("TJ operator not found");
        }
    }
}
