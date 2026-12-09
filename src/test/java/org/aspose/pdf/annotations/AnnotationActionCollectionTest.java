package org.aspose.pdf.annotations;

import org.aspose.pdf.Document;
import org.aspose.pdf.JavaScriptAction;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.forms.ButtonField;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class AnnotationActionCollectionTest {
    @Test
    void addedPrimaryActionsSurviveSaveAndRemainOrdered() throws Exception {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            PolygonAnnotation polygon = new PolygonAnnotation(page, new Rectangle(0, 0, 40, 40),
                    new org.aspose.pdf.Point[] {new org.aspose.pdf.Point(0, 0),
                            new org.aspose.pdf.Point(20, 40), new org.aspose.pdf.Point(40, 0)});
            polygon.getActions().add(new JavaScriptAction("first()"));
            polygon.getActions().add(new JavaScriptAction("second()"));
            page.getAnnotations().add(polygon);
            document.save(data);
        }
        try (Document document = new Document(new ByteArrayInputStream(data.toByteArray()))) {
            Annotation annotation = document.getPages().get(1).getAnnotations().get(1);
            AnnotationActionCollection actions = annotation.getActions();
            assertEquals(2, actions.size());
            assertEquals("first()", ((JavaScriptAction) actions.get(0)).getScript());
            assertEquals("second()", ((JavaScriptAction) actions.get(1)).getScript());
            assertEquals(2, annotation.getActions().size());
        }
    }

    @Test
    void addPreservesExistingNextArray() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            PolygonAnnotation polygon = new PolygonAnnotation(page, new Rectangle(0, 0, 40, 40),
                    new org.aspose.pdf.Point[] {new org.aspose.pdf.Point(0, 0),
                            new org.aspose.pdf.Point(20, 40), new org.aspose.pdf.Point(40, 0)});
            JavaScriptAction first = new JavaScriptAction("first()");
            org.aspose.pdf.engine.pdfobjects.PdfArray next = new org.aspose.pdf.engine.pdfobjects.PdfArray();
            next.add(new JavaScriptAction("second()").getPdfDictionary());
            first.getPdfDictionary().set(org.aspose.pdf.engine.pdfobjects.PdfName.of("Next"), next);
            polygon.getPdfDictionary().set(org.aspose.pdf.engine.pdfobjects.PdfName.of("A"), first.getPdfDictionary());
            polygon.getActions().add(new JavaScriptAction("third()"));
            AnnotationActionCollection actions = polygon.getActions();
            assertEquals(3, actions.size());
            assertEquals("first()", ((JavaScriptAction) actions.get(0)).getScript());
            assertEquals("second()", ((JavaScriptAction) actions.get(1)).getScript());
            assertEquals("third()", ((JavaScriptAction) actions.get(2)).getScript());
        }
    }

    @Test
    void fieldActionsSurviveSaveAndOneCanBeRemoved() throws Exception {
        ByteArrayOutputStream first = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            ButtonField field = new ButtonField(page, new Rectangle(20, 20, 120, 60));
            field.setPartialName("button");
            field.getActions().setOnEnter(new JavaScriptAction("enter()"));
            field.getActions().setOnExit(new JavaScriptAction("exit()"));
            field.getActions().setOnPressMouseBtn(new JavaScriptAction("press()"));
            document.getForm().add(field);
            document.save(first);
        }
        ByteArrayOutputStream second = new ByteArrayOutputStream();
        try (Document document = new Document(new ByteArrayInputStream(first.toByteArray()))) {
            ButtonField field = (ButtonField) document.getForm().get("button");
            assertEquals("enter()", ((JavaScriptAction) field.getActions().getOnEnter()).getScript());
            assertEquals("exit()", ((JavaScriptAction) field.getActions().getOnExit()).getScript());
            assertEquals("press()", ((JavaScriptAction) field.getActions().getOnPressMouseBtn()).getScript());
            field.getActions().setOnEnter(null);
            document.save(second);
        }
        try (Document document = new Document(new ByteArrayInputStream(second.toByteArray()))) {
            ButtonField field = (ButtonField) document.getForm().get("button");
            assertNull(field.getActions().getOnEnter());
            assertEquals("exit()", ((JavaScriptAction) field.getActions().getOnExit()).getScript());
            assertEquals("press()", ((JavaScriptAction) field.getActions().getOnPressMouseBtn()).getScript());
        }
    }
}
