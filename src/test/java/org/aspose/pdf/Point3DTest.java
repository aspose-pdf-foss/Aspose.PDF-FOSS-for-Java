package org.aspose.pdf;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class Point3DTest {
    @Test
    void coordinatesCanBeReadAndChanged() {
        Point3D point = new Point3D(1.2, -3.4, 5.6);
        assertEquals(1.2, point.getX());
        assertEquals(-3.4, point.getY());
        assertEquals(5.6, point.getZ());
        point.setX(7.5);
        point.setY(8.5);
        point.setZ(9.5);
        assertEquals("{X=7.5,Y=8.5,Z=9.5}", point.toString());
        Point3D zero = Point3D.getTrivial();
        assertEquals(0.0, zero.getX());
        assertEquals(0.0, zero.getY());
        assertEquals(0.0, zero.getZ());
    }
}
