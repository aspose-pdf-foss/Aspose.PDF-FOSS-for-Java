package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.aspose.pdf.Direction;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlSaveOptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Preserves independent positioned runs while reconstructing RTL numeric text. */
class PdfToHtmlRtlNumericRunsTest {
    @Test
    void r2lReconstructsAdjacentNumbersAndParenthesesAtTheirLeftEdge() throws Exception {
        String html = convert(Direction.R2L);
        Matcher run = Pattern.compile("<span\\b[^>]*style=\"([^\"]*)\"[^>]*>\\s*\\(2\\)62-</span>").matcher(html);
        assertTrue(run.find(), "adjacent punctuation and digits should form the original numeric expression");
        Matcher left = Pattern.compile("(?:^|;)left:([0-9.]+)px;").matcher(run.group(1));
        assertTrue(left.find(), "the reconstructed run must remain explicitly positioned");
        double x = Double.parseDouble(left.group(1));
        assertTrue(Math.abs(x - 100.0) < 0.2, "run must start at the original leftmost glyph: " + x);
        assertTrue(html.contains(">leftNeighbor</span>"));
        assertTrue(html.contains(">rightNeighbor</span>"));
    }

    @Test
    void r2lKeepsSeparateColumnsStylesAndLinksIndependent() throws Exception {
        String html = convert(Direction.R2L);
        assertFalse(html.contains(">12</span>"), "widely separated columns cannot be merged");
        assertFalse(html.contains(">34</span>"), "different font states cannot be merged");
        assertFalse(html.contains(">56</span>"), "different link destinations cannot be merged");
        assertTrue(html.contains("href=\"https://example.com/left\""));
        assertTrue(html.contains("href=\"https://example.com/right\""));
        assertTrue(html.contains("left:250.0px;"));
        assertTrue(html.contains("left:400.0px;"));
    }

    @Test
    void l2rLeavesDescendingPositionedRunsUnchanged() throws Exception {
        String html = convert(Direction.L2R);
        assertFalse(html.contains("(2)62-"));
        assertTrue(html.contains(">62</span>"));
        assertTrue(html.contains("left:100.0px;"));
        assertTrue(html.contains("left:128.0px;"));
    }

    @Test
    void exportDoesNotCreateAnAbsentDirectionPreference() throws Exception {
        try (Document doc = new Document(new ByteArrayInputStream(fixture()))) {
            assertNull(doc.getCatalog().get("ViewerPreferences"));
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setRasterizeVectorGraphics(false);
            doc.save(new ByteArrayOutputStream(), options);
            assertNull(doc.getCatalog().get("ViewerPreferences"));
        }
    }

    private static String convert(Direction direction) throws Exception {
        try (Document doc = new Document(new ByteArrayInputStream(fixture()))) {
            doc.setDirection(direction);
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setRasterizeVectorGraphics(false);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out, options);
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    /** A valid PDF whose text-show operators are in descending physical X order. */
    private static byte[] fixture() throws Exception {
        String stream = "BT /F1 12 Tf\n"
                + at(145, 600, "rightNeighbor") + at(128, 600, "-")
                + at(114.7, 600, "62") + at(110.7, 600, ")")
                + at(104, 600, "2") + at(100, 600, "(") + at(20, 600, "leftNeighbor")
                + at(400, 550, "2") + at(250, 550, "1")
                + at(180, 500, "4") + "/F2 12 Tf\n" + at(173.3, 500, "3") + "/F1 12 Tf\n"
                + at(200, 450, "6") + at(193.3, 450, "5") + "ET\n";
        List<String> objects = new ArrayList<>();
        objects.add("<< /Type /Catalog /Pages 2 0 R >>");
        objects.add("<< /Type /Pages /Count 1 /Kids [3 0 R] >>");
        objects.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] "
                + "/Resources << /Font << /F1 5 0 R /F2 6 0 R >> >> /Contents 4 0 R /Annots [7 0 R 8 0 R] >>");
        objects.add("<< /Length " + stream.getBytes(StandardCharsets.ISO_8859_1).length + " >>\nstream\n" + stream + "endstream");
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>");
        objects.add(link(192, 199.5, "left"));
        objects.add(link(199.5, 210, "right"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        write(out, "%PDF-1.7\n");
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(out.size());
            write(out, (i + 1) + " 0 obj\n" + objects.get(i) + "\nendobj\n");
        }
        int xref = out.size();
        write(out, "xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n");
        for (int offset : offsets) write(out, String.format(Locale.ROOT, "%010d 00000 n \n", offset));
        write(out, "trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n");
        return out.toByteArray();
    }

    private static String at(double x, double y, String text) {
        String escaped = text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
        return String.format(Locale.ROOT, "1 0 0 1 %.3f %.3f Tm (%s) Tj\n", x, y, escaped);
    }

    private static String link(double left, double right, String suffix) {
        return String.format(Locale.ROOT, "<< /Type /Annot /Subtype /Link /Rect [%.1f 447 %.1f 470] "
                + "/A << /S /URI /URI (https://example.com/%s) >> >>", left, right, suffix);
    }

    private static void write(ByteArrayOutputStream out, String text) throws Exception {
        out.write(text.getBytes(StandardCharsets.ISO_8859_1));
    }
}
