package org.aspose.pdf.sdm.docx;

import org.aspose.pdf.sdm.Figure;
import org.aspose.pdf.sdm.Heading;
import org.aspose.pdf.sdm.Paragraph;
import org.aspose.pdf.sdm.Resource;
import org.aspose.pdf.sdm.SdmBlock;
import org.aspose.pdf.sdm.SdmDocument;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/** Regression tests for sequential DOCX reader isolation. */
class DocxSdmReaderIsolationTest {

    private static final byte[] PRIVATE_BYTES =
            "CUSTOMER1_PRIVATE_BINARY_0123456789".getBytes(StandardCharsets.US_ASCII);

    @Test
    void reusedReaderMustNotResolveRelationsOrMediaFromPreviousPackage() throws Exception {
        byte[] docx1 = docxWithDrawing(true, null);
        byte[] docx2 = docxWithDrawing(false, null);

        DocxSdmReader reused = new DocxSdmReader();
        SdmDocument first = reused.read(docx1);
        assertEquals(1, first.getResources().size());
        assertArrayEquals(PRIVATE_BYTES, first.getResources().entries().values().iterator().next().getBytes());

        SdmDocument second = reused.read(new ByteArrayInputStream(docx2));
        assertEquals(0, second.getResources().size(), "DOCX2 must not inherit DOCX1 media");
        assertNoPrivatePayload(second);

        SdmDocument fresh = new DocxSdmReader().read(docx2);
        assertEquals(0, fresh.getResources().size());
        assertNoPrivatePayload(fresh);
    }

    @Test
    void reusedReaderMustNotLeakStylesAfterInputStreamOrFailedRead() throws Exception {
        byte[] styled = docxWithDrawing(false, "CustomTitle");
        byte[] plain = docxWithDrawing(false, null);
        byte[] invalid = "not-a-docx".getBytes(StandardCharsets.US_ASCII);

        DocxSdmReader reader = new DocxSdmReader();
        assertThrows(java.io.IOException.class, () -> reader.read(invalid));
        SdmDocument first = reader.read(new ByteArrayInputStream(styled));
        assertTrue(first.getChildren().get(0) instanceof Heading);

        SdmDocument second = reader.read(new ByteArrayInputStream(plain));
        assertTrue(second.getChildren().get(0) instanceof Paragraph,
                "DOCX without styles must not inherit a heading style");
        assertNoPrivatePayload(second);
    }

    @Test
    void reusedReaderMustResetStateForAnEmptyPackage() throws Exception {
        DocxSdmReader reader = new DocxSdmReader();
        assertEquals(1, reader.read(docxWithDrawing(true, null)).getResources().size());
        SdmDocument empty = reader.read(emptyDocx());
        assertEquals(0, empty.getResources().size());
        assertTrue(empty.getChildren().isEmpty());
    }

    private static void assertNoPrivatePayload(SdmDocument document) {
        for (Resource resource : document.getResources().entries().values()) {
            assertFalse(java.util.Arrays.equals(PRIVATE_BYTES, resource.getBytes()));
            assertFalse(new String(resource.getBytes(), StandardCharsets.ISO_8859_1)
                    .contains("CUSTOMER1_PRIVATE"));
        }
        for (SdmBlock block : document.getChildren()) {
            assertFalse(block instanceof Figure && document.getResources().size() > 0,
                    "DOCX2 must not contain a leaked figure resource");
        }
    }

    private static byte[] docxWithDrawing(boolean includeMedia, String paragraphStyle)
            throws Exception {
        String styleXml = paragraphStyle == null ? null : stylesXml();
        String pPr = paragraphStyle == null ? "" : "<w:pPr><w:pStyle w:val=\"CustomTitle\"/></w:pPr>";
        String documentXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\""
                + " xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\""
                + " xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\""
                + " xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\""
                + " xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                + "<w:body><w:p>" + pPr
                + "<w:r><w:t>Customer text</w:t>" + drawingXml() + "</w:r>"
                + "</w:p><w:sectPr/></w:body></w:document>";

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            put(zip, "word/document.xml", documentXml.getBytes(StandardCharsets.UTF_8));
            if (styleXml != null) {
                put(zip, "word/styles.xml", styleXml.getBytes(StandardCharsets.UTF_8));
            }
            if (includeMedia) {
                put(zip, "word/_rels/document.xml.rels", relsXml().getBytes(StandardCharsets.UTF_8));
                put(zip, "word/media/private.png", PRIVATE_BYTES);
            }
        }
        return output.toByteArray();
    }

    private static String drawingXml() {
        return "<w:drawing><wp:inline><wp:extent cx=\"12700\" cy=\"12700\"/>"
                + "<a:graphic><a:graphicData><pic:pic><pic:blipFill>"
                + "<a:blip r:embed=\"rId9\"/>"
                + "</pic:blipFill></pic:pic></a:graphicData></a:graphic>"
                + "</wp:inline></w:drawing>";
    }

    private static String relsXml() {
        return "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId9\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\""
                + " Target=\"media/private.png\"/>"
                + "</Relationships>";
    }

    private static String stylesXml() {
        return "<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<w:style w:type=\"paragraph\" w:styleId=\"CustomTitle\">"
                + "<w:name w:val=\"Heading 1\"/></w:style></w:styles>";
    }

    private static byte[] emptyDocx() throws Exception {
        String xml = "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<w:body><w:sectPr/></w:body></w:document>";
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            put(zip, "word/document.xml", xml.getBytes(StandardCharsets.UTF_8));
        }
        return output.toByteArray();
    }

    private static void put(ZipOutputStream zip, String name, byte[] bytes) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(bytes);
        zip.closeEntry();
    }
}
