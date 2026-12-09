package org.aspose.pdf.html;

import java.io.ByteArrayOutputStream;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlOutputMode;
import org.aspose.pdf.HtmlSaveOptions;
import org.aspose.pdf.OperatorCollection;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.logicalstructure.StructureElement;
import org.aspose.pdf.operators.BDC;
import org.aspose.pdf.operators.EMC;
import org.aspose.pdf.tagged.TaggedContent;
import org.aspose.pdf.text.Position;
import org.aspose.pdf.text.TextBuilder;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TaggedHtmlPageSelectionTest {
    @Test void selectedPageRetainsNestedTagsWithoutOtherPage() throws Exception {
        try (Document doc = new Document()) {
            Page first = doc.getPages().add();
            Page second = doc.getPages().add();
            addImage(first, 0xffff0000);
            addImage(second, 0xff0000ff);
            line(first, "UnselectedMarker");
            line(second, "SelectedMarker");
            TaggedContent tagged = doc.getTaggedContent();
            StructureElement root = tagged.getRootElement();
            StructureElement div = tagged.createDivElement().getStructureElement();
            StructureElement heading = tagged.createHeaderElement(1).getStructureElement();
            StructureElement other = tagged.createParagraphElement().getStructureElement();
            root.appendChild(div);
            div.appendChild(heading);
            root.appendChild(other);
            div.getPdfDictionary().set("Pg", doc.getOrAssignPageReference(second));
            heading.getPdfDictionary().set("K", PdfInteger.valueOf(0));
            heading.appendMarkedContent(0, first.getPdfDictionary());
            other.appendMarkedContent(0, first.getPdfDictionary());
            org.aspose.pdf.engine.pdfobjects.PdfArray headingKids =
                    (org.aspose.pdf.engine.pdfobjects.PdfArray) heading.getPdfDictionary().get("K");
            ((PdfDictionary) headingKids.get(1)).set("Pg", doc.getOrAssignPageReference(first));
            ((PdfDictionary) other.getPdfDictionary().get("K")).set("Pg", doc.getOrAssignPageReference(first));
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setOutputMode(HtmlOutputMode.STRUCTURAL);
            options.setStructuralHeuristics(false);
            options.setRasterizeVectorGraphics(false);
            options.setSuppressRunningHeadersFooters(false);
            options.setExplicitListOfSavedPages(new int[]{2});
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out, options);
            String html = out.toString(java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(html.contains("SelectedMarker"));
            assertTrue(html.contains("<h1"), html);
            assertFalse(html.contains("UnselectedMarker"));
            assertEquals(1, html.split("data:image/png;base64,", -1).length - 1,
                    "only the selected page's image is included");
            assertEquals(2, doc.getPages().getCount());
            assertSame(second.getPdfDictionary(),
                    ((org.aspose.pdf.engine.pdfobjects.PdfObjectReference) div.getPdfDictionary().get("Pg")).dereference());
            ByteArrayOutputStream pdf = new ByteArrayOutputStream();
            doc.save(pdf);
            try (Document reopened = new Document(new java.io.ByteArrayInputStream(pdf.toByteArray()))) {
                OperatorCollection reopenedOps = reopened.getPages().get(2).getContents();
                boolean foundBdc = false;
                for (int i = 0; i < reopenedOps.size(); i++) {
                    if ("BDC".equals(reopenedOps.getAt(i).getName())) foundBdc = true;
                }
                assertTrue(foundBdc, "serialized selected page must retain BDC");
                ByteArrayOutputStream selected = new ByteArrayOutputStream();
                reopened.save(selected, options);
                String reopenedHtml = selected.toString(java.nio.charset.StandardCharsets.UTF_8);
                assertTrue(reopenedHtml.contains("SelectedMarker"));
                assertTrue(reopenedHtml.contains("<h1"), reopenedHtml);
                assertFalse(reopenedHtml.contains("UnselectedMarker"));
                assertEquals(1, reopenedHtml.split("data:image/png;base64,", -1).length - 1);
                assertEquals(2, reopened.getPages().getCount());
                org.aspose.pdf.ImagePlacementAbsorber images = new org.aspose.pdf.ImagePlacementAbsorber();
                reopened.getPages().get(1).accept(images);
                assertEquals(1, images.getImagePlacements().size());
                assertNotNull(reopened.getCatalog().get("StructTreeRoot"));
            }
        }
    }
    @Test void rejectsObjectReferencesAndUnattributedAlternateText() throws Exception {
        for (boolean objectReference : new boolean[]{true, false}) {
            try (Document doc = new Document()) {
                doc.getPages().add();
                doc.getPages().add();
                TaggedContent tagged = doc.getTaggedContent();
                StructureElement p = tagged.createParagraphElement().getStructureElement();
                tagged.getRootElement().appendChild(p);
                if (objectReference) {
                    PdfDictionary objr = new PdfDictionary();
                    objr.set("Type", org.aspose.pdf.engine.pdfobjects.PdfName.of("OBJR"));
                    p.getPdfDictionary().set("K", objr);
                } else {
                    p.getPdfDictionary().set("Alt", new org.aspose.pdf.engine.pdfobjects.PdfString("ambiguous"));
                }
                HtmlSaveOptions options = new HtmlSaveOptions();
                options.setOutputMode(HtmlOutputMode.STRUCTURAL);
                options.setExplicitListOfSavedPages(new int[]{2});
                assertThrows(UnsupportedOperationException.class,
                        () -> doc.save(new ByteArrayOutputStream(), options));
            }
        }
    }
    private static void addImage(Page page, int rgb) throws Exception {
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(8, 8,
                java.awt.image.BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) image.setRGB(x, y, rgb);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", bytes);
        page.addImage(new java.io.ByteArrayInputStream(bytes.toByteArray()),
                new org.aspose.pdf.Rectangle(50, 400, 130, 480));
    }
    private static void line(Page page, String text) throws Exception {
        TextFragment fragment = new TextFragment(text);
        fragment.setPosition(new Position(72, 700));
        new TextBuilder(page).appendText(fragment);
        OperatorCollection ops = page.getContents();
        int begin = -1, end = -1;
        for (int i = 0; i < ops.size(); i++) {
            if ("BT".equals(ops.getAt(i).getName())) begin = i;
            if ("ET".equals(ops.getAt(i).getName())) end = i;
        }
        PdfDictionary props = new PdfDictionary();
        props.setInt("MCID", 0);
        ops.addAt(end + 1, new EMC());
        ops.addAt(begin, new BDC("P", props));
        page.markContentsDirty();
    }
}
