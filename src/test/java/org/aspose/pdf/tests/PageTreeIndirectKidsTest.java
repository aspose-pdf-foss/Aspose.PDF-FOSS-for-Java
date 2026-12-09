package org.aspose.pdf.tests;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import org.aspose.pdf.Document;
import org.aspose.pdf.ColorType;
import org.aspose.pdf.CryptoAlgorithm;
import org.aspose.pdf.Page;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfObjectKey;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;
import org.aspose.pdf.engine.writer.PDFWriter;
import org.aspose.pdf.operators.Fill;
import org.aspose.pdf.operators.Re;
import org.aspose.pdf.operators.SetRGBColor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Regression checks for indirect /Kids entries after page edits and serialization. */
class PageTreeIndirectKidsTest {
    @Test
    void appendAndInsertIntoOpenedDocumentWriteIndirectKids() throws Exception {
        byte[] input = nestedInput();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(input))) {
            doc.getPages().insert(1).setRotation(90);
            doc.getPages().add().setRotation(180);
            assertEquals(4, doc.getPages().getCount());
            doc.save(output);
        }
        try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals(4, saved.getPages().getCount());
            assertEquals(90, saved.getPages().get(1).getRotate());
            assertEquals(180, saved.getPages().get(4).getRotate());
            assertIndirectChildren(saved.getCatalog().get(PdfName.PAGES), 0);
        }
    }

    @Test
    void insertedNestedPageAndExistingPagesSurviveRepeatedEdits() throws Exception {
        ByteArrayOutputStream first = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(nestedInput()))) {
            doc.getPages().insert(2).setRotation(270);
            doc.save(first);
        }
        ByteArrayOutputStream second = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(first.toByteArray()))) {
            assertEquals(3, doc.getPages().getCount());
            assertEquals(270, doc.getPages().get(2).getRotate());
            assertIndirectChildren(doc.getCatalog().get(PdfName.PAGES), 0);
            doc.getPages().delete(1);
            doc.getPages().add();
            doc.save(second);
        }
        try (Document doc = new Document(new ByteArrayInputStream(second.toByteArray()))) {
            assertEquals(3, doc.getPages().getCount());
            assertEquals(270, doc.getPages().get(1).getRotate());
            assertIndirectChildren(doc.getCatalog().get(PdfName.PAGES), 0);
        }
    }

    @Test
    void newDocumentCanAppendInsertAndImportPages() throws Exception {
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        try (Document source = new Document(new ByteArrayInputStream(nestedInput()));
             Document destination = new Document()) {
            Page appended = destination.getPages().add();
            appended.setRotation(90);
            destination.getPages().insert(1).setRotation(180);
            destination.getPages().add(source.getPages().get(2));
            destination.save(result);
        }
        try (Document saved = new Document(new ByteArrayInputStream(result.toByteArray()))) {
            assertEquals(3, saved.getPages().getCount());
            assertEquals(180, saved.getPages().get(1).getRotate());
            assertEquals(90, saved.getPages().get(2).getRotate());
            assertIndirectChildren(saved.getCatalog().get(PdfName.PAGES), 0);
        }
    }

    @Test
    void inPlaceSavesRebindNewPageReferences(@TempDir Path directory) throws Exception {
        Path path = directory.resolve("nested.pdf");
        Files.write(path, nestedInput());
        try (Document doc = new Document(path.toString())) {
            doc.getPages().insert(1).setRotation(90);
            doc.save(path.toString());
            doc.getPages().add().setRotation(180);
            doc.save(path.toString());
        }
        try (Document doc = new Document(path.toString())) {
            assertEquals(4, doc.getPages().getCount());
            assertEquals(90, doc.getPages().get(1).getRotate());
            assertEquals(180, doc.getPages().get(4).getRotate());
            assertIndirectChildren(doc.getCatalog().get(PdfName.PAGES), 0);
        }
    }

    @Test
    void addingBlankPageKeepsOriginalRevisionForIncrementalSave() throws Exception {
        byte[] source = nestedInput();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            doc.getPages().add();
            doc.save(output);
        }
        byte[] saved = output.toByteArray();
        assertTrue(saved.length > source.length);
        assertArrayEquals(source, Arrays.copyOf(saved, source.length), "original revision must remain byte-for-byte intact");
        try (Document doc = new Document(new ByteArrayInputStream(saved))) {
            assertNotNull(doc.getTrailer().get(PdfName.of("Prev")));
            assertEquals(3, doc.getPages().getCount());
            assertIndirectChildren(doc.getCatalog().get(PdfName.PAGES), 0);
        }
    }

    @Test
    void addedPageContentSurvivesIncrementalSave() throws Exception {
        byte[] source = nestedInput();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(source))) {
            Page page = doc.getPages().add();
            page.getContents().add(new SetRGBColor(0.8, 0.1, 0.2));
            page.getContents().add(new Re(10, 10, 50, 50));
            page.getContents().add(new Fill());
            doc.save(output);
        }
        byte[] saved = output.toByteArray();
        assertArrayEquals(source, Arrays.copyOf(saved, source.length));
        try (Document doc = new Document(new ByteArrayInputStream(saved))) {
            assertEquals(3, doc.getPages().getCount());
            assertEquals(ColorType.Rgb, doc.getPages().get(3).getColorType());
            assertIndirectChildren(doc.getCatalog().get(PdfName.PAGES), 0);
        }
    }

    @Test
    void importedPagesIntoOpenedDocumentRemainIndirectAndOrdered() throws Exception {
        byte[] input = nestedInput();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document source = new Document(new ByteArrayInputStream(input));
             Document destination = new Document(new ByteArrayInputStream(input))) {
            source.getPages().get(1).setRotation(90);
            source.getPages().get(2).setRotation(180);
            destination.getPages().add(source.getPages().get(1));
            destination.getPages().insert(2, source.getPages().get(2));
            destination.save(output);
        }
        try (Document saved = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals(4, saved.getPages().getCount());
            assertEquals(180, saved.getPages().get(2).getRotate());
            assertEquals(90, saved.getPages().get(4).getRotate());
            assertIndirectChildren(saved.getCatalog().get(PdfName.PAGES), 0);
        }
    }

    @Test
    void addingPageToEncryptedDocumentPreservesRevisionAndEncryption() throws Exception {
        ByteArrayOutputStream encrypted = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            doc.getPages().add();
            doc.encrypt("reader-password", "owner-password", 0, CryptoAlgorithm.AESx128);
            doc.save(encrypted);
        }
        byte[] source = encrypted.toByteArray();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document doc = new Document(new ByteArrayInputStream(source), "owner-password")) {
            doc.getPages().add().setRotation(90);
            doc.save(output);
        }
        byte[] saved = output.toByteArray();
        assertArrayEquals(source, Arrays.copyOf(saved, source.length));
        try (Document doc = new Document(new ByteArrayInputStream(saved), "reader-password")) {
            assertEquals(2, doc.getPages().getCount());
            assertEquals(90, doc.getPages().get(2).getRotate());
            assertIndirectChildren(doc.getCatalog().get(PdfName.PAGES), 0);
        }
    }

    private static void assertIndirectChildren(PdfBase tree, int depth) throws IOException {
        assertTrue(depth < 32, "unexpected cyclic page tree");
        if (tree instanceof PdfObjectReference) tree = ((PdfObjectReference) tree).dereference();
        assertInstanceOf(PdfDictionary.class, tree);
        PdfDictionary node = (PdfDictionary) tree;
        if (!"Pages".equals(node.getNameAsString("Type"))) return;
        PdfBase value = node.get(PdfName.KIDS);
        if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
        assertInstanceOf(PdfArray.class, value);
        PdfArray kids = (PdfArray) value;
        for (int i = 0; i < kids.size(); i++) {
            PdfBase child = kids.get(i);
            assertInstanceOf(PdfObjectReference.class, child, "/Kids entries must be indirect (ISO 32000-1, Table 29)");
            assertIndirectChildren(child, depth + 1);
        }
    }

    private static byte[] nestedInput() throws IOException {
        PdfDictionary catalog = new PdfDictionary();
        catalog.set(PdfName.TYPE, PdfName.CATALOG);
        catalog.set(PdfName.PAGES, new PdfObjectReference(2, 0));
        PdfDictionary root = pagesNode(2, new int[]{3});
        PdfDictionary branch = pagesNode(2, new int[]{4, 5});
        branch.set(PdfName.PARENT, new PdfObjectReference(2, 0));
        PdfDictionary first = page(3);
        PdfDictionary second = page(3);
        PdfDictionary trailer = new PdfDictionary();
        trailer.set(PdfName.ROOT, new PdfObjectReference(1, 0));
        trailer.set(PdfName.SIZE, PdfInteger.valueOf(6));
        Map<PdfObjectKey, PdfBase> objects = new LinkedHashMap<>();
        objects.put(new PdfObjectKey(1, 0), catalog);
        objects.put(new PdfObjectKey(2, 0), root);
        objects.put(new PdfObjectKey(3, 0), branch);
        objects.put(new PdfObjectKey(4, 0), first);
        objects.put(new PdfObjectKey(5, 0), second);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new PDFWriter(out, 1.4f).write(trailer, objects);
        return out.toByteArray();
    }

    private static PdfDictionary pagesNode(int count, int[] children) {
        PdfDictionary node = new PdfDictionary();
        node.set(PdfName.TYPE, PdfName.PAGES);
        node.set(PdfName.COUNT, PdfInteger.valueOf(count));
        PdfArray kids = new PdfArray();
        for (int child : children) kids.add(new PdfObjectReference(child, 0));
        node.set(PdfName.KIDS, kids);
        return node;
    }

    private static PdfDictionary page(int parent) {
        PdfDictionary page = new PdfDictionary();
        page.set(PdfName.TYPE, PdfName.PAGE);
        page.set(PdfName.PARENT, new PdfObjectReference(parent, 0));
        PdfArray box = new PdfArray();
        for (int n : new int[]{0, 0, 200, 300}) box.add(PdfInteger.valueOf(n));
        page.set(PdfName.MEDIABOX, box);
        return page;
    }
}
