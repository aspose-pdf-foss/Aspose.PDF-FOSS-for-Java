package org.aspose.pdf.engine.font.cff;

import org.junit.jupiter.api.Test;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Collections;
import static org.junit.jupiter.api.Assertions.*;

class CffFontMatrixTest {
    @Test
    void wrapperUsesFontMatrixForOutlinesAndScalesPdfWidths() throws Exception {
        CFFParser cff = new CFFParser(minimalCff(true));
        assertEquals(1.0 / 2048, cff.fontMatrixScale, 0.000000001);
        OpenTypeBuilder.Inputs in = new OpenTypeBuilder.Inputs();
        in.cff = cff;
        in.unicodeToGid = Collections.emptyMap();
        in.advanceWidths = new int[]{500};
        byte[] otf = OpenTypeBuilder.build(in);
        ByteBuffer data = ByteBuffer.wrap(otf).order(ByteOrder.BIG_ENDIAN);
        int count = Short.toUnsignedInt(data.getShort(4));
        int head = -1, hmtx = -1;
        for (int i = 0; i < count; i++) {
            int entry = 12 + i * 16;
            int tag = data.getInt(entry);
            if (tag == 0x68656164) head = data.getInt(entry + 8);
            if (tag == 0x686d7478) hmtx = data.getInt(entry + 8);
        }
        assertTrue(head >= 0 && hmtx >= 0);
        assertEquals(2048, Short.toUnsignedInt(data.getShort(head + 18)));
        assertEquals(1024, Short.toUnsignedInt(data.getShort(hmtx)));
    }

    @Test
    void missingFontMatrixUsesCffDefault() throws Exception {
        assertEquals(0.001, new CFFParser(minimalCff(false)).fontMatrixScale, 0.0);
    }

    private static byte[] minimalCff(boolean matrix) throws Exception {
        ByteArrayOutputStream dict = new ByteArrayOutputStream();
        if (matrix) {
            // 0.000488281, 0, 0, 0.000488281, 0, 0, FontMatrix.
            byte[] real = {30, 0x0a, 0, 0x04, (byte) 0x88, 0x28, 0x1f};
            dict.write(real); dict.write(139); dict.write(139); dict.write(real);
            dict.write(139); dict.write(139); dict.write(12); dict.write(7);
        }
        // Header + Name INDEX + Top DICT INDEX + String/GlobalSubr INDEXes.
        int charStringsOffset = 4 + 6 + (5 + dict.size() + 6) + 2 + 2;
        dict.write(29);
        dict.write((charStringsOffset >>> 24) & 255); dict.write((charStringsOffset >>> 16) & 255);
        dict.write((charStringsOffset >>> 8) & 255); dict.write(charStringsOffset & 255);
        dict.write(17);
        ByteArrayOutputStream cff = new ByteArrayOutputStream();
        cff.write(new byte[]{1, 0, 4, 4, 0, 1, 1, 1, 2, 'A'});
        cff.write(new byte[]{0, 1, 1, 1, (byte) (dict.size() + 1)});
        dict.writeTo(cff);
        cff.write(new byte[]{0, 0, 0, 0});
        cff.write(new byte[]{0, 1, 1, 1, 2, 14});
        return cff.toByteArray();
    }
}
