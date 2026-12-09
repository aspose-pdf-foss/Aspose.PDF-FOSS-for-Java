package org.aspose.pdf.engine.font;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Mapping of Unicode character codes to Adobe-GB1 CIDs in UniGB-UCS2-H. */
final class UniGbUcs2CMap {
    private static final Logger LOG = Logger.getLogger(UniGbUcs2CMap.class.getName());
    private static final Pattern RANGE = Pattern.compile("<([0-9A-Fa-f]{4})>\\s+<([0-9A-Fa-f]{4})>\\s+(\\d+)");
    private static final Pattern SINGLE = Pattern.compile("<([0-9A-Fa-f]{4})>\\s+(\\d+)");
    private static final int[] CIDS = load();

    private UniGbUcs2CMap() { }

    static int cid(int code) {
        return code >= 0 && code < CIDS.length ? CIDS[code] : -1;
    }

    private static int[] load() {
        int[] cids = new int[65536];
        Arrays.fill(cids, -1);
        String path = "/org/aspose/pdf/engine/font/cmap/UniGB-UCS2-H";
        try (InputStream input = UniGbUcs2CMap.class.getResourceAsStream(path)) {
            if (input == null) {
                LOG.fine("UniGB-UCS2-H CMap resource is unavailable");
                return cids;
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.US_ASCII))) {
                String line;
                int mode = 0;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.endsWith("begincidrange")) { mode = 1; continue; }
                    if (line.endsWith("begincidchar")) { mode = 2; continue; }
                    if (line.equals("endcidrange") || line.equals("endcidchar")) { mode = 0; continue; }
                    if (mode == 0) continue;
                    Matcher match = (mode == 1 ? RANGE : SINGLE).matcher(line);
                    if (!match.matches()) throw new IllegalArgumentException("Invalid CID mapping");
                    int start = Integer.parseInt(match.group(1), 16);
                    int end = mode == 1 ? Integer.parseInt(match.group(2), 16) : start;
                    int cid = Integer.parseInt(match.group(mode == 1 ? 3 : 2));
                    if (end < start || cid + end - start > 65535) throw new IllegalArgumentException("Invalid CID range");
                    for (int code = start; code <= end; code++) cids[code] = cid + code - start;
                }
            }
            return cids;
        } catch (Exception e) {
            LOG.fine(() -> "Cannot load UniGB-UCS2-H CMap: " + e.getMessage());
            Arrays.fill(cids, -1);
            return cids;
        }
    }
}
