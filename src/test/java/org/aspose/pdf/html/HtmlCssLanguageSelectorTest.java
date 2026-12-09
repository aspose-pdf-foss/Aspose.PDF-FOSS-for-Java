package org.aspose.pdf.html;

import org.aspose.pdf.sdm.Container;
import org.aspose.pdf.sdm.Paragraph;
import org.aspose.pdf.sdm.Run;
import org.aspose.pdf.sdm.SdmDocument;
import org.aspose.pdf.sdm.html.HtmlSdmReader;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlCssLanguageSelectorTest {
    @Test void languageComesFromTheNearestExplicitAncestor() {
        String html = "<html lang='EN-us'><head><style>"
                + "p:lang(en){color:green} p:lang(fr){color:blue} p{color:red}"
                + "</style></head><body><p>Inherited</p><div lang='fr-CA'>"
                + "<p>French</p><p lang=''>Unknown</p><p lang='enochian'>Different</p>"
                + "<p xml:lang='EN'>Xml</p><p LANG='EN-us'>Upper</p><div lang=''><p>EmptyAncestor</p></div>"
                + "</div></body></html>";
        SdmDocument doc = new HtmlSdmReader().read(html, null, null);
        assertEquals(0xff008000, color((Paragraph) doc.getChildren().get(0)));
        Container div = (Container) doc.getChildren().get(1);
        assertEquals(0xff0000ff, color((Paragraph) div.getChildren().get(0)));
        assertEquals(0xffff0000, color((Paragraph) div.getChildren().get(1)));
        assertEquals(0xffff0000, color((Paragraph) div.getChildren().get(2)));
        // A literal xml:lang attribute in an HTML document does not set language.
        assertEquals(0xff0000ff, color((Paragraph) div.getChildren().get(3)));
        assertEquals(0xff008000, color((Paragraph) div.getChildren().get(4)));
        Container blank = (Container) div.getChildren().get(5);
        assertEquals(0xffff0000, color((Paragraph) blank.getChildren().get(0)));
    }

    @Test void rangeMustMatchTheWholeSubtagAndBeSupportedSyntax() {
        String html = "<style>p{color:red} p:lang(fr-ca){color:blue}"
                + "p:lang(fr, en){font-weight:bold}</style>"
                + "<p lang='fr'>One</p><p lang='FR-ca-x'>Two</p>";
        SdmDocument doc = new HtmlSdmReader().read(html, null, null);
        assertEquals(0xffff0000, color((Paragraph) doc.getChildren().get(0)));
        Paragraph second = (Paragraph) doc.getChildren().get(1);
        assertEquals(0xff0000ff, color(second));
        assertFalse(((Run) second.getInline().get(0)).getStyle().isBold());
    }

    @Test void inheritedLanguageSelectsTextColorInSavedPdf() throws Exception {
        String html = "<html lang='fr-CA'><head><style>p:lang(fr){color:red}</style></head>"
                + "<body><p>Language</p></body></html>";
        byte[] saved;
        try (org.aspose.pdf.Document document = new org.aspose.pdf.Document(
                new java.io.ByteArrayInputStream(html.getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                new org.aspose.pdf.HtmlLoadOptions());
             java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream()) {
            document.save(output);
            saved = output.toByteArray();
        }
        try (org.aspose.pdf.Document reopened = new org.aspose.pdf.Document(new java.io.ByteArrayInputStream(saved));
             java.io.ByteArrayOutputStream imageBytes = new java.io.ByteArrayOutputStream()) {
            new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                    .process(reopened.getPages().get(1), imageBytes);
            java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(imageBytes.toByteArray()));
            int red = 0;
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y);
                if (((rgb >> 16) & 255) > 180 && ((rgb >> 8) & 255) < 80 && (rgb & 255) < 80) red++;
            }
            assertTrue(red > 0, "language-selected text must be visibly red after reopening");
        }
    }

    private static int color(Paragraph paragraph) {
        return ((Run) paragraph.getInline().get(0)).getStyle().getColor();
    }
}
