package org.aspose.pdf.drawing;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class ArcEndPositionTest {
    @Test
    void endpointUsesCenterRadiusAndEndAngle() {
        Arc arc = new Arc(200, 50, 50, 90, 270);
        assertArrayEquals(new float[] {200, 0}, arc.getEndPosition(), 0.0001f);
        arc.setEndAngle(180);
        assertArrayEquals(new float[] {150, 50}, arc.getEndPosition(), 0.0001f);
    }
}
