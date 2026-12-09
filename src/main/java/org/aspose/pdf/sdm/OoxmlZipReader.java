package org.aspose.pdf.sdm;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Bounded, duplicate-detecting ZIP reader used by OOXML importers. */
public final class OoxmlZipReader {
    private OoxmlZipReader() {
    }

    /** Reads and bounds an OOXML archive already held in memory. */
    public static Map<String, byte[]> read(byte[] archive, OoxmlReadLimits limits) throws IOException {
        if (archive == null) {
            throw new IllegalArgumentException("archive must not be null");
        }
        OoxmlReadLimits safe = checked(limits);
        if (archive.length > safe.getMaxArchiveBytes()) {
            throw limit("archive input", archive.length, safe.getMaxArchiveBytes());
        }
        return readZip(new ByteArrayInputStream(archive), safe);
    }

    /** Reads a bounded OOXML archive without closing the caller-owned stream. */
    public static Map<String, byte[]> read(InputStream input, OoxmlReadLimits limits) throws IOException {
        if (input == null) {
            throw new IllegalArgumentException("input stream must not be null");
        }
        OoxmlReadLimits safe = checked(limits);
        ByteArrayOutputStream archive = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long count = 0;
        int n;
        while ((n = input.read(buffer)) != -1) {
            if (n == 0) {
                continue;
            }
            if (count > safe.getMaxArchiveBytes() - n) {
                throw limit("archive input", count + n, safe.getMaxArchiveBytes());
            }
            archive.write(buffer, 0, n);
            count += n;
        }
        return readZip(new ByteArrayInputStream(archive.toByteArray()), safe);
    }

    private static Map<String, byte[]> readZip(InputStream input, OoxmlReadLimits limits) throws IOException {
        Map<String, byte[]> parts = new HashMap<>();
        long total = 0;
        int count = 0;
        try (ZipInputStream zis = new ZipInputStream(input)) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zis.getNextEntry()) != null) {
                count++;
                if (count > limits.getMaxEntryCount()) {
                    throw limit("ZIP entry count", count, limits.getMaxEntryCount());
                }
                String name = entry.getName();
                if (name == null || name.isEmpty()) {
                    throw new IOException("OOXML ZIP contains an entry with no name");
                }
                if (parts.containsKey(name)) {
                    throw new IOException("OOXML ZIP contains duplicate entry: " + name);
                }
                ByteArrayOutputStream part = new ByteArrayOutputStream();
                long partSize = 0;
                int n;
                while ((n = zis.read(buffer)) != -1) {
                    if (n == 0) {
                        continue;
                    }
                    if (partSize > limits.getMaxPartBytes() - n) {
                        throw limit("ZIP part '" + name + "'", partSize + n,
                                limits.getMaxPartBytes());
                    }
                    if (total > limits.getMaxTotalPartBytes() - n) {
                        throw limit("total expanded ZIP parts", total + n,
                                limits.getMaxTotalPartBytes());
                    }
                    part.write(buffer, 0, n);
                    partSize += n;
                    total += n;
                }
                parts.put(name, part.toByteArray());
                zis.closeEntry();
            }
        }
        return parts;
    }

    private static OoxmlReadLimits checked(OoxmlReadLimits limits) {
        if (limits == null) {
            throw new IllegalArgumentException("OOXML read limits must not be null");
        }
        return limits;
    }

    private static IOException limit(String kind, long actual, long maximum) {
        return new IOException("OOXML resource limit exceeded: " + kind
                + " " + actual + " > " + maximum);
    }
}
