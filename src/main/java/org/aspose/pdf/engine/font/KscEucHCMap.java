package org.aspose.pdf.engine.font;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Adobe Korea1 predefined KSC-EUC-H character-code to CID mapping. */
final class KscEucHCMap {
    private static final Pattern RANGE = Pattern.compile("<([0-9A-Fa-f]{2,4})>\\s+<([0-9A-Fa-f]{2,4})>\\s+(\\d+)");
    private static final int[] CIDS = load();
    private KscEucHCMap() { }
    static int cid(int code) { return code >= 0 && code < CIDS.length ? CIDS[code] : -1; }
    private static int[] load() {
        int[] cids = new int[65536];
        Arrays.fill(cids, -1);
        try (InputStream input = KscEucHCMap.class.getResourceAsStream("/org/aspose/pdf/engine/font/cmap/KSC-EUC-H")) {
            if (input == null) return cids;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(input, StandardCharsets.US_ASCII))) {
                boolean range = false;
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.endsWith("begincidrange")) { range = true; continue; }
                    if (line.equals("endcidrange")) { range = false; continue; }
                    if (!range) continue;
                    Matcher m = RANGE.matcher(line);
                    if (!m.matches()) continue;
                    int start = Integer.parseInt(m.group(1), 16);
                    int end = Integer.parseInt(m.group(2), 16);
                    int cid = Integer.parseInt(m.group(3));
                    for (int code = start; code <= end && code < cids.length; code++) cids[code] = cid + code - start;
                }
            }
        } catch (Exception e) {
            Arrays.fill(cids, -1);
        }
        return cids;
    }
}
