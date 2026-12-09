package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.aspose.pdf.Document;
import org.aspose.pdf.Operator;
import org.aspose.pdf.Page;
import org.aspose.pdf.operators.ConcatenateMatrix;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PdfFileEditorTryResizeContentsTest {
    @Test
    void automaticMarginsAndContentShareAvailableSpace() throws Exception {
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.setPageSize(300, 600);
            page.getParagraphs().add(new TextFragment("Test"));
            document.save(input);
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertTrue(new PdfFileEditor().tryResizeContents(new ByteArrayInputStream(input.toByteArray()), output,
                null, new PdfFileEditor.ContentsResizeParameters()));
        try (Document result = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            boolean found = false;
            for (Operator operator : result.getPages().get(1).getContents()) {
                if (operator instanceof ConcatenateMatrix) {
                    org.aspose.pdf.Matrix matrix = ((ConcatenateMatrix) operator).getMatrix();
                    assertEquals(1.0 / 3, matrix.getA(), 0.001);
                    assertEquals(1.0 / 3, matrix.getD(), 0.001);
                    assertEquals(100, matrix.getE(), 0.01);
                    assertEquals(200, matrix.getF(), 0.01);
                    found = true;
                }
            }
            assertTrue(found);
        }
    }
    @Test
    void parameterOverloadsResizeStreamsAndFiles(@TempDir Path temp) throws Exception {
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.setPageSize(300, 400);
            page.getParagraphs().add(new TextFragment("Test"));
            document.save(input);
        }
        PdfFileEditor.ContentsResizeValue margin = PdfFileEditor.ContentsResizeValue.percents(10);
        PdfFileEditor.ContentsResizeParameters parameters = new PdfFileEditor.ContentsResizeParameters(
                margin, null, margin, margin, null, margin);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PdfFileEditor editor = new PdfFileEditor();
        assertTrue(editor.tryResizeContents(new ByteArrayInputStream(input.toByteArray()), output, null, parameters));
        assertScaledToEightyPercent(output.toByteArray());

        Path source = temp.resolve("source.pdf"), destination = temp.resolve("destination.pdf");
        Files.write(source, input.toByteArray());
        assertTrue(editor.tryResizeContents(source.toString(), destination.toString(), new int[] {1}, parameters));
        assertScaledToEightyPercent(Files.readAllBytes(destination));
    }

    private void assertScaledToEightyPercent(byte[] bytes) throws Exception {
        try (Document document = new Document(new ByteArrayInputStream(bytes))) {
            boolean scaled = false;
            for (Operator operator : document.getPages().get(1).getContents()) {
                if (operator instanceof ConcatenateMatrix) {
                    org.aspose.pdf.Matrix matrix = ((ConcatenateMatrix) operator).getMatrix();
                    scaled |= Math.abs(matrix.getA() - 0.8) < 0.001 && Math.abs(matrix.getD() - 0.8) < 0.001;
                }
            }
            assertTrue(scaled, "Expected the specified 10% margins to scale content to 80%");
        }
    }
    @Test
    void resizesSelectedContentWithoutChangingPageDimensions() throws Exception {
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            for (int i = 0; i < 2; i++) {
                Page page = document.getPages().add();
                page.setPageSize(300, 400);
                page.getParagraphs().add(new TextFragment("Page " + i));
            }
            document.save(input);
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PdfFileEditor editor = new PdfFileEditor();
        assertTrue(editor.tryResizeContents(new ByteArrayInputStream(input.toByteArray()), output,
                new int[] {1}, 100, 100));
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            Page first = document.getPages().get(1);
            assertEquals(300, first.getRect().getWidth(), 0.01);
            assertEquals(400, first.getRect().getHeight(), 0.01);
            boolean scaled = false;
            for (Operator operator : first.getContents()) {
                if (operator instanceof ConcatenateMatrix) {
                    org.aspose.pdf.Matrix matrix = ((ConcatenateMatrix) operator).getMatrix();
                    if (Math.abs(matrix.getA() - 1.0 / 3) < 0.001 && Math.abs(matrix.getD() - 0.25) < 0.001) {
                        assertEquals(100, matrix.getE(), 0.01);
                        assertEquals(150, matrix.getF(), 0.01);
                        scaled = true;
                    }
                }
            }
            assertTrue(scaled, "First page must contain the requested scaling matrix");
            for (Operator operator : document.getPages().get(2).getContents()) {
                assertFalse(operator instanceof ConcatenateMatrix, "Unselected page should not be resized");
            }
        }
    }
}
