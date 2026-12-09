package org.aspose.pdf.tests;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.annotations.RedactionAnnotation;
import org.aspose.pdf.annotations.RedactionOptions;
import org.aspose.pdf.annotations.RedactionResult;
import org.aspose.pdf.annotations.SharedFormScope;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfBoolean;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Regression coverage for secure redaction of image XObjects. */
class SecureRedactionImageTest {

    private static final byte[] ORIGINAL_PIXELS = {
            (byte) 255, 0, 1, 0, (byte) 255, 2,
            3, 4, 5, 6, 7, 8
    };

    @Test
    void fullImageRedactionMustRemoveOriginalPixelPayload() throws Exception {
        byte[] source = createImagePdf();

        byte[] redacted;
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            Page page = document.getPages().get(1);
            assertEquals(1, page.getAnnotations().getCount());
            ((RedactionAnnotation) page.getAnnotations().get(1)).redact();

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            redacted = output.toByteArray();
        }

        try (Document document = new Document(new ByteArrayInputStream(redacted))) {
            byte[] actual = document.getPages().get(1).getResources()
                    .getImages().get("Im1").getDecodedData();
            assertFalse(contains(actual, ORIGINAL_PIXELS),
                    "the redacted image must not retain its original pixel payload");
        }
        assertFalse(contains(redacted, ORIGINAL_PIXELS),
                "the serialized PDF must not retain the original image bytes");
    }

    @Test
    void fullImageRedactionPathSaveMustRemoveOriginalPixelPayload(@TempDir Path tempDir) throws Exception {
        Path source = tempDir.resolve("image-source.pdf");
        Path output = tempDir.resolve("image-redacted.pdf");
        Files.write(source, createImagePdf());
        try (Document document = new Document(source.toString())) {
            ((RedactionAnnotation) document.getPages().get(1).getAnnotations().get(1)).redact();
            document.save(output.toString());
        }
        byte[] redacted = Files.readAllBytes(output);
        assertFalse(contains(redacted, ORIGINAL_PIXELS));
        assertEquals(1, count(new String(redacted, java.nio.charset.StandardCharsets.ISO_8859_1), "startxref"));
    }

    @Test
    void partialImageRedactionMustChangeCoveredPixelsOnly() throws Exception {
        byte[] source = createImagePdf(new Rectangle(0, 0, 50, 100));
        byte[] redacted;
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            ((RedactionAnnotation) document.getPages().get(1).getAnnotations().get(1)).redact();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            redacted = output.toByteArray();
        }

        try (Document document = new Document(new ByteArrayInputStream(redacted))) {
            byte[] pixels = document.getPages().get(1).getResources()
                    .getImages().get("Im1").getDecodedData();
            assertArrayEquals(new byte[]{0, (byte) 255, 2},
                    java.util.Arrays.copyOfRange(pixels, 3, 6),
                    "pixels outside the redaction must remain unchanged");
            assertFalse(contains(pixels, ORIGINAL_PIXELS));
        }
    }

    @Test
    void quadPointsRedactOnlyTheirImagePixels() throws Exception {
        try (Document document = new Document(new ByteArrayInputStream(createImagePdf()))) {
            Page page = document.getPages().get(1);
            RedactionAnnotation annotation = (RedactionAnnotation) page.getAnnotations().get(1);
            annotation.setQuadPoint(new org.aspose.pdf.Point[]{
                    new org.aspose.pdf.Point(0, 100), new org.aspose.pdf.Point(50, 100),
                    new org.aspose.pdf.Point(0, 50), new org.aspose.pdf.Point(50, 50),
                    new org.aspose.pdf.Point(50, 50), new org.aspose.pdf.Point(100, 50),
                    new org.aspose.pdf.Point(50, 0), new org.aspose.pdf.Point(100, 0)});
            annotation.redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            try (Document saved = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                assertArrayEquals(new byte[]{-1, -1, -1, 0, -1, 2, 3, 4, 5, -1, -1, -1},
                        saved.getPages().get(1).getResources().getImages().get("Im1").getDecodedData());
            }
        }
    }

    @Test
    void quadPointsPreserveVectorContentBetweenAreas() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.setMediaBox(new Rectangle(0, 0, 100, 100));
            page.appendToContentStream("1 0 0 rg 0 0 100 100 re f"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(0, 0, 100, 100));
            annotation.setFillColor(org.aspose.pdf.Color.getBlack());
            annotation.setQuadPoint(new org.aspose.pdf.Point[]{
                    new org.aspose.pdf.Point(0, 100), new org.aspose.pdf.Point(50, 100),
                    new org.aspose.pdf.Point(0, 50), new org.aspose.pdf.Point(50, 50),
                    new org.aspose.pdf.Point(50, 50), new org.aspose.pdf.Point(100, 50),
                    new org.aspose.pdf.Point(50, 0), new org.aspose.pdf.Point(100, 0)});
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream pdf = new ByteArrayOutputStream();
            document.save(pdf);
            try (Document saved = new Document(new ByteArrayInputStream(pdf.toByteArray()))) {
                ByteArrayOutputStream png = new ByteArrayOutputStream();
                new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                        .process(saved.getPages().get(1), png);
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(png.toByteArray()));
                assertEquals(0, image.getRGB(25, 25) & 0xffffff);
                assertEquals(0xff0000, image.getRGB(75, 25) & 0xffffff);
                assertEquals(0xff0000, image.getRGB(25, 75) & 0xffffff);
                assertEquals(0, image.getRGB(75, 75) & 0xffffff);
            }
        }
    }

    @Test
    void alphaImageRedactionMustRemoveCoveredPixelsFromSoftMask() throws Exception {
        Document sourceDocument = new Document();
        Page page = sourceDocument.getPages().add();
        PdfStream image = imageStream();
        PdfStream mask = new PdfStream(new byte[]{10, 20, 30, 40});
        mask.set(PdfName.TYPE, PdfName.of("XObject"));
        mask.set(PdfName.SUBTYPE, PdfName.of("Image"));
        mask.set(PdfName.of("Width"), PdfInteger.valueOf(2));
        mask.set(PdfName.of("Height"), PdfInteger.valueOf(2));
        mask.set(PdfName.of("BitsPerComponent"), PdfInteger.valueOf(8));
        mask.set(PdfName.of("ColorSpace"), PdfName.of("DeviceGray"));
        image.set(PdfName.of("SMask"), mask);
        PdfDictionary xObjects = new PdfDictionary();
        xObjects.set(PdfName.of("Im1"), image);
        PdfDictionary resources = new PdfDictionary();
        resources.set(PdfName.of("XObject"), xObjects);
        page.getPdfDictionary().set(PdfName.RESOURCES, resources);
        page.appendToContentStream("q 100 0 0 100 0 0 cm /Im1 Do Q"
                .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        page.getAnnotations().add(new RedactionAnnotation(page, new Rectangle(0, 0, 100, 100)));
        ByteArrayOutputStream source = new ByteArrayOutputStream();
        sourceDocument.save(source);
        sourceDocument.close();

        byte[] redacted;
        try (Document document = new Document(new ByteArrayInputStream(source.toByteArray()))) {
            ((RedactionAnnotation) document.getPages().get(1).getAnnotations().get(1)).redact();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            redacted = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(redacted))) {
            PdfStream result = document.getPages().get(1).getResources().getImages().get("Im1").getPdfStream();
            PdfStream resultMask = resolveStream(result.get(PdfName.of("SMask")));
            assertFalse(contains(result.getDecodedData(), ORIGINAL_PIXELS));
            assertFalse(contains(resultMask.getDecodedData(), new byte[]{10, 20, 30, 40}));
        }
    }

    @Test
    void sharedImageRedactionCopiesOnlySelectedPlacement() throws Exception {
        byte[] source = createSharedImagePdf();
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            RedactionAnnotation annotation = (RedactionAnnotation)
                    document.getPages().get(1).getAnnotations().get(1);
            RedactionResult result = annotation.redact(new RedactionOptions());
            assertTrue(result.isSharedImageRetained());
            assertTrue(result.isSharedContentRetained());
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                PdfStream copy = resolveStream(saved.getPages().get(1).getResources().getXObjects().get("RedactedImage1"));
                PdfStream original = resolveStream(saved.getPages().get(2).getResources().getXObjects().get("Im1"));
                assertFalse(contains(copy.getDecodedData(), ORIGINAL_PIXELS));
                assertArrayEquals(ORIGINAL_PIXELS, original.getDecodedData());
            }
        }
    }

    @Test
    void sequentialImageRedactionsRemoveOriginalAfterLastUse() throws Exception {
        byte[] firstSaved;
        try (Document document = new Document(new ByteArrayInputStream(createSharedImagePdf()))) {
            RedactionAnnotation annotation = (RedactionAnnotation) document.getPages().get(1).getAnnotations().get(1);
            assertTrue(annotation.redact(new RedactionOptions()).isSharedImageRetained());
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            firstSaved = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(firstSaved))) {
            Page page = document.getPages().get(2);
            assertArrayEquals(ORIGINAL_PIXELS, page.getResources().getImages().get("Im1").getDecodedData());
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(0, 0, 100, 100));
            page.getAnnotations().add(annotation);
            assertFalse(annotation.redact(new RedactionOptions()).isSharedImageRetained());
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                for (Page savedPage : saved.getPages()) {
                    PdfDictionary objects = savedPage.getResources().getXObjects();
                    for (PdfName name : objects.keySet()) {
                        PdfStream image = resolveStream(objects.get(name));
                        assertFalse(contains(image.getDecodedData(), ORIGINAL_PIXELS));
                    }
                }
            }
        }
    }

    @Test
    void sharedImageOnSamePageLeavesSecondPlacementUnchanged() throws Exception {
        try (Document document = new Document(new ByteArrayInputStream(createImagePdf()))) {
            Page page = document.getPages().get(1);
            page.appendToContentStream("q 100 0 0 100 200 0 cm /Im1 Do Q"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            RedactionAnnotation annotation = (RedactionAnnotation) page.getAnnotations().get(1);
            assertTrue(annotation.redact(new RedactionOptions()).isSharedImageRetained());
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                PdfDictionary objects = saved.getPages().get(1).getResources().getXObjects();
                assertArrayEquals(ORIGINAL_PIXELS, resolveStream(objects.get("Im1")).getDecodedData());
                assertFalse(contains(resolveStream(objects.get("RedactedImage1")).getDecodedData(), ORIGINAL_PIXELS));
            }
        }
    }

    @Test
    void imageReferencedOutsidePageResourcesIsCopied() throws Exception {
        try (Document document = new Document(new ByteArrayInputStream(createImagePdf()))) {
            Page page = document.getPages().get(1);
            PdfStream image = page.getResources().getImages().get("Im1").getPdfStream();
            document.getCatalog().set(PdfName.of("OtherImageUse"), image);
            RedactionAnnotation annotation = (RedactionAnnotation) page.getAnnotations().get(1);
            assertTrue(annotation.redact(new RedactionOptions()).isSharedImageRetained());
            assertArrayEquals(ORIGINAL_PIXELS, image.getDecodedData());
            assertEquals(0, page.getAnnotations().getCount());
        }
    }

    @Test
    void sharedSoftMaskIsCopiedAndOriginalIsPreserved() throws Exception {
        try (Document document = new Document(new ByteArrayInputStream(createImagePdf()))) {
            Page page = document.getPages().get(1);
            PdfStream image = page.getResources().getImages().get("Im1").getPdfStream();
            byte[] alpha = {10, 20, 30, 40};
            PdfStream mask = new PdfStream(alpha.clone());
            mask.set(PdfName.SUBTYPE, PdfName.of("Image"));
            mask.set(PdfName.of("Width"), PdfInteger.valueOf(2));
            mask.set(PdfName.of("Height"), PdfInteger.valueOf(2));
            mask.set(PdfName.of("BitsPerComponent"), PdfInteger.valueOf(8));
            mask.set(PdfName.of("ColorSpace"), PdfName.of("DeviceGray"));
            image.set(PdfName.of("SMask"), mask);
            document.getCatalog().set(PdfName.of("OtherMaskUse"), mask);
            RedactionAnnotation annotation = (RedactionAnnotation) page.getAnnotations().get(1);
            assertTrue(annotation.redact(new RedactionOptions()).isSharedImageRetained());
            assertArrayEquals(ORIGINAL_PIXELS, image.getDecodedData());
            assertArrayEquals(alpha, mask.getDecodedData());
            PdfStream copy = resolveStream(page.getResources().getXObjects().get("RedactedImage1"));
            PdfStream copiedMask = resolveStream(copy.get(PdfName.of("SMask")));
            assertArrayEquals(new byte[]{0, 0, 0, 0}, copiedMask.getDecodedData());
            assertEquals(0, page.getAnnotations().getCount());
        }
    }

    @Test
    void unreadablePageContentMustFailBeforeEditingImages() throws Exception {
        try (Document document = new Document(new ByteArrayInputStream(createImagePdf()))) {
            Page page = document.getPages().get(1);
            PdfArray contents = new PdfArray();
            contents.add(page.getPdfDictionary().get(PdfName.CONTENTS));
            PdfStream broken = new PdfStream(new byte[]{1, 2, 3, 4});
            broken.setFilter(PdfName.FLATE_DECODE);
            contents.add(broken);
            page.getPdfDictionary().set(PdfName.CONTENTS, contents);
            RedactionAnnotation annotation = (RedactionAnnotation) page.getAnnotations().get(1);
            assertThrows(IllegalStateException.class, annotation::redact);
            assertArrayEquals(ORIGINAL_PIXELS, page.getResources().getImages().get("Im1").getDecodedData());
            assertEquals(1, page.getAnnotations().getCount());
        }
    }

    @Test
    void unreadableIntersectingFormMustFailClosed() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            PdfDictionary images = new PdfDictionary();
            images.set(PdfName.of("Im1"), imageStream());
            PdfDictionary resources = new PdfDictionary();
            resources.set(PdfName.of("XObject"), images);
            PdfStream broken = new PdfStream(new byte[]{1, 2, 3, 4});
            broken.setFilter(PdfName.FLATE_DECODE);
            broken.set(PdfName.SUBTYPE, PdfName.of("Form"));
            broken.set(PdfName.of("BBox"), new Rectangle(0, 0, 100, 100).toPdfArray());
            broken.set(PdfName.RESOURCES, resources);
            PdfDictionary objects = new PdfDictionary();
            objects.set(PdfName.of("Fm1"), broken);
            PdfDictionary pageResources = new PdfDictionary();
            pageResources.set(PdfName.of("XObject"), objects);
            page.getPdfDictionary().set(PdfName.RESOURCES, pageResources);
            page.appendToContentStream("/Fm1 Do".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(0, 0, 100, 100));
            page.getAnnotations().add(annotation);
            assertThrows(IllegalStateException.class, annotation::redact);
            assertEquals(1, page.getAnnotations().getCount());
        }
    }

    @Test
    void formXObjectMustFailClosed() throws Exception {
        byte[] source = createUnsupportedDoPdf("/Fm1", "Form");
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            RedactionAnnotation annotation = (RedactionAnnotation)
                    document.getPages().get(1).getAnnotations().get(1);
            assertThrows(IllegalStateException.class, annotation::redact);
        }
    }

    @Test
    void fullyRemovedTextInSingleUseFormDoesNotRemainInSavedStream() throws Exception {
        try (Document document = textFormDocument(false)) {
            Page page = document.getPages().get(1);
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(0, 0, 100, 100));
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document reopened = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                PdfStream form = resolveStream(reopened.getPages().get(1).getResources().getXObjects().get("Fm1"));
                assertFalse(contains(form.getDecodedData(), "SECRET".getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
                org.aspose.pdf.text.TextAbsorber absorber = new org.aspose.pdf.text.TextAbsorber();
                absorber.visit(reopened.getPages().get(1));
                assertFalse(absorber.getText().contains("SECRET"));
            }
        }
    }

    @Test
    void sharedTextFormMustNotBeRedactedInAnotherPlacement() throws Exception {
        try (Document document = textFormDocument(true)) {
            Page page = document.getPages().get(1);
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(0, 0, 100, 100));
            page.getAnnotations().add(annotation);
            assertThrows(IllegalStateException.class, annotation::redact);
            PdfStream form = resolveStream(page.getResources().getXObjects().get("Fm1"));
            assertTrue(contains(form.getDecodedData(), "SECRET".getBytes(java.nio.charset.StandardCharsets.US_ASCII)),
                    "a rejected redaction must restore the shared form");
        }
    }

    @Test
    void completelyCoveredSimpleFormIsScrubbedFromSavedDocument() throws Exception {
        try (Document document = textFormDocument(false)) {
            Page page = document.getPages().get(1);
            PdfStream form = resolveStream(page.getResources().getXObjects().get("Fm1"));
            form.setDecodedData("0 0 0 rg 0 0 0 RG BT /F1 12 Tf 10 20 Td (SECRET) Tj ET 0 0 100 100 re f"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(0, 0, 100, 100));
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document reopened = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                PdfStream saved = resolveStream(reopened.getPages().get(1).getResources().getXObjects().get("Fm1"));
                assertEquals(0, saved.getDecodedData().length);
                assertFalse(contains(output.toByteArray(), "SECRET".getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
            }
        }
    }

    @Test
    void partialRectangleInSingleUseFormIsRewrittenAndPreservesUncoveredPaint() throws Exception {
        try (Document document = textFormDocument(false)) {
            Page page = document.getPages().get(1);
            page.setMediaBox(new Rectangle(0, 0, 100, 100));
            PdfStream form = resolveStream(page.getResources().getXObjects().get("Fm1"));
            form.setDecodedData("q 1 0 0 rg 0 0 100 100 re f Q"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(0, 0, 50, 100));
            annotation.setFillColor(org.aspose.pdf.Color.getBlack());
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                PdfStream rewritten = resolveStream(saved.getPages().get(1).getResources().getXObjects().get("Fm1"));
                String contents = new String(rewritten.getDecodedData(), java.nio.charset.StandardCharsets.US_ASCII);
                assertFalse(contents.contains("0 0 100 100 re"));
                ByteArrayOutputStream png = new ByteArrayOutputStream();
                new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                        .process(saved.getPages().get(1), png);
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(png.toByteArray()));
                assertEquals(0, image.getRGB(25, 50) & 0xffffff);
                assertEquals(0xff0000, image.getRGB(75, 50) & 0xffffff);
                assertEquals(0, saved.getPages().get(1).getAnnotations().getCount());
            }
        }
    }

    @Test
    void partialRectangleInSharedFormPreservesOtherUseAndReportsRetainedOriginal() throws Exception {
        try (Document document = textFormDocument(true)) {
            Page page = document.getPages().get(1);
            PdfStream form = resolveStream(page.getResources().getXObjects().get("Fm1"));
            byte[] original = "q 1 0 0 rg 0 0 100 100 re f Q"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            form.setDecodedData(original.clone());
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(0, 0, 50, 100));
            page.getAnnotations().add(annotation);
            RedactionResult result = annotation.redact(new RedactionOptions());
            assertTrue(result.isSharedFormRetained());
            assertEquals(java.util.Collections.singletonList(1), result.getAffectedPages());
            assertArrayEquals(original, form.getDecodedData());
            assertEquals(0, page.getAnnotations().getCount());
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                PdfDictionary objects = saved.getPages().get(1).getResources().getXObjects();
                assertArrayEquals(original, resolveStream(objects.get("Fm1")).getDecodedData());
                String copy = new String(resolveStream(objects.get("RedactedForm1")).getDecodedData(),
                        java.nio.charset.StandardCharsets.US_ASCII);
                assertFalse(copy.contains("0 0 100 100 re"));
                ByteArrayOutputStream png = new ByteArrayOutputStream();
                new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                        .process(saved.getPages().get(1), png);
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(png.toByteArray()));
                int y = image.getHeight() - 50;
                assertEquals(0xffffff, image.getRGB(25, y) & 0xffffff);
                assertEquals(0xff0000, image.getRGB(75, y) & 0xffffff);
                assertEquals(0xff0000, image.getRGB(225, y) & 0xffffff);
            }
        }
    }

    @Test
    void unsupportedAllUsesScopeDoesNotMutateDocument() throws Exception {
        try (Document document = textFormDocument(true)) {
            Page page = document.getPages().get(1);
            PdfStream form = resolveStream(page.getResources().getXObjects().get("Fm1"));
            byte[] original = form.getDecodedData().clone();
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(0, 0, 50, 100));
            page.getAnnotations().add(annotation);
            RedactionOptions options = new RedactionOptions();
            options.setSharedFormScope(SharedFormScope.ALL_USES);
            assertThrows(UnsupportedOperationException.class, () -> annotation.redact(options));
            assertArrayEquals(original, form.getDecodedData());
            assertEquals(1, page.getAnnotations().getCount());
        }
    }

    @Test
    void sequentialRedactionsOfSharedFormRemoveOriginalAfterLastUse() throws Exception {
        try (Document document = textFormDocument(false)) {
            Page first = document.getPages().get(1);
            PdfDictionary resources = first.getResources().getPdfDictionary();
            PdfStream form = resolveStream(first.getResources().getXObjects().get("Fm1"));
            form.setDecodedData("q 1 0 0 rg 0 0 100 100 re f Q"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            Page second = document.getPages().add();
            second.getPdfDictionary().set(PdfName.RESOURCES, resources);
            second.appendToContentStream("/Fm1 Do".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            RedactionAnnotation firstRedaction = new RedactionAnnotation(first, new Rectangle(0, 0, 50, 100));
            first.getAnnotations().add(firstRedaction);
            assertTrue(firstRedaction.redact(new RedactionOptions()).isSharedFormRetained());
            assertTrue(new String(form.getDecodedData(), java.nio.charset.StandardCharsets.US_ASCII)
                    .contains("0 0 100 100 re"));
            ByteArrayOutputStream intermediate = new ByteArrayOutputStream();
            document.save(intermediate);
            try (Document firstSaved = new Document(new ByteArrayInputStream(intermediate.toByteArray()))) {
                PdfStream stillOriginal = resolveStream(firstSaved.getPages().get(2)
                        .getResources().getXObjects().get("Fm1"));
                assertTrue(new String(stillOriginal.getDecodedData(), java.nio.charset.StandardCharsets.US_ASCII)
                        .contains("0 0 100 100 re"));
                Page savedSecond = firstSaved.getPages().get(2);
                RedactionAnnotation secondRedaction = new RedactionAnnotation(savedSecond,
                        new Rectangle(0, 0, 50, 100));
                savedSecond.getAnnotations().add(secondRedaction);
                assertFalse(secondRedaction.redact(new RedactionOptions()).isSharedFormRetained());
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                firstSaved.save(output);
                try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                    for (Page page : saved.getPages()) {
                        PdfDictionary objects = page.getResources().getXObjects();
                        for (PdfName name : objects.keySet()) {
                            PdfStream savedForm = resolveStream(objects.get(name));
                            assertFalse(new String(savedForm.getDecodedData(), java.nio.charset.StandardCharsets.US_ASCII)
                                    .contains("0 0 100 100 re"));
                        }
                    }
                }
            }
        }
    }

    @Test
    void translatedFormRectangleIsCutInPageCoordinates() throws Exception {
        try (Document document = textFormDocument(false)) {
            Page page = document.getPages().get(1);
            page.setMediaBox(new Rectangle(0, 0, 150, 150));
            PdfStream form = resolveStream(page.getResources().getXObjects().get("Fm1"));
            form.setDecodedData("q 1 0 0 rg 0 0 100 100 re f Q"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            PdfArray transform = new PdfArray();
            for (int value : new int[]{1, 0, 0, 1, 10, 20}) transform.add(PdfInteger.valueOf(value));
            form.set(PdfName.of("Matrix"), transform);
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(10, 20, 60, 120));
            annotation.setFillColor(org.aspose.pdf.Color.getBlack());
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
                ByteArrayOutputStream png = new ByteArrayOutputStream();
                new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                        .process(saved.getPages().get(1), png);
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(png.toByteArray()));
                assertEquals(0, image.getRGB(35, 80) & 0xffffff);
                assertEquals(0xff0000, image.getRGB(85, 80) & 0xffffff);
            }
        }
    }

    @Test
    void unsupportedPageContentDoesNotApplyPreparedFormEdit() throws Exception {
        try (Document document = textFormDocument(false)) {
            Page page = document.getPages().get(1);
            PdfStream form = resolveStream(page.getResources().getXObjects().get("Fm1"));
            byte[] original = "q 1 0 0 rg 0 0 100 100 re f Q"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
            form.setDecodedData(original.clone());
            page.appendToContentStream("/Unsupported sh".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(0, 0, 50, 100));
            page.getAnnotations().add(annotation);
            assertThrows(IllegalStateException.class, annotation::redact);
            assertArrayEquals(original, form.getDecodedData());
            assertEquals(1, page.getAnnotations().getCount());
        }
    }

    @Test
    void coveredFormWithInheritedColorsStillFailsClosed() throws Exception {
        try (Document document = textFormDocument(false)) {
            Page page = document.getPages().get(1);
            PdfStream form = resolveStream(page.getResources().getXObjects().get("Fm1"));
            form.setDecodedData("0 0 100 100 re f".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(0, 0, 100, 100));
            page.getAnnotations().add(annotation);
            assertThrows(IllegalStateException.class, annotation::redact);
        }
    }

    private static Document textFormDocument(boolean repeat) throws Exception {
        Document document = new Document();
        Page page = document.getPages().add();
        PdfDictionary font = new PdfDictionary();
        font.set(PdfName.TYPE, PdfName.of("Font"));
        font.set(PdfName.SUBTYPE, PdfName.of("Type1"));
        font.set(PdfName.of("BaseFont"), PdfName.of("Helvetica"));
        PdfDictionary fonts = new PdfDictionary();
        fonts.set(PdfName.of("F1"), font);
        PdfDictionary formResources = new PdfDictionary();
        formResources.set(PdfName.of("Font"), fonts);
        PdfStream form = new PdfStream("BT /F1 12 Tf 10 20 Td (SECRET) Tj ET"
                .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        form.set(PdfName.SUBTYPE, PdfName.of("Form"));
        form.set(PdfName.of("BBox"), new Rectangle(0, 0, 100, 100).toPdfArray());
        form.set(PdfName.RESOURCES, formResources);
        PdfDictionary objects = new PdfDictionary();
        objects.set(PdfName.of("Fm1"), form);
        PdfDictionary resources = new PdfDictionary();
        resources.set(PdfName.of("XObject"), objects);
        page.getPdfDictionary().set(PdfName.RESOURCES, resources);
        String content = "/Fm1 Do" + (repeat ? " q 1 0 0 1 200 0 cm /Fm1 Do Q" : "");
        page.appendToContentStream(content.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        return document;
    }

    @Test
    void distantFormDoesNotPreventSecureImageRedaction() throws Exception {
        try (Document document = new Document(new ByteArrayInputStream(createImagePdf()))) {
            Page page = document.getPages().get(1);
            PdfStream form = new PdfStream("0 0 10 10 re f".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            form.set(PdfName.SUBTYPE, PdfName.of("Form"));
            form.set(PdfName.of("BBox"), new Rectangle(0, 0, 10, 10).toPdfArray());
            page.getResources().getXObjects().set(PdfName.of("Fm1"), form);
            page.appendToContentStream("q 1 0 0 1 200 200 cm /Fm1 Do Q"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            ((RedactionAnnotation) page.getAnnotations().get(1)).redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            assertFalse(contains(out.toByteArray(), ORIGINAL_PIXELS));
        }
    }

    @Test
    void textFormWithDistantGlyphOutlinesDoesNotBlockImageRedaction() throws Exception {
        try (Document document = imageWithCompositeTextForm(0)) {
            Page page = document.getPages().get(1);
            ((RedactionAnnotation) page.getAnnotations().get(1)).redact();
            PdfStream form = resolveStream(page.getResources().getXObjects().get("Fm1"));
            assertTrue(new String(form.getDecodedData(), java.nio.charset.StandardCharsets.US_ASCII).contains("Tj"));
            assertFalse(contains(page.getResources().getImages().get("Im1").getDecodedData(), ORIGINAL_PIXELS));
        }
    }

    @Test
    void textFormWithOverlappingHeightButDistantGlyphsIsPreserved() throws Exception {
        try (Document document = imageWithCompositeTextForm(65)) {
            Page page = document.getPages().get(1);
            PdfStream form = resolveStream(page.getResources().getXObjects().get("Fm1"));
            byte[] original = form.getDecodedData().clone();
            ((RedactionAnnotation) page.getAnnotations().get(1)).redact();
            assertArrayEquals(original, form.getDecodedData());
            assertFalse(contains(page.getResources().getImages().get("Im1").getDecodedData(), ORIGINAL_PIXELS));
        }
    }

    private static Document imageWithCompositeTextForm(int y) throws Exception {
        Document document = new Document(new ByteArrayInputStream(createImagePdf(new Rectangle(0, 50, 50, 100))));
        Page page = document.getPages().get(1);
        byte[] fontBytes;
        try (java.io.InputStream input = SecureRedactionImageTest.class.getResourceAsStream(
                "/wpt-css/css/css-fonts/resources/markA.ttf")) {
            assertNotNull(input);
            fontBytes = input.readAllBytes();
        }
        org.aspose.pdf.engine.font.ttf.TrueTypeReader reader =
                new org.aspose.pdf.engine.font.ttf.TrueTypeReader(fontBytes);
        int gid = reader.getGlyphId('A');
        assertTrue(gid > 0);
        assertFalse(reader.getGlyphPath(gid).getBounds2D().isEmpty());
        PdfDictionary descriptor = new PdfDictionary();
        descriptor.set(PdfName.of("FontFile2"), new PdfStream(fontBytes));
        PdfDictionary cid = new PdfDictionary();
        cid.set(PdfName.SUBTYPE, PdfName.of("CIDFontType2"));
        cid.set(PdfName.of("FontDescriptor"), descriptor);
        PdfArray descendants = new PdfArray();
        descendants.add(cid);
        PdfDictionary type0 = new PdfDictionary();
        type0.set(PdfName.SUBTYPE, PdfName.of("Type0"));
        type0.set(PdfName.of("Encoding"), PdfName.of("Identity-H"));
        type0.set(PdfName.of("DescendantFonts"), descendants);
        PdfDictionary fonts = new PdfDictionary();
        fonts.set(PdfName.of("F1"), type0);
        PdfDictionary resources = new PdfDictionary();
        resources.set(PdfName.of("Font"), fonts);
        String content = String.format(java.util.Locale.ROOT, "BT /F1 12 Tf 1 0 0 1 70 %d Tm <%04X> Tj ET", y, gid);
        PdfStream form = new PdfStream(content.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        form.set(PdfName.SUBTYPE, PdfName.of("Form"));
        form.set(PdfName.of("BBox"), new Rectangle(0, 0, 100, 100).toPdfArray());
        form.set(PdfName.RESOURCES, resources);
        page.getResources().getXObjects().set(PdfName.of("Fm1"), form);
        page.appendToContentStream("/Fm1 Do".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        return document;
    }

    @Test
    void imageInsideFormIsRedactedFromTheSavedPdf() throws Exception {
        byte[] source;
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            PdfDictionary images = new PdfDictionary();
            images.set(PdfName.of("Im1"), imageStream());
            PdfDictionary formResources = new PdfDictionary();
            formResources.set(PdfName.of("XObject"), images);
            PdfStream form = new PdfStream("q 100 0 0 100 0 0 cm /Im1 Do Q"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            form.set(PdfName.SUBTYPE, PdfName.of("Form"));
            form.set(PdfName.of("BBox"), new Rectangle(0, 0, 100, 100).toPdfArray());
            form.set(PdfName.RESOURCES, formResources);
            PdfDictionary objects = new PdfDictionary();
            objects.set(PdfName.of("Fm1"), form);
            PdfDictionary resources = new PdfDictionary();
            resources.set(PdfName.of("XObject"), objects);
            page.getPdfDictionary().set(PdfName.RESOURCES, resources);
            page.appendToContentStream("/Fm1 Do".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            page.getAnnotations().add(new RedactionAnnotation(page, new Rectangle(0, 0, 100, 100)));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            source = out.toByteArray();
        }
        byte[] redacted;
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            ((RedactionAnnotation) document.getPages().get(1).getAnnotations().get(1)).redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            redacted = out.toByteArray();
        }
        assertFalse(contains(redacted, ORIGINAL_PIXELS));
        try (Document document = new Document(new ByteArrayInputStream(redacted))) {
            PdfStream form = resolveStream(document.getPages().get(1).getResources().getXObjects().get("Fm1"));
            PdfDictionary resources = form.getDictionary("Resources");
            PdfDictionary objects = resources.getDictionary("XObject");
            assertFalse(contains(resolveStream(objects.get("Im1")).getDecodedData(), ORIGINAL_PIXELS));
        }
    }

    @Test
    void vectorContentMustFailClosed() throws Exception {
        byte[] source = createUnsupportedVectorPdf();
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            RedactionAnnotation annotation = (RedactionAnnotation)
                    document.getPages().get(1).getAnnotations().get(1);
            assertThrows(IllegalStateException.class, annotation::redact);
        }
    }

    @Test
    void filledRectangleIsSplitAndRemovedUnderRedaction() throws Exception {
        byte[] result;
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.setMediaBox(new Rectangle(0, 0, 100, 100));
            page.appendToContentStream("1 0 0 rg 0 0 100 100 re f"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(25, 25, 75, 75));
            annotation.setFillColor(org.aspose.pdf.Color.getBlack());
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            result = out.toByteArray();
        }
        try (Document saved = new Document(new ByteArrayInputStream(result))) {
            Page page = saved.getPages().get(1);
            int originalPaths = 0;
            int rectangleCount = 0;
            for (org.aspose.pdf.Operator op : page.getContents()) {
                if (op instanceof org.aspose.pdf.operators.Re) {
                    rectangleCount++;
                    org.aspose.pdf.operators.Re path = (org.aspose.pdf.operators.Re) op;
                    if (path.getX() == 0 && path.getY() == 0
                            && path.getWidth() == 100 && path.getHeight() == 100) originalPaths++;
                }
            }
            assertEquals(0, originalPaths, "the original rectangle must not remain in the stream");
            assertEquals(5, rectangleCount, "four remaining pieces and one overlay must be serialized");
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72)).process(page, png);
            java.awt.image.BufferedImage rendered = javax.imageio.ImageIO.read(new ByteArrayInputStream(png.toByteArray()));
            assertEquals(0xff0000, rendered.getRGB(10, 10) & 0xffffff);
            assertEquals(0, rendered.getRGB(50, 50) & 0xffffff);
        }
    }

    @Test
    void filledComplexPathIsRewrittenOutsideRedaction() throws Exception {
        byte[] result;
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.setMediaBox(new Rectangle(0, 0, 100, 100));
            page.appendToContentStream("1 0 0 rg 0 0 m 100 0 l 100 100 l 0 100 l h f"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(25, 25, 75, 75));
            annotation.setFillColor(org.aspose.pdf.Color.getBlack());
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            result = out.toByteArray();
        }
        try (Document saved = new Document(new ByteArrayInputStream(result))) {
            Page page = saved.getPages().get(1);
            StringBuilder ops = new StringBuilder();
            for (org.aspose.pdf.Operator op : page.getContents()) ops.append(op).append('\n');
            assertFalse(ops.toString().contains("0 0 m\n100 0 l\n100 100 l\n0 100 l\nh"));
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72)).process(page, png);
            java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(png.toByteArray()));
            assertEquals(0xff0000, image.getRGB(10, 10) & 0xffffff);
            assertEquals(0, image.getRGB(50, 50) & 0xffffff);
        }
    }

    @Test
    void unpaintedClipAndDistantTransformedPathDoNotBlockRedaction() throws Exception {
        byte[] source = createImagePdf(new Rectangle(0, 0, 100, 100),
                "q 0 0 100 100 re W n 1 0 0 1 200 200 cm 0 0 10 10 re f Q\n");
        byte[] result;
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            ((RedactionAnnotation) document.getPages().get(1).getAnnotations().get(1)).redact();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            document.save(output);
            result = output.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(result))) {
            byte[] pixels = document.getPages().get(1).getResources()
                    .getImages().get("Im1").getDecodedData();
            assertFalse(contains(pixels, ORIGINAL_PIXELS));
        }
        assertFalse(contains(result, ORIGINAL_PIXELS));
    }

    @Test
    void transformedOverlappingPathStillFailsClosed() throws Exception {
        byte[] source = createImagePdf(new Rectangle(0, 0, 100, 100),
                "q 1 0 0 1 -200 -200 cm 200 200 m 210 200 l 210 210 l h W f Q\n");
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            RedactionAnnotation annotation = (RedactionAnnotation)
                    document.getPages().get(1).getAnnotations().get(1);
            assertThrows(IllegalStateException.class, annotation::redact);
            assertArrayEquals(ORIGINAL_PIXELS, document.getPages().get(1).getResources()
                    .getImages().get("Im1").getDecodedData());
        }
    }

    @Test
    void distantStrokeDoesNotPreventSecureImageRedaction() throws Exception {
        byte[] source = createImagePdf(new Rectangle(0, 0, 100, 100),
                "q 2 w 200 200 m 220 220 l S Q\n");
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            ((RedactionAnnotation) document.getPages().get(1).getAnnotations().get(1)).redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            assertFalse(contains(out.toByteArray(), ORIGINAL_PIXELS));
        }
    }

    @Test
    void disjointTriangleWithOverlappingBoundsDoesNotBlockRedaction() throws Exception {
        byte[] source = createImagePdf(new Rectangle(0, 0, 100, 100),
                "90 150 m 150 90 l 150 150 l h f\n");
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            ((RedactionAnnotation) document.getPages().get(1).getAnnotations().get(1)).redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            assertFalse(contains(out.toByteArray(), ORIGINAL_PIXELS));
        }
    }

    @Test
    void wideStrokeNearRedactionStillFailsClosed() throws Exception {
        byte[] source = createImagePdf(new Rectangle(0, 0, 100, 100),
                "q [5 5] 0 d 20 w 105 10 m 105 90 l S Q\n");
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            RedactionAnnotation annotation = (RedactionAnnotation)
                    document.getPages().get(1).getAnnotations().get(1);
            assertThrows(IllegalStateException.class, annotation::redact);
            assertArrayEquals(ORIGINAL_PIXELS, document.getPages().get(1).getResources()
                    .getImages().get("Im1").getDecodedData());
        }
    }

    @Test
    void frameStrokeWhoseBoundingBoxContainsRedactionIsPreserved() throws Exception {
        byte[] source = createImagePdf(new Rectangle(0, 0, 100, 100),
                "q 1 w -50 -50 200 200 re S Q\n");
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            ((RedactionAnnotation) document.getPages().get(1).getAnnotations().get(1)).redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            assertFalse(contains(out.toByteArray(), ORIGINAL_PIXELS));
            try (Document saved = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                boolean frame = false;
                for (org.aspose.pdf.Operator op : saved.getPages().get(1).getContents()) {
                    if (op instanceof org.aspose.pdf.operators.Re) {
                        org.aspose.pdf.operators.Re re = (org.aspose.pdf.operators.Re) op;
                        frame |= re.getX() == -50 && re.getY() == -50 && re.getWidth() == 200;
                    }
                }
                assertTrue(frame, "the frame outside the redaction must remain");
            }
        }
    }

    @Test
    void combinedFillAndStrokeCannotLeaveIntersectingFill() throws Exception {
        byte[] source = createImagePdf(new Rectangle(0, 0, 100, 100),
                "q 1 w -50 -50 200 200 re B Q\n");
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            Page page = document.getPages().get(1);
            RedactionAnnotation annotation = (RedactionAnnotation) page.getAnnotations().get(1);
            assertThrows(IllegalStateException.class, annotation::redact);
            assertArrayEquals(ORIGINAL_PIXELS, page.getResources().getImages().get("Im1").getDecodedData());
        }
    }

    @Test
    void implicitClosingStrokeIsCheckedForIntersection() throws Exception {
        byte[] source = createImagePdf(new Rectangle(0, 0, 100, 100),
                "q [5 5] 0 d 1 w -50 -50 m 150 -50 l 150 150 l s Q\n");
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            RedactionAnnotation annotation = (RedactionAnnotation)
                    document.getPages().get(1).getAnnotations().get(1);
            assertThrows(IllegalStateException.class, annotation::redact);
        }
    }

    @Test
    void partiallyRedactedSolidStrokeIsRewrittenOutsideArea() throws Exception {
        try (Document document = new Document()) {
            Page page = document.getPages().add();
            page.setMediaBox(new Rectangle(0, 0, 100, 100));
            page.appendToContentStream("1 0 0 RG 10 w 0 50 m 100 50 l S"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            RedactionAnnotation annotation = new RedactionAnnotation(page, new Rectangle(40, 40, 60, 60));
            annotation.setFillColor(org.aspose.pdf.Color.getBlack());
            page.getAnnotations().add(annotation);
            annotation.redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            try (Document saved = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                StringBuilder ops = new StringBuilder();
                for (org.aspose.pdf.Operator op : saved.getPages().get(1).getContents()) ops.append(op).append('\n');
                assertFalse(ops.toString().contains("0 50 m\n100 50 l\nS"));
                ByteArrayOutputStream png = new ByteArrayOutputStream();
                new org.aspose.pdf.devices.PngDevice(new org.aspose.pdf.devices.Resolution(72))
                        .process(saved.getPages().get(1), png);
                java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new ByteArrayInputStream(png.toByteArray()));
                assertEquals(0xff0000, image.getRGB(20, 50) & 0xffffff);
                assertEquals(0, image.getRGB(50, 50) & 0xffffff);
                assertEquals(0xff0000, image.getRGB(80, 50) & 0xffffff);
            }
        }
    }

    @Test
    void strokeFullyInsideRedactionIsRemovedFromContent() throws Exception {
        byte[] source = createImagePdf(new Rectangle(0, 0, 100, 100),
                "q 1 w 25 25 m 50 50 l S Q\n");
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            ((RedactionAnnotation) document.getPages().get(1).getAnnotations().get(1)).redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            try (Document saved = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                for (org.aspose.pdf.Operator op : saved.getPages().get(1).getContents()) {
                    assertFalse(op instanceof org.aspose.pdf.operators.MoveTo,
                            "the redacted stroke path must not be recoverable");
                }
            }
        }
    }

    @Test
    void jpegRedactionReplacesEncodedImageAndPreservesUncoveredSamples() throws Exception {
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(2, 2,
                java.awt.image.BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0xffa52c19);
        image.setRGB(1, 0, 0xff33ba44);
        image.setRGB(0, 1, 0xff147dce);
        image.setRGB(1, 1, 0xffe1c121);
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        assertTrue(javax.imageio.ImageIO.write(image, "JPEG", jpeg));
        PdfStream stream = imageStream();
        stream.setEncodedData(jpeg.toByteArray());
        stream.setFilter(PdfName.of("DCTDecode"));
        byte[] source = createImagePdf(new Rectangle(0, 0, 50, 100), "", stream);
        byte[] redacted;
        byte[] before;
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            Page page = document.getPages().get(1);
            before = page.getResources().getImages().get("Im1").getDecodedData();
            ((RedactionAnnotation) page.getAnnotations().get(1)).redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            redacted = out.toByteArray();
        }
        try (Document document = new Document(new ByteArrayInputStream(redacted))) {
            PdfStream result = document.getPages().get(1).getResources().getImages().get("Im1").getPdfStream();
            byte[] pixels = result.getDecodedData();
            assertEquals("FlateDecode", result.getNameAsString("Filter"));
            assertArrayEquals(new byte[]{-1, -1, -1}, java.util.Arrays.copyOfRange(pixels, 0, 3));
            assertArrayEquals(java.util.Arrays.copyOfRange(before, 3, 6),
                    java.util.Arrays.copyOfRange(pixels, 3, 6));
        }
        assertFalse(contains(redacted, jpeg.toByteArray()));
    }

    @Test
    void monochromeImageRedactionChangesOnlyCoveredBits() throws Exception {
        PdfStream stream = imageStream();
        stream.set(PdfName.of("BitsPerComponent"), PdfInteger.valueOf(1));
        stream.set(PdfName.of("ColorSpace"), PdfName.of("DeviceGray"));
        stream.setEncodedData(new byte[]{0, 0});
        byte[] source = createImagePdf(new Rectangle(0, 0, 50, 100), "", stream);
        try (Document document = new Document(new ByteArrayInputStream(source))) {
            Page page = document.getPages().get(1);
            ((RedactionAnnotation) page.getAnnotations().get(1)).redact();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            try (Document saved = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                assertArrayEquals(new byte[]{(byte) 0x80, (byte) 0x80},
                        saved.getPages().get(1).getResources().getImages().get("Im1").getDecodedData());
            }
        }
    }

    @Test
    void stencilRedactionRemovesCoveredBitsForBothDecodeDirections() throws Exception {
        for (boolean inverted : new boolean[]{false, true}) {
            PdfStream stream = imageStream();
            stream.set(PdfName.of("ImageMask"), PdfBoolean.TRUE);
            stream.set(PdfName.of("BitsPerComponent"), PdfInteger.valueOf(1));
            stream.remove(PdfName.of("ColorSpace"));
            if (inverted) {
                PdfArray decode = new PdfArray();
                decode.add(PdfInteger.ONE);
                decode.add(PdfInteger.ZERO);
                stream.set(PdfName.of("Decode"), decode);
            }
            stream.setEncodedData(inverted ? new byte[]{-1, -1} : new byte[]{0, 0});
            byte[] source = createImagePdf(new Rectangle(0, 0, 50, 100), "", stream);
            try (Document document = new Document(new ByteArrayInputStream(source))) {
                Page page = document.getPages().get(1);
                ((RedactionAnnotation) page.getAnnotations().get(1)).redact();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                document.save(out);
                try (Document saved = new Document(new ByteArrayInputStream(out.toByteArray()))) {
                    byte value = inverted ? (byte) 0x7f : (byte) 0x80;
                    assertArrayEquals(new byte[]{value, value},
                            saved.getPages().get(1).getResources().getImages().get("Im1").getDecodedData());
                }
            }
        }
    }

    private static byte[] createImagePdf() throws Exception {
        return createImagePdf(new Rectangle(0, 0, 100, 100));
    }

    private static byte[] createImagePdf(Rectangle redaction) throws Exception {
        return createImagePdf(redaction, "");
    }

    private static byte[] createImagePdf(Rectangle redaction, String drawing) throws Exception {
        return createImagePdf(redaction, drawing, imageStream());
    }

    private static byte[] createImagePdf(Rectangle redaction, String drawing, PdfStream image) throws Exception {
        Document document = new Document();
        Page page = document.getPages().add();

        PdfDictionary xObjects = new PdfDictionary();
        xObjects.set(PdfName.of("Im1"), image);
        PdfDictionary resources = new PdfDictionary();
        resources.set(PdfName.of("XObject"), xObjects);
        page.getPdfDictionary().set(PdfName.RESOURCES, resources);
        page.appendToContentStream((drawing + "q 100 0 0 100 0 0 cm /Im1 Do Q")
                .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        page.getAnnotations().add(new RedactionAnnotation(page, redaction));

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        document.save(output);
        document.close();
        return output.toByteArray();
    }

    private static byte[] createSharedImagePdf() throws Exception {
        Document document = new Document();
        PdfStream image = imageStream();
        for (int i = 0; i < 2; i++) {
            Page page = document.getPages().add();
            PdfDictionary xObjects = new PdfDictionary();
            xObjects.set(PdfName.of("Im1"), image);
            PdfDictionary resources = new PdfDictionary();
            resources.set(PdfName.of("XObject"), xObjects);
            page.getPdfDictionary().set(PdfName.RESOURCES, resources);
            page.appendToContentStream("q 100 0 0 100 0 0 cm /Im1 Do Q"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            if (i == 0) {
                page.getAnnotations().add(new RedactionAnnotation(page,
                        new Rectangle(0, 0, 100, 100)));
            }
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        document.save(output);
        document.close();
        return output.toByteArray();
    }

    private static byte[] createUnsupportedDoPdf(String name, String subtype) throws Exception {
        Document document = new Document();
        Page page = document.getPages().add();
        PdfStream form = new PdfStream("q Q".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        form.set(PdfName.TYPE, PdfName.of("XObject"));
        form.set(PdfName.SUBTYPE, PdfName.of(subtype));
        form.set(PdfName.of("BBox"), new Rectangle(0, 0, 100, 100).toPdfArray());
        PdfDictionary xObjects = new PdfDictionary();
        xObjects.set(PdfName.of(name.substring(1)), form);
        PdfDictionary resources = new PdfDictionary();
        resources.set(PdfName.of("XObject"), xObjects);
        page.getPdfDictionary().set(PdfName.RESOURCES, resources);
        page.appendToContentStream(("q 100 0 0 100 0 0 cm " + name + " Do Q")
                .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        page.getAnnotations().add(new RedactionAnnotation(page, new Rectangle(0, 0, 100, 100)));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        document.save(output);
        document.close();
        return output.toByteArray();
    }

    private static byte[] createUnsupportedVectorPdf() throws Exception {
        Document document = new Document();
        Page page = document.getPages().add();
        page.appendToContentStream("0 0 m 100 0 l 100 100 l h W f"
                .getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        page.getAnnotations().add(new RedactionAnnotation(page, new Rectangle(0, 0, 100, 100)));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        document.save(output);
        document.close();
        return output.toByteArray();
    }

    private static PdfStream imageStream() {
        PdfStream image = new PdfStream(ORIGINAL_PIXELS);
        image.set(PdfName.TYPE, PdfName.of("XObject"));
        image.set(PdfName.SUBTYPE, PdfName.of("Image"));
        image.set(PdfName.of("Width"), PdfInteger.valueOf(2));
        image.set(PdfName.of("Height"), PdfInteger.valueOf(2));
        image.set(PdfName.of("BitsPerComponent"), PdfInteger.valueOf(8));
        image.set(PdfName.of("ColorSpace"), PdfName.of("DeviceRGB"));
        return image;
    }

    private static PdfStream resolveStream(PdfBase value) throws Exception {
        if (value instanceof PdfObjectReference) {
            value = ((PdfObjectReference) value).dereference();
        }
        assertTrue(value instanceof PdfStream);
        return (PdfStream) value;
    }

    private static boolean contains(byte[] haystack, byte[] needle) {
        outer:
        for (int i = 0; i <= haystack.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    private static int count(String haystack, String needle) {
        int count = 0;
        for (int offset = 0; (offset = haystack.indexOf(needle, offset)) >= 0;
             offset += needle.length()) {
            count++;
        }
        return count;
    }
}
