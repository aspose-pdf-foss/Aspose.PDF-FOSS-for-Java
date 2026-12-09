package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.ImagePlacementAbsorber;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlTableFloatBackgroundTest {
    @Test void restrictedFloatPathDoesNotAssumeHalfWidthParentFillsCell() {
        assertFalse(isSpecialFloat("50%", "width:100%"));
    }

    @Test void overriddenPercentageWidthDoesNotActivateSpecialFloatPath() {
        assertFalse(isSpecialFloat("100%", "width:100%;width:10px"));
    }

    private static boolean isSpecialFloat(String parentWidth, String childWidth) {
        String html = "<table><tr><td style='height:50px'><div style='height:50px;width:" + parentWidth + "'>"
                + "<div style='height:50px;" + childWidth + ";float:left;position:relative;background-color:#04b33e'></div>"
                + "</div></td></tr></table>";
        org.aspose.pdf.sdm.SdmDocument sdm = new org.aspose.pdf.sdm.html.HtmlSdmReader().read(html, null, null);
        org.aspose.pdf.sdm.Table table = (org.aspose.pdf.sdm.Table) sdm.getChildren().get(0);
        org.aspose.pdf.sdm.Container parent = (org.aspose.pdf.sdm.Container)
                table.getRows().get(0).getCells().get(0).getChildren().get(0);
        org.aspose.pdf.sdm.Container child = (org.aspose.pdf.sdm.Container) parent.getChildren().get(0);
        return Boolean.TRUE.equals(child.getAttributes().get("html-empty-full-width-float"));
    }

    @Test void fullWidthEmptyFloatPaintsWithoutDisplacingAbsoluteImage() throws Exception {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(5, 5, java.awt.image.BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream png = new ByteArrayOutputStream(); ImageIO.write(img, "png", png);
        String html = "<table><tr><td style='height:50px'><div style='height:50px;width:100%'>"
                + "<div style='height:50px;width:100%;float:left;position:relative;background-color:#04b33e'></div>"
                + "<div style='position:absolute'><img width='10' height='10' src='data:image/png;base64,"
                + Base64.getEncoder().encodeToString(png.toByteArray()) + "'></div></div></td></tr></table><p>After</p>";
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.getPageInfo().setWidth(200); options.getPageInfo().setHeight(200);
        options.getPageInfo().getMargin().setLeft(10); options.getPageInfo().getMargin().setRight(10);
        options.getPageInfo().getMargin().setTop(10); options.getPageInfo().getMargin().setBottom(10);
        byte[] pdf;
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) { doc.save(out); pdf = out.toByteArray(); }
        try (Document doc = new Document(new ByteArrayInputStream(pdf))) {
            assertEquals(1, doc.getPages().size());
            ByteArrayOutputStream raster = new ByteArrayOutputStream();
            new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                    .process(doc.getPages().get(1), raster);
            java.awt.image.BufferedImage pixels = ImageIO.read(new ByteArrayInputStream(raster.toByteArray()));
            assertEquals(0x04b33e, pixels.getRGB(100, 20) & 0xffffff);
            ImagePlacementAbsorber images = new ImagePlacementAbsorber(); doc.getPages().get(1).accept(images);
            assertEquals(1, images.getImagePlacements().size());
            double imageTop = images.getImagePlacements().get(0).getRectangle().getURY();
            assertTrue(imageTop > 150, "image must remain at the top of the fixed-height bar");
            TextFragmentAbsorber after = new TextFragmentAbsorber("After"); after.visit(doc.getPages().get(1));
            assertEquals(1, after.getTextFragments().size());
            assertTrue(after.getTextFragments().get(1).getPosition().getYIndent() < imageTop - 30);
        }
    }
}
