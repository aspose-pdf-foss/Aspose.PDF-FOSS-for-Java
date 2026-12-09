package org.aspose.pdf.html;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlOutputMode;
import org.aspose.pdf.HtmlSaveOptions;
import org.aspose.pdf.ImagePlacementAbsorber;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Structural export retains page content, resources, and selection order. */
class StructuralHtmlPageSelectionTest {
    @TempDir Path directory;

    @Test
    void selectionPreservesOrderMetadataAndSelectedPageImages() throws Exception {
        try (Document source = fixture()) {
            ImagePlacementAbsorber images = new ImagePlacementAbsorber();
            source.getPages().get(2).accept(images);
            assertEquals(1, images.getImagePlacements().size(), "fixture must contain the image");
            HtmlSaveOptions options = structural();
            options.setExplicitListOfSavedPages(new int[] {3, 2});
            Path output = directory.resolve("selected.html");
            source.save(output.toString(), options);
            String html = Files.readString(output, StandardCharsets.UTF_8);
            assertTrue(html.contains("ThirdMarker"));
            assertTrue(html.contains("SecondMarker"));
            assertTrue(html.indexOf("ThirdMarker") < html.indexOf("SecondMarker"));
            assertFalse(html.contains("FirstMarker"));
            assertTrue(html.contains("data:image/png;base64,"), "selected page image survives page import");
            assertTrue(html.contains("Example title"));
            assertTrue(html.contains("Example author"));
            assertEquals(3, source.getPages().size(), "selection must not mutate the source page tree");
        }
    }

    @Test
    void splitCreatesOneFileForEachSelectedPage() throws Exception {
        try (Document source = fixture()) {
            HtmlSaveOptions options = structural();
            options.setSplitIntoPages(true);
            options.setExplicitListOfSavedPages(new int[] {3, 1});
            source.save(directory.resolve("split.html").toString(), options);
            String first = Files.readString(directory.resolve("split1.html"), StandardCharsets.UTF_8);
            String second = Files.readString(directory.resolve("split2.html"), StandardCharsets.UTF_8);
            assertTrue(first.contains("ThirdMarker"));
            assertFalse(first.contains("FirstMarker"));
            assertTrue(second.contains("FirstMarker"));
            assertFalse(second.contains("ThirdMarker"));
            assertFalse(Files.exists(directory.resolve("split.html")));
        }
    }

    @Test
    void rejectsUnsupportedTaggedOrFormSubsetsInsteadOfDiscardingDocumentStructures() throws Exception {
        for (String key : new String[] {"StructTreeRoot", "AcroForm"}) {
            try (Document source = fixture()) {
                source.getCatalog().set(key, new PdfDictionary());
                HtmlSaveOptions options = structural();
                // A single AcroForm page is projected from the original field tree;
                // multi-page subsets still need a graph-preserving projection.
                options.setExplicitListOfSavedPages("AcroForm".equals(key)
                        ? new int[] {1, 2} : new int[] {2});
                Path output = directory.resolve(key + ".html");
                assertThrows(UnsupportedOperationException.class, () -> source.save(output.toString(), options));
                assertFalse(Files.exists(output));
            }
        }
    }

    private static HtmlSaveOptions structural() {
        HtmlSaveOptions options = new HtmlSaveOptions();
        options.setOutputMode(HtmlOutputMode.STRUCTURAL);
        options.setRasterizeVectorGraphics(false);
        options.setSuppressRunningHeadersFooters(false);
        return options;
    }

    private static Document fixture() throws Exception {
        ByteArrayOutputStream initial = new ByteArrayOutputStream();
        try (Document source = new Document()) {
            source.getInfo().setTitle("Example title");
            source.getInfo().setAuthor("Example author");
            for (String text : new String[] {"FirstMarker", "SecondMarker", "ThirdMarker"}) {
                Page page = source.getPages().add();
                page.getParagraphs().add(new TextFragment(text));
            }
            source.save(initial);
        }
        // Add the image after the paragraph layout was materialized, so it is
        // present in the source before testing page import.
        ByteArrayOutputStream completed = new ByteArrayOutputStream();
        try (Document source = new Document(new ByteArrayInputStream(initial.toByteArray()))) {
            BufferedImage image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
            image.setRGB(0, 0, 0xffcc0000);
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(image, "png", png);
            source.getPages().get(2).addImage(new ByteArrayInputStream(png.toByteArray()),
                    new Rectangle(50, 400, 130, 480));
            source.save(completed);
        }
        return new Document(new ByteArrayInputStream(completed.toByteArray()));
    }
}
