package org.aspose.pdf.html;

import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlSaveOptions;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PDF text-show sequences retain word continuity without merging distinct runs. */
class PdfToHtmlAdjacentTextTest {
    @Test
    void joinsAdjacentSameStyleOperatorsInsideWord() throws Exception {
        try (Document doc = fixture("BT /F1 12 Tf 1 0 0 1 50 700 Tm (laborat) Tj (ory) Tj ET")) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber();
            absorber.visit(doc.getPages().get(1));
            assertTrue(absorber.getTextFragments().size() >= 2, "fixture must contain separate runs");
            assertTrue(html(doc).contains(">laboratory</span>"));
        }
    }

    @Test
    void joinsRunsWithOnlyRoundingDifferencesInSpacing() throws Exception {
        String stream = "BT /F1 12 Tf 0.00031 Tc -0.00191 Tw 1 0 0 1 50 700 Tm (laborat) Tj "
                + "0.00020 Tc -0.00020 Tw (ory) Tj ET";
        try (Document doc = fixture(stream)) {
            assertTrue(html(doc).contains(">laboratory</span>"));
        }
    }

    @Test
    void keepsRunsWithDifferentCharacterSpacingSeparate() throws Exception {
        String stream = "BT /F1 12 Tf 0 Tc 1 0 0 1 50 700 Tm (laborat) Tj 2 Tc (ory) Tj ET";
        try (Document doc = fixture(stream)) {
            String html = html(doc);
            assertTrue(html.contains(">laborat</span>"));
            assertTrue(html.contains(">ory</span>"));
            assertFalse(html.contains(">laboratory</span>"));
        }
    }

    @Test
    void keepsDifferentColoursAndFontsSeparate() throws Exception {
        String stream = "BT /F1 12 Tf 1 0 0 1 50 700 Tm (red) Tj 1 0 0 rg (blue) Tj "
                + "0 0 0 rg /F2 12 Tf (bold) Tj ET";
        try (Document doc = fixture(stream)) {
            String html = html(doc);
            assertTrue(html.contains(">red</span>"));
            assertTrue(html.contains(">blue</span>"));
            assertTrue(html.contains(">bold</span>"));
            assertFalse(html.contains(">redblue"));
            assertFalse(html.contains(">bluebold"));
        }
    }

    @Test
    void keepsGapsAndDifferentBaselinesSeparate() throws Exception {
        String stream = "BT /F1 12 Tf 1 0 0 1 50 700 Tm (far) Tj "
                + "1 0 0 1 150 700 Tm (apart) Tj 1 0 0 1 50 680 Tm (below) Tj ET";
        try (Document doc = fixture(stream)) {
            String html = html(doc);
            assertTrue(html.contains(">far</span>"));
            assertTrue(html.contains(">apart</span>"));
            assertTrue(html.contains(">below</span>"));
            assertFalse(html.contains(">farapart"));
            assertFalse(html.contains(">apartbelow"));
        }
    }

    private static String html(Document doc) throws Exception {
        HtmlSaveOptions options = new HtmlSaveOptions();
        options.setRasterizeVectorGraphics(false);
        return new PdfToHtmlConverter().convert(doc, options);
    }

    private static Document fixture(String operators) throws Exception {
        Document doc = new Document();
        Page page = doc.getPages().add();
        PdfDictionary fonts = new PdfDictionary();
        fonts.set("F1", font("Helvetica"));
        fonts.set("F2", font("Helvetica-Bold"));
        PdfDictionary resources = new PdfDictionary();
        resources.set("Font", fonts);
        page.getPdfDictionary().set(PdfName.RESOURCES, resources);
        page.getPdfDictionary().set(PdfName.CONTENTS, new PdfStream(operators.getBytes(StandardCharsets.US_ASCII)));
        return doc;
    }

    private static PdfDictionary font(String name) {
        PdfDictionary font = new PdfDictionary();
        font.set("Type", PdfName.of("Font"));
        font.set("Subtype", PdfName.of("Type1"));
        font.set("BaseFont", PdfName.of(name));
        return font;
    }
}
