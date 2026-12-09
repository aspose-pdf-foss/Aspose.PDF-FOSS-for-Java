package org.aspose.pdf;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.drawing.Graph;
import org.aspose.pdf.operators.Re;
import org.aspose.pdf.operators.SetDash;
import org.aspose.pdf.operators.CurveTo;
import org.aspose.pdf.operators.FillStroke;
import org.aspose.pdf.operators.GS;
import org.junit.jupiter.api.Test;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.aspose.pdf.engine.layout.ContentStreamBuilder;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

class GraphParagraphLayoutTest {
    @Test
    void graphBorderWritesAllFourSides() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Graph graph = new Graph(100, 100);
            graph.setBorder(new BorderInfo(BorderSide.All, Color.getBlack()));
            document.getPages().add().getParagraphs().add(graph);
            document.save(output);
        }
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            int sides = 0;
            for (Operator operator : document.getPages().get(1).getContents()) {
                if (operator instanceof Re) sides++;
            }
            assertEquals(4, sides);
        }
    }
    @Test
    void translucentGraphWritesAndUsesAnAlphaResource() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Graph graph = new Graph(100, 100);
            org.aspose.pdf.drawing.Rectangle rect = new org.aspose.pdf.drawing.Rectangle(0, 0, 50, 50);
            rect.getGraphInfo().setFillColor(Color.fromArgb(128, 40, 50, 60));
            graph.getShapes().add(rect);
            document.getPages().add().getParagraphs().add(graph);
            document.save(output);
        }
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            Page page = document.getPages().get(1);
            boolean found = false;
            for (Operator operator : page.getContents()) {
                if (operator instanceof GS) {
                    org.aspose.pdf.engine.pdfobjects.PdfDictionary state =
                            page.getResources().getExtGState().getDictionary(((GS) operator).getDictName());
                    assertEquals(128f / 255, state.getFloat("ca", -1), 0.001f);
                    assertEquals(1f, state.getFloat("CA", -1), 0.001f);
                    found = true;
                }
            }
            assertTrue(found, "The page must use its opacity graphics state");
        }
    }
    @Test
    void fillAndStrokeOpacityAreIndependent() {
        ContentStreamBuilder builder = new ContentStreamBuilder();
        String state = builder.registerAlphaGState(0.5, 1.0);
        assertEquals(state, builder.registerAlphaGState(0.5, 1.0));
        assertEquals(0.5f, builder.getExtGStateDicts().get(state).getFloat("ca", -1), 0.001f);
        assertEquals(1.0f, builder.getExtGStateDicts().get(state).getFloat("CA", -1), 0.001f);
    }
    @Test
    void stationaryGraphTitleDoesNotMoveFollowingParagraph() throws Exception {
        assertEquals(followingTextY(false), followingTextY(true), 0.01);
    }

    private double followingTextY(boolean withGraph) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            if (withGraph) {
                Graph graph = new Graph(100, 100);
                graph.setChangePosition(false);
                graph.setTitle(new TextFragment("caption"));
                page.getParagraphs().add(graph);
            }
            page.getParagraphs().add(new TextFragment("following"));
            document.save(output);
        }
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber("following");
            document.getPages().get(1).accept(absorber);
            return absorber.getTextFragments().get(1).getPosition().getYIndent();
        }
    }
    @Test
    void graphTitleIsWrittenAsText() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Graph graph = new Graph(100, 100);
            TextFragment title = new TextFragment("Test by Sandeep");
            graph.setTitle(title);
            assertTrue(graph.getTitle() == title);
            document.getPages().add().getParagraphs().add(graph);
            document.save(output);
        }
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            TextAbsorber absorber = new TextAbsorber();
            document.getPages().get(1).accept(absorber);
            assertTrue(absorber.getText().contains("Test by Sandeep"));
        }
    }
    @Test
    void emitsRoundedCornersAndFillsTheClosedPath() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Graph graph = new Graph(100, 400);
            org.aspose.pdf.drawing.Rectangle rect = new org.aspose.pdf.drawing.Rectangle(10, 100, 200, 100);
            rect.setRoundedCornerRadius(10);
            rect.getGraphInfo().setFillColor(Color.getBlue());
            graph.getShapes().add(rect);
            document.getPages().add().getParagraphs().add(graph);
            document.save(output);
        }
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            int curves = 0;
            boolean filled = false;
            for (Operator operator : document.getPages().get(1).getContents()) {
                if (operator instanceof CurveTo) curves++;
                filled |= operator instanceof FillStroke;
            }
            assertTrue(curves == 4, "Each corner must have a cubic curve");
            assertTrue(filled, "The rounded shape must be filled");
        }
    }
    @Test
    void rendersDashedRectangleIntoPageContents() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Graph graph = new Graph(100, 400);
            org.aspose.pdf.drawing.Rectangle rect = new org.aspose.pdf.drawing.Rectangle(10, 100, 200, 100);
            rect.getGraphInfo().setDashArray(new float[]{3});
            rect.getGraphInfo().setDashPhase(1);
            graph.getShapes().add(rect);
            document.getPages().add().getParagraphs().add(graph);
            document.save(output);
        }
        try (Document document = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            boolean rectangle = false;
            boolean dash = false;
            for (Operator operator : document.getPages().get(1).getContents()) {
                rectangle |= operator instanceof Re;
                dash |= operator instanceof SetDash;
            }
            assertTrue(rectangle, "Rectangle geometry should be emitted");
            assertTrue(dash, "Dash pattern should be emitted");
        }
    }
}
