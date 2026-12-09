package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.text.TextAbsorber;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HtmlCssFontFaceTest {
    @TempDir Path dir;

    @Test void externalStylesheetResolvesAndEmbedsItsRelativeTrueTypeFont() throws Exception {
        Path styles = Files.createDirectories(dir.resolve("styles"));
        Path fonts = Files.createDirectories(styles.resolve("fonts"));
        try (InputStream input = getClass().getResourceAsStream("/wpt-css/css/css-fonts/resources/markA.ttf")) {
            assertNotNull(input);
            Files.copy(input, fonts.resolve("mark.ttf"));
        }
        Files.writeString(styles.resolve("face.css"), "@font-face{font-family:MarkA;src:url(missing.ttf),"
                + "url(unsupported.woff) format('woff'), url(fonts/mark.ttf) format('truetype')}"
                + "body{font-family:MarkA}", StandardCharsets.UTF_8);
        Path html = dir.resolve("index.html");
        Files.writeString(html, "<html><head><link rel='stylesheet' href='styles/face.css'/></head>"
                + "<body><p>A</p></body></html>", StandardCharsets.UTF_8);
        byte[] pdf;
        try (Document doc = new Document(html.toString(), new HtmlLoadOptions(dir.toString()));
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            doc.save(output);
            pdf = output.toByteArray();
        }
        try (Document reopened = new Document(new ByteArrayInputStream(pdf))) {
            TextAbsorber text = new TextAbsorber(); text.visit(reopened.getPages().get(1));
            assertEquals("A", text.getText().trim());
            assertEmbeddedFont(reopened, "MarkA");
        }
    }

    @Test void quotedFamilyContainingCommaSelectsEmbeddedFont() throws Exception {
        try (InputStream input = getClass().getResourceAsStream("/wpt-css/css/css-fonts/resources/markA.ttf")) {
            assertNotNull(input);
            Files.copy(input, dir.resolve("mark.ttf"));
        }
        String html = "<style>@font-face{font-family:'Mark, Example';src:url(mark.ttf)}"
                + "body{font-family:'Mark, Example',serif}</style><p>A</p>";
        byte[] pdf;
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
                new HtmlLoadOptions(dir.toString())); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            doc.save(output);
            pdf = output.toByteArray();
        }
        try (Document reopened = new Document(new ByteArrayInputStream(pdf))) {
            TextAbsorber text = new TextAbsorber(); text.visit(reopened.getPages().get(1));
            assertEquals("A", text.getText().trim());
            assertEmbeddedFont(reopened, "MarkExample");
        }
    }

    private static void assertEmbeddedFont(Document reopened, String name) throws java.io.IOException {
            PdfDictionary resources = reopened.getPages().get(1).getPdfDictionary().getDictionary("Resources");
            PdfDictionary fontsDict = resources.getDictionary("Font");
            boolean embedded = false;
            for (var entry : fontsDict) {
                var object = entry.getValue();
                if (object instanceof org.aspose.pdf.engine.pdfobjects.PdfObjectReference)
                    object = ((org.aspose.pdf.engine.pdfobjects.PdfObjectReference) object).dereference();
                if (!(object instanceof PdfDictionary)) continue;
                PdfDictionary font = (PdfDictionary) object;
                if (!name.equals(font.getNameAsString("BaseFont"))) continue;
                PdfArray descendants = font.getArray("DescendantFonts");
                org.aspose.pdf.engine.pdfobjects.PdfBase descendant = descendants != null && descendants.size() > 0
                        ? descendants.get(0) : null;
                if (descendant instanceof org.aspose.pdf.engine.pdfobjects.PdfObjectReference)
                    descendant = ((org.aspose.pdf.engine.pdfobjects.PdfObjectReference) descendant).dereference();
                PdfDictionary child = descendant instanceof PdfDictionary ? (PdfDictionary) descendant : null;
                PdfDictionary descriptor = child != null ? child.getDictionary("FontDescriptor") : null;
                embedded = descriptor != null && descriptor.get("FontFile2") != null;
            }
            assertTrue(embedded, "the requested TrueType face must be embedded");
    }

    @Test void missingFontFallsBackWithoutLosingText() throws Exception {
        String html = "<style>@font-face{font-family:Missing;src:url(absent.ttf)}"
                + "body{font-family:Missing}</style><p>Readable</p>";
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
                new HtmlLoadOptions(dir.toString()))) {
            TextAbsorber text = new TextAbsorber(); text.visit(doc.getPages().get(1));
            assertTrue(text.getText().contains("Readable"));
        }
    }

    @Test void unsupportedWoffIsNotRegisteredAsTrueType() throws Exception {
        Files.write(dir.resolve("font.woff"), new byte[] {'w', 'O', 'F', 'F', 0, 1, 0, 0, 0, 0, 0, 0});
        String html = "<style>@font-face{font-family:Unsupported;src:url(font.woff)}"
                + "body{font-family:Unsupported}</style><p>Readable</p>";
        org.aspose.pdf.sdm.SdmDocument sdm = new org.aspose.pdf.sdm.html.HtmlSdmReader()
                .read(html, dir.toString(), null);
        assertNull(sdm.getResources().get("css-font:unsupported"));
    }

    @Test void sourceListUsesFirstUsableFontAndRejectsMalformedLists() throws Exception {
        byte[] first;
        byte[] second;
        try (InputStream a = getClass().getResourceAsStream("/wpt-css/css/css-fonts/resources/markA.ttf");
             InputStream b = getClass().getResourceAsStream("/wpt-css/css/css-fonts/resources/markB.ttf")) {
            assertNotNull(a); assertNotNull(b);
            first = a.readAllBytes(); second = b.readAllBytes();
        }
        Files.write(dir.resolve("first,font.ttf"), first);
        Files.write(dir.resolve("second.ttf"), second);
        Files.write(dir.resolve("invalid.ttf"), new byte[12]);
        String html = "<style>@font-face{font-family:Choice;src:url(invalid.ttf),url('first,font.ttf'),url(second.ttf)}"
                + "@font-face{font-family:Bad;src:url(second.ttf),}</style><p>Text</p>";
        org.aspose.pdf.sdm.SdmDocument sdm = new org.aspose.pdf.sdm.html.HtmlSdmReader()
                .read(html, dir.toString(), null);
        assertArrayEquals(first, sdm.getResources().get("css-font:choice").getBytes());
        assertNull(sdm.getResources().get("css-font:bad"));
    }
}
