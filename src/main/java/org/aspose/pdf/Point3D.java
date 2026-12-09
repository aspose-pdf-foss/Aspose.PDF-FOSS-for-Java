package org.aspose.pdf;

import java.util.logging.Logger;

/** A point in three-dimensional space. */
public final class Point3D {
    private static final Logger LOG = Logger.getLogger(Point3D.class.getName());

    private double x;
    private double y;
    private double z;

    /**
     * Creates a point with the supplied coordinates.
     * @param x x coordinate
     * @param y y coordinate
     * @param z z coordinate
     */
    public Point3D(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
        LOG.fine("Created a three-dimensional point");
    }

    /** @return a new point with all coordinates set to zero */
    public static Point3D getTrivial() { return new Point3D(0, 0, 0); }

    /** @return the x coordinate */
    public double getX() { return x; }
    /** @param x the x coordinate */
    public void setX(double x) { this.x = x; }
    /** @return the y coordinate */
    public double getY() { return y; }
    /** @param y the y coordinate */
    public void setY(double y) { this.y = y; }
    /** @return the z coordinate */
    public double getZ() { return z; }
    /** @param z the z coordinate */
    public void setZ(double z) { this.z = z; }

    /** @return the coordinates formatted as {@code {X=x,Y=y,Z=z}} */
    @Override
    public String toString() {
        return "{X=" + x + ",Y=" + y + ",Z=" + z + "}";
    }
}
