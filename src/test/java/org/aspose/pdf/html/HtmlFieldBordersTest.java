package org.aspose.pdf.html;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.devices.PngDevice;
import org.aspose.pdf.devices.Resolution;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** HTML form border option affects both widget metadata and rendered output. */
class HtmlFieldBordersTest {
    @Test void genericSdmFormLayoutKeepsExistingBorderBehavior() throws Exception {
        org.aspose.pdf.sdm.SdmDocument sdm = new org.aspose.pdf.sdm.SdmDocument();
        org.aspose.pdf.sdm.FormField field = new org.aspose.pdf.sdm.FormField(org.aspose.pdf.sdm.FormField.Kind.TEXT, null);
        field.setName("generic"); sdm.getChildren().add(field);
        try (Document doc = new org.aspose.pdf.sdm.layout.SdmPdfLayout()
                .render(sdm, org.aspose.pdf.sdm.layout.PageSetup.letter()).getDocument()) {
            assertEquals(1, doc.getForm().getFields().length);
            assertNull(doc.getForm().getFields()[0].getPdfDictionary().get("BS"));
            assertNull(doc.getForm().getFields()[0].getPdfDictionary().get("Border"));
        }
    }

    @Test void fieldBordersCanBeEnabledOrDisabledAndSurviveSave() throws Exception {
        byte[] without = convert(false), with = convert(true);
        try (Document no = new Document(new ByteArrayInputStream(without));
             Document yes = new Document(new ByteArrayInputStream(with))) {
            var noAnn = no.getPages().get(1).getAnnotations();
            var yesAnn = yes.getPages().get(1).getAnnotations();
            // The current page import duplicates widget dictionaries. Check
            // every copy and assert both distinct control rectangles exist.
            assertEquals(noAnn.size(), yesAnn.size());
            java.util.Set<String> rectangles = new java.util.HashSet<>();
            for (int i = 1; i <= yesAnn.size(); i++) {
                assertEquals(0, noAnn.get(i).getPdfDictionary().getDictionary("BS").getInt("W", -1));
                assertEquals(1, yesAnn.get(i).getPdfDictionary().getDictionary("BS").getInt("W", -1));
                var rect = yesAnn.get(i).getRect();
                rectangles.add(rect.getLLX() + "," + rect.getLLY() + "," + rect.getURX() + "," + rect.getURY());
            }
            assertEquals(2, rectangles.size());
            assertTrue(darkPixels(yes) > darkPixels(no) + 100, "enabled borders must be visible in rendered PDF");
        }
    }

    @Test void fieldBorderMovesAndDisappearsWithTheWidgetAfterReopen() throws Exception {
        String html = "<html><body><input name='text' type='text' value='ABC'></body></html>";
        HtmlLoadOptions options = new HtmlLoadOptions(); options.setShowFieldsBorders(true);
        ByteArrayOutputStream first = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options)) { doc.save(first); }
        ByteArrayOutputStream moved = new ByteArrayOutputStream(); Rectangle original;
        try (Document doc = new Document(new ByteArrayInputStream(first.toByteArray()))) {
            var ann = doc.getPages().get(1).getAnnotations(); assertTrue(ann.size() > 0);
            original = ann.get(1).getRect();
            for (int i = 1; i <= ann.size(); i++) {
                Rectangle r = ann.get(i).getRect();
                ann.get(i).setRect(new Rectangle(r.getLLX() + 160, r.getLLY(), r.getURX() + 160, r.getURY()));
            }
            doc.save(moved);
        }
        ByteArrayOutputStream removed = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(moved.toByteArray()))) {
            var ann = doc.getPages().get(1).getAnnotations(); assertTrue(ann.size() > 0);
            Rectangle next = ann.get(1).getRect(); assertEquals(original.getLLX() + 160, next.getLLX(), 0.01);
            BufferedImage image = image(doc);
            assertTrue(darkPixelsIn(image, next, doc.getPages().get(1).getPageRect(true).getHeight()) > 60);
            assertEquals(0, darkPixelsIn(image, original, doc.getPages().get(1).getPageRect(true).getHeight()));
            while (ann.size() > 0) ann.delete(1);
            doc.save(removed);
        }
        try (Document doc = new Document(new ByteArrayInputStream(removed.toByteArray()))) {
            assertEquals(0, doc.getPages().get(1).getAnnotations().size());
            assertEquals(0, darkPixels(doc));
        }
    }

    @Test void valuesOptionsAndEachExistingAppearanceStateArePreserved() throws Exception {
        String html = "<html><body><input name='text' value='ABC'>"
                + "<input name='check' type='checkbox' checked>"
                + "<select name='combo'><option selected>Alpha</option><option>Beta</option></select>"
                + "<select name='list' size='3'><option selected>Alpha</option><option>Beta</option></select>"
                + "<button name='button'>Go</button></body></html>";
        try (Document no = new Document(new ByteArrayInputStream(convert(html, false)));
             Document yes = new Document(new ByteArrayInputStream(convert(html, true)))) {
            var noAnn = no.getPages().get(1).getAnnotations(); var yesAnn = yes.getPages().get(1).getAnnotations();
            assertEquals(noAnn.size(), yesAnn.size()); assertTrue(yesAnn.size() >= 5);
            java.util.Set<String> names = new java.util.HashSet<>();
            for (int i = 1; i <= yesAnn.size(); i++) {
                PdfDictionary a = noAnn.get(i).getPdfDictionary(), b = yesAnn.get(i).getPdfDictionary();
                String name = a.getString("T"); assertEquals(name, b.getString("T")); names.add(name);
                assertEquals(String.valueOf(a.get("V")), String.valueOf(b.get("V")));
                if (a.getArray("Opt") != null) {
                    assertEquals(2, a.getArray("Opt").size()); assertEquals(2, b.getArray("Opt").size());
                    assertEquals(a.getArray("Opt").getString(0), b.getArray("Opt").getString(0));
                    assertEquals(a.getArray("Opt").getString(1), b.getArray("Opt").getString(1));
                }
                if ("check".equals(name)) {
                    assertEquals("/Yes", String.valueOf(a.get("AS"))); assertEquals("/Yes", String.valueOf(b.get("AS")));
                    assertAppearancePreserved(a, b, "Yes"); assertAppearancePreserved(a, b, "Off");
                } else if ("button".equals(name)) {
                    assertNull(a.get("AP")); assertNull(b.get("AP"), "do not substitute a different field's appearance");
                } else {
                    assertAppearancePreserved(a, b, null);
                }
            }
            assertEquals(java.util.Set.of("text", "check", "combo", "list", "button"), names);
        }
    }

    private static void assertAppearancePreserved(PdfDictionary before, PdfDictionary after, String state) throws Exception {
        PdfBase oldNormal = resolve(before.getDictionary("AP").get("N"));
        PdfBase newNormal = resolve(after.getDictionary("AP").get("N"));
        if (state != null) {
            oldNormal = resolve(((PdfDictionary) oldNormal).get(state));
            newNormal = resolve(((PdfDictionary) newNormal).get(state));
        }
        byte[] original = ((PdfStream) oldNormal).getDecodedData();
        byte[] decorated = ((PdfStream) newNormal).getDecodedData();
        assertTrue(decorated.length > original.length);
        assertArrayEquals(original, java.util.Arrays.copyOfRange(decorated, decorated.length - original.length, decorated.length));
    }

    private static PdfBase resolve(PdfBase value) throws Exception {
        while (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
        return value;
    }

    private static byte[] convert(boolean show) throws Exception {
        String html = "<html><body><input name='text' type='text' value=''><input name='check' type='checkbox'></body></html>";
        return convert(html, show);
    }

    private static byte[] convert(String html, boolean show) throws Exception {
        HtmlLoadOptions options = new HtmlLoadOptions(); options.setShowFieldsBorders(show);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options)) { doc.save(out); }
        return out.toByteArray();
    }

    private static int darkPixels(Document doc) throws Exception {
        BufferedImage image = image(doc); int count = 0;
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            int rgb = image.getRGB(x, y); if (((rgb >> 16) & 255) < 80 && ((rgb >> 8) & 255) < 80 && (rgb & 255) < 80) count++;
        }
        return count;
    }

    private static BufferedImage image(Document doc) throws Exception {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        new PngDevice(new Resolution(72)).process(doc.getPages().get(1), png);
        return ImageIO.read(new ByteArrayInputStream(png.toByteArray()));
    }

    private static int darkPixelsIn(BufferedImage image, Rectangle rect, double pageHeight) {
        int count = 0, minX = Math.max(0, (int) Math.floor(rect.getLLX()) - 2);
        int maxX = Math.min(image.getWidth(), (int) Math.ceil(rect.getURX()) + 2);
        int minY = Math.max(0, (int) Math.floor(pageHeight - rect.getURY()) - 2);
        int maxY = Math.min(image.getHeight(), (int) Math.ceil(pageHeight - rect.getLLY()) + 2);
        for (int y = minY; y < maxY; y++) for (int x = minX; x < maxX; x++) {
            int rgb = image.getRGB(x, y); if (((rgb >> 16) & 255) < 80 && ((rgb >> 8) & 255) < 80 && (rgb & 255) < 80) count++;
        }
        return count;
    }
}
