package org.aspose.pdf.tests;

import org.aspose.pdf.ColorType;
import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.operators.GSave;
import org.aspose.pdf.operators.GRestore;
import org.aspose.pdf.operators.Re;
import org.aspose.pdf.operators.Fill;
import org.aspose.pdf.operators.SetRGBColor;
import org.aspose.pdf.operators.SetGray;
import org.aspose.pdf.operators.SetCMYKColor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Smoke tests for {@link Page#getColorType()} — exercises the classifier on
 * hand-crafted content streams whose colour content is unambiguous, so the
 * tests don't depend on any particular renderer or input PDF corpus file.
 */
public class PageColorTypeTest {

    @Test
    public void emptyPageIsUndefined() throws Exception {
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            assertEquals(ColorType.Undefined, page.getColorType());
        }
    }

    @Test
    public void rgbFillMakesRgb() throws Exception {
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            page.getContents().add(new SetRGBColor(0.8, 0.1, 0.2));
            page.getContents().add(new Re(10, 10, 50, 50));
            page.getContents().add(new Fill());
            assertEquals(ColorType.Rgb, page.getColorType());
        }
    }

    @Test
    public void grayMidtoneMakesGrayscale() throws Exception {
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            page.getContents().add(new SetGray(0.5));
            page.getContents().add(new Re(10, 10, 50, 50));
            page.getContents().add(new Fill());
            assertEquals(ColorType.Grayscale, page.getColorType());
        }
    }

    @Test
    public void pureBlackAndWhiteIsBw() throws Exception {
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            page.getContents().add(new SetGray(0.0));
            page.getContents().add(new Re(10, 10, 50, 50));
            page.getContents().add(new Fill());
            page.getContents().add(new SetGray(1.0));
            page.getContents().add(new Re(60, 60, 50, 50));
            page.getContents().add(new Fill());
            assertEquals(ColorType.BlackAndWhite, page.getColorType());
        }
    }

    @Test
    public void rgbWithEqualComponentsIsTreatedAsGray() throws Exception {
        // r==g==b is a gray expressed via /rg — classifier collapses it.
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            page.getContents().add(new SetRGBColor(0.5, 0.5, 0.5));
            page.getContents().add(new Re(0, 0, 10, 10));
            page.getContents().add(new Fill());
            assertEquals(ColorType.Grayscale, page.getColorType());
        }
    }

    @Test
    public void cmykBlackIsBw() throws Exception {
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            // C=M=Y=0, K=1 → solid black (gray=0)
            page.getContents().add(new SetCMYKColor(0, 0, 0, 1));
            page.getContents().add(new Re(0, 0, 10, 10));
            page.getContents().add(new Fill());
            assertEquals(ColorType.BlackAndWhite, page.getColorType());
        }
    }

    @Test
    public void rgbAfterGrayStillRgb() throws Exception {
        try (Document doc = new Document()) {
            Page page = doc.getPages().add();
            page.getContents().add(new SetGray(0.5));
            page.getContents().add(new Re(0, 0, 10, 10));
            page.getContents().add(new Fill());
            page.getContents().add(new SetRGBColor(1, 0, 0));
            page.getContents().add(new Re(20, 20, 10, 10));
            page.getContents().add(new Fill());
            assertEquals(ColorType.Rgb, page.getColorType());
        }
    }

    @Test
    public void grayImageWithWhitePrefixAndLaterMidtoneIsGrayscale() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            byte[] pixels = new byte[16384];
            java.util.Arrays.fill(pixels, (byte) 255);
            pixels[12000] = (byte) 127;
            org.aspose.pdf.engine.pdfobjects.PdfStream image =
                    new org.aspose.pdf.engine.pdfobjects.PdfStream(pixels);
            image.set("Subtype", org.aspose.pdf.engine.pdfobjects.PdfName.of("Image"));
            image.set("ColorSpace", org.aspose.pdf.engine.pdfobjects.PdfName.of("DeviceGray"));
            image.set("BitsPerComponent", org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(8));
            org.aspose.pdf.engine.pdfobjects.PdfDictionary xobjects =
                    new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            xobjects.set("Im0", image);
            page.getResources().getPdfDictionary().set("XObject", xobjects);
            page.getContents().add(new org.aspose.pdf.operators.Do("Im0"));
            assertEquals(ColorType.Grayscale, page.getColorType());
        }
    }

    @Test
    public void packedTwoBitImageWithBlackAndWhiteSamplesIsBlackAndWhite() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            org.aspose.pdf.engine.pdfobjects.PdfStream image =
                    new org.aspose.pdf.engine.pdfobjects.PdfStream(new byte[]{0x33});
            image.set("Subtype", org.aspose.pdf.engine.pdfobjects.PdfName.of("Image"));
            image.set("ColorSpace", org.aspose.pdf.engine.pdfobjects.PdfName.of("DeviceGray"));
            image.set("BitsPerComponent", org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(2));
            image.set("Width", org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(4));
            org.aspose.pdf.engine.pdfobjects.PdfDictionary xobjects =
                    new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            xobjects.set("Im0", image);
            page.getResources().getPdfDictionary().set("XObject", xobjects);
            page.getContents().add(new org.aspose.pdf.operators.Do("Im0"));
            assertEquals(ColorType.BlackAndWhite, page.getColorType());
        }
    }

    @Test
    public void nestedFormUsesItsOwnResourcesAndHandlesCycles() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            org.aspose.pdf.engine.pdfobjects.PdfStream image =
                    new org.aspose.pdf.engine.pdfobjects.PdfStream(new byte[]{127});
            image.set("Subtype", org.aspose.pdf.engine.pdfobjects.PdfName.of("Image"));
            image.set("ColorSpace", org.aspose.pdf.engine.pdfobjects.PdfName.of("DeviceGray"));
            image.set("BitsPerComponent", org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(8));
            org.aspose.pdf.engine.pdfobjects.PdfStream form = new org.aspose.pdf.engine.pdfobjects.PdfStream(
                    "/Self Do /Inner Do".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            form.set("Subtype", org.aspose.pdf.engine.pdfobjects.PdfName.of("Form"));
            org.aspose.pdf.engine.pdfobjects.PdfDictionary nested = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            nested.set("Self", form);
            nested.set("Inner", image);
            org.aspose.pdf.engine.pdfobjects.PdfDictionary resources = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            resources.set("XObject", nested);
            form.set("Resources", resources);
            org.aspose.pdf.engine.pdfobjects.PdfDictionary root = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            root.set("Outer", form);
            page.getResources().getPdfDictionary().set("XObject", root);
            page.getContents().add(new org.aspose.pdf.operators.Do("Outer"));
            assertEquals(ColorType.Grayscale, page.getColorType());
        }
    }

    @Test
    public void genericScnOperatorWithChromaticComponentsIsRgb() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.getContents().add(new org.aspose.pdf.Operator("SCN", java.util.Arrays.asList(
                    new org.aspose.pdf.engine.pdfobjects.PdfFloat(.1),
                    new org.aspose.pdf.engine.pdfobjects.PdfFloat(.2),
                    new org.aspose.pdf.engine.pdfobjects.PdfFloat(.3))));
            assertEquals(ColorType.Rgb, page.getColorType());
        }
    }
}
