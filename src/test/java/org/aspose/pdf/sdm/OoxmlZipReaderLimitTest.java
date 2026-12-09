package org.aspose.pdf.sdm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.util.zip.CRC32;

import org.aspose.pdf.sdm.docx.DocxSdmReader;
import org.junit.jupiter.api.Test;

/** Regression coverage for bounded OOXML package extraction. */
class OoxmlZipReaderLimitTest {

    @Test
    void rejectsSixMiBExpandedDocxPartWithDefaultLimit() throws Exception {
        byte[] archive = zip(new Part("word/document.xml", largeDocumentXml(6 * 1024 * 1024)));
        IOException error = assertThrows(IOException.class, () -> new DocxSdmReader().read(archive));
        assertTrue(error.getMessage().contains("ZIP part 'word/document.xml'"), error.getMessage());
    }

    @Test
    void enforcesPartAndTotalLimitsOnBytesActuallyRead() throws Exception {
        byte[] archive = zip(new Part("a.bin", repeat('A', 1500)), new Part("b.bin", repeat('B', 1500)));
        OoxmlReadLimits partLimit = new OoxmlReadLimits().setMaxPartBytes(1000).setMaxTotalPartBytes(10000);
        assertThrows(IOException.class, () -> OoxmlZipReader.read(archive, partLimit));

        OoxmlReadLimits totalLimit = new OoxmlReadLimits().setMaxPartBytes(10000).setMaxTotalPartBytes(2000);
        assertThrows(IOException.class, () -> OoxmlZipReader.read(archive, totalLimit));
    }

    @Test
    void enforcesEntryCountArchiveInputCapAndDuplicateNames() throws Exception {
        byte[] two = zip(new Part("a", "1"), new Part("b", "2"));
        assertThrows(IOException.class, () -> OoxmlZipReader.read(two,
                new OoxmlReadLimits().setMaxEntryCount(1)));
        assertThrows(IOException.class, () -> OoxmlZipReader.read(two,
                new OoxmlReadLimits().setMaxArchiveBytes(two.length - 1)));

        byte[] duplicate = duplicateZip();
        IOException error = assertThrows(IOException.class, () -> OoxmlZipReader.read(duplicate,
                new OoxmlReadLimits()));
        assertTrue(error.getMessage().contains("duplicate"), error.getMessage());
    }

    @Test
    void streamArchiveCapDoesNotCloseCallerStream() throws Exception {
        byte[] archive = zip(new Part("a", "payload"));
        TrackingInputStream input = new TrackingInputStream(archive);
        Map<String, byte[]> parts = OoxmlZipReader.read(input,
                new OoxmlReadLimits().setMaxArchiveBytes(archive.length));
        assertEquals("payload", new String(parts.get("a"), StandardCharsets.UTF_8));
        assertTrue(!input.closed);
    }

    private static String largeDocumentXml(int size) {
        String prefix = "<?xml version=\"1.0\"?><w:document xmlns:w=\"urn:schemas-microsoft-com:office:word\"><w:body><w:p><w:r><w:t>";
        String suffix = "</w:t></w:r></w:p></w:body></w:document>";
        return prefix + repeat('X', size) + suffix;
    }

    private static String repeat(char c, int size) {
        StringBuilder out = new StringBuilder(size);
        for (int i = 0; i < size; i++) out.append(c);
        return out.toString();
    }

    private static byte[] zip(Part... parts) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Part part : parts) {
                zip.putNextEntry(new ZipEntry(part.name));
                zip.write(part.bytes);
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    /** Builds a tiny ZIP with duplicate names; ZipOutputStream rejects this by design. */
    private static byte[] duplicateZip() throws IOException {
        byte[] name = "same".getBytes(StandardCharsets.UTF_8);
        byte[] first = "1".getBytes(StandardCharsets.UTF_8);
        byte[] second = "2".getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(raw);
        writeLocal(out, name, first);
        writeLocal(out, name, second);
        int centralOffset = raw.size();
        writeCentral(out, name, first, 0);
        writeCentral(out, name, second, 35);
        int centralSize = raw.size() - centralOffset;
        writeIntLE(out, 0x06054b50);
        writeShortLE(out, 0); writeShortLE(out, 0); writeShortLE(out, 2); writeShortLE(out, 2);
        writeIntLE(out, centralSize); writeIntLE(out, centralOffset); writeShortLE(out, 0);
        out.flush();
        return raw.toByteArray();
    }

    private static void writeLocal(DataOutputStream out, byte[] name, byte[] data) throws IOException {
        writeIntLE(out, 0x04034b50); writeShortLE(out, 20); writeShortLE(out, 0); writeShortLE(out, 0);
        writeShortLE(out, 0); writeShortLE(out, 0); writeIntLE(out, crc(data));
        writeIntLE(out, data.length); writeIntLE(out, data.length); writeShortLE(out, name.length); writeShortLE(out, 0);
        out.write(name); out.write(data);
    }

    private static void writeCentral(DataOutputStream out, byte[] name, byte[] data, int offset) throws IOException {
        writeIntLE(out, 0x02014b50); writeShortLE(out, 20); writeShortLE(out, 20); writeShortLE(out, 0); writeShortLE(out, 0);
        writeShortLE(out, 0); writeShortLE(out, 0); writeIntLE(out, crc(data));
        writeIntLE(out, data.length); writeIntLE(out, data.length); writeShortLE(out, name.length);
        writeShortLE(out, 0); writeShortLE(out, 0); writeShortLE(out, 0); writeShortLE(out, 0); writeIntLE(out, 0);
        writeIntLE(out, offset); out.write(name);
    }

    private static long crc(byte[] data) {
        CRC32 crc = new CRC32(); crc.update(data); return crc.getValue();
    }

    private static void writeShortLE(DataOutputStream out, int value) throws IOException {
        out.writeByte(value); out.writeByte(value >>> 8);
    }

    private static void writeIntLE(DataOutputStream out, long value) throws IOException {
        writeShortLE(out, (int) value); writeShortLE(out, (int) (value >>> 16));
    }

    private static final class Part {
        final String name;
        final byte[] bytes;

        Part(String name, String value) {
            this.name = name;
            this.bytes = value.getBytes(StandardCharsets.UTF_8);
        }
    }

    private static final class TrackingInputStream extends ByteArrayInputStream {
        boolean closed;

        TrackingInputStream(byte[] bytes) { super(bytes); }

        @Override
        public void close() {
            closed = true;
        }
    }
}
