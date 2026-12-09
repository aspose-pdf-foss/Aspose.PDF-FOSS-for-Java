package org.aspose.pdf.engine.render;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.devices.PngDevice;
import org.aspose.pdf.devices.Resolution;
import org.aspose.pdf.engine.pdfobjects.PdfBoolean;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfFloat;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Checks the backdrop used by isolated and non-isolated transparency groups. */
class IsolatedTransparencyGroupTest {
    @Test
    void isolatedGroupDoesNotBlendItsContentWithPageBackdrop() throws Exception {
        assertEquals(0xff0000, renderGroup(true) & 0xffffff);
    }

    @Test
    void nonIsolatedGroupBlendsItsContentWithPageBackdrop() throws Exception {
        assertEquals(0x000000, renderGroup(false) & 0xffffff);
    }

    @Test
    void translucentNonIsolatedGroupBlendsAgainstPageBackdrop() throws Exception {
        int color = renderTranslucentNonIsolated(true);
        assertEquals(0, (color >>> 16) & 255);
        assertEquals(0, (color >>> 8) & 255);
        assertEquals(128, color & 255, 2);
    }

    @Test
    void translucentNonIsolatedGroupKeepsTransparentBackdrop() throws Exception {
        int color = renderTranslucentNonIsolated(false);
        assertEquals(255, (color >>> 16) & 255);
        assertEquals(128, (color >>> 8) & 255, 2);
        assertEquals(128, color & 255, 2);
    }

    private int renderTranslucentNonIsolated(boolean blueBackdrop) throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.setMediaBox(new Rectangle(0, 0, 100, 100));
            if (!blueBackdrop) {
                PdfDictionary pageGroup = new PdfDictionary();
                pageGroup.set(PdfName.of("S"), PdfName.of("Transparency"));
                page.getPdfDictionary().set(PdfName.of("Group"), pageGroup);
            }
            PdfDictionary multiply = new PdfDictionary();
            multiply.set(PdfName.of("BM"), PdfName.of("Multiply"));
            PdfDictionary innerStates = new PdfDictionary();
            innerStates.set(PdfName.of("M"), multiply);
            PdfDictionary innerResources = new PdfDictionary();
            innerResources.set(PdfName.of("ExtGState"), innerStates);
            PdfDictionary group = new PdfDictionary();
            group.set(PdfName.of("S"), PdfName.of("Transparency"));
            group.set(PdfName.of("I"), PdfBoolean.FALSE);
            PdfStream child = form("/M gs 1 0 0 rg 0 0 100 100 re f", innerResources, group);
            PdfDictionary objects = new PdfDictionary();
            objects.set(PdfName.of("F"), child);
            PdfDictionary alpha = new PdfDictionary();
            alpha.set(PdfName.of("ca"), new PdfFloat(0.5));
            PdfDictionary states = new PdfDictionary();
            states.set(PdfName.of("A"), alpha);
            PdfDictionary resources = new PdfDictionary();
            resources.set(PdfName.of("XObject"), objects);
            resources.set(PdfName.of("ExtGState"), states);
            page.getPdfDictionary().set(PdfName.RESOURCES, resources);
            String content = (blueBackdrop ? "0 0 1 rg 0 0 100 100 re f " : "") + "/A gs /F Do";
            page.appendToContentStream(content.getBytes(StandardCharsets.US_ASCII));
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            new PngDevice(new Resolution(72)).process(page, png);
            return ImageIO.read(new ByteArrayInputStream(png.toByteArray())).getRGB(50, 50);
        }
    }

    @Test
    void isolatedKnockoutGroupUsesItsInitialBackdropForEachChild() throws Exception {
        assertEquals(0x00ff00, renderKnockoutGroup(true, 1f) & 0xffffff);
        assertEquals(0x000000, renderKnockoutGroup(false, 1f) & 0xffffff);
    }

    @Test
    void translucentKnockoutRemovesPreviousObjectByShape() throws Exception {
        int color = renderKnockoutGroup(true, 0.5f);
        assertEquals(128, (color >>> 16) & 255, 2);
        assertEquals(255, (color >>> 8) & 255, "pixel " + Integer.toHexString(color));
        assertEquals(128, color & 255, 2);
    }

    private int renderKnockoutGroup(boolean knockout, float opacity) throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.setMediaBox(new Rectangle(0, 0, 100, 100));
            PdfDictionary gs = new PdfDictionary();
            gs.set(PdfName.of("BM"), PdfName.of("Multiply"));
            gs.set(PdfName.of("ca"), new PdfFloat(opacity));
            PdfDictionary states = new PdfDictionary();
            states.set(PdfName.of("G"), gs);
            PdfDictionary children = new PdfDictionary();
            children.set(PdfName.of("A"), form("1 0 0 rg 0 0 100 100 re f", null, null));
            children.set(PdfName.of("B"), form("0 1 0 rg 0 0 100 100 re f", null, null));
            PdfDictionary innerResources = new PdfDictionary();
            innerResources.set(PdfName.of("XObject"), children);
            innerResources.set(PdfName.of("ExtGState"), states);
            PdfDictionary group = new PdfDictionary();
            group.set(PdfName.of("S"), PdfName.of("Transparency"));
            group.set(PdfName.of("I"), PdfBoolean.TRUE);
            group.set(PdfName.of("K"), PdfBoolean.valueOf(knockout));
            PdfStream parent = form("/A Do /G gs /B Do", innerResources, group);
            PdfDictionary xobjects = new PdfDictionary();
            xobjects.set(PdfName.of("F"), parent);
            PdfDictionary resources = new PdfDictionary();
            resources.set(PdfName.of("XObject"), xobjects);
            page.getPdfDictionary().set(PdfName.RESOURCES, resources);
            page.appendToContentStream("/F Do".getBytes(StandardCharsets.US_ASCII));
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            new PngDevice(new Resolution(72)).process(page, png);
            return ImageIO.read(new ByteArrayInputStream(png.toByteArray())).getRGB(50, 50);
        }
    }

    private PdfStream form(String content, PdfDictionary resources, PdfDictionary group) {
        PdfStream result = new PdfStream(content.getBytes(StandardCharsets.US_ASCII));
        result.set(PdfName.of("Subtype"), PdfName.of("Form"));
        result.set(PdfName.of("BBox"), new Rectangle(0, 0, 100, 100).toPdfArray());
        if (resources != null) result.set(PdfName.of("Resources"), resources);
        if (group != null) result.set(PdfName.of("Group"), group);
        return result;
    }

    private int renderGroup(boolean isolated) throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.setMediaBox(new Rectangle(0, 0, 100, 100));
            PdfDictionary gs = new PdfDictionary();
            gs.set(PdfName.of("BM"), PdfName.of("Multiply"));
            PdfDictionary states = new PdfDictionary();
            states.set(PdfName.of("G"), gs);
            PdfDictionary formResources = new PdfDictionary();
            formResources.set(PdfName.of("ExtGState"), states);
            PdfDictionary group = new PdfDictionary();
            group.set(PdfName.of("S"), PdfName.of("Transparency"));
            group.set(PdfName.of("I"), PdfBoolean.valueOf(isolated));
            PdfStream form = new PdfStream("/G gs 1 0 0 rg 0 0 100 100 re f"
                    .getBytes(StandardCharsets.US_ASCII));
            form.set(PdfName.of("Subtype"), PdfName.of("Form"));
            form.set(PdfName.of("BBox"), new Rectangle(0, 0, 100, 100).toPdfArray());
            form.set(PdfName.of("Resources"), formResources);
            form.set(PdfName.of("Group"), group);
            PdfDictionary xobjects = new PdfDictionary();
            xobjects.set(PdfName.of("F"), form);
            PdfDictionary resources = new PdfDictionary();
            resources.set(PdfName.of("XObject"), xobjects);
            page.getPdfDictionary().set(PdfName.RESOURCES, resources);
            page.appendToContentStream("0 0 1 rg 0 0 100 100 re f /F Do"
                    .getBytes(StandardCharsets.US_ASCII));
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            new PngDevice(new Resolution(72)).process(page, png);
            return ImageIO.read(new ByteArrayInputStream(png.toByteArray())).getRGB(50, 50);
        }
    }
}
