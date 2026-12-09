package org.aspose.pdf;

import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfFloat;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;

import java.util.Objects;
import java.util.logging.Logger;

/**
 * Represents a rectangle defined by lower-left and upper-right corners (ISO 32000-1:2008, §7.9.5).
 * <p>
 * PDF rectangles are specified as arrays of four numbers {@code [llx lly urx ury]}
 * giving the coordinates of two diagonally opposite corners. This class provides
 * convenience accessors and conversion to/from PDF arrays.
 * </p>
 */
public class Rectangle {

    private static final Logger LOG = Logger.getLogger(Rectangle.class.getName());

    private final double llx;
    private final double lly;
    private final double urx;
    private final double ury;

    /**
     * Creates a rectangle from its four corner coordinates.
     *
     * @param llx lower-left x coordinate
     * @param lly lower-left y coordinate
     * @param urx upper-right x coordinate
     * @param ury upper-right y coordinate
     */
    public Rectangle(double llx, double lly, double urx, double ury) {
        this(llx, lly, urx, ury, true);
    }

    /**
     * Creates a rectangle, optionally normalizing reversed corner coordinates.
     *
     * @param llx first x coordinate
     * @param lly first y coordinate
     * @param urx second x coordinate
     * @param ury second y coordinate
     * @param normalize whether to reorder reversed coordinates
     * @throws IllegalArgumentException if corners are reversed and normalization is disabled
     */
    public Rectangle(double llx, double lly, double urx, double ury, boolean normalize) {
        if (!normalize && (llx > urx || lly > ury)) {
            throw new IllegalArgumentException("Rectangle coordinates are reversed");
        }
        // A rectangle is specified by diagonally opposite corners; ISO 32000-1, 7.9.5.
        this.llx = normalize ? Math.min(llx, urx) : llx;
        this.lly = normalize ? Math.min(lly, ury) : lly;
        this.urx = normalize ? Math.max(llx, urx) : urx;
        this.ury = normalize ? Math.max(lly, ury) : ury;
        LOG.finer(() -> "Rectangle created: [" + llx + ", " + lly + ", " + urx + ", " + ury + "]"); // per-object trace: debug level (Sprint 32 A)
    }

    /**
     * Returns the lower-left x coordinate.
     *
     * @return the lower-left x coordinate
     */
    public double getLLX() {
        return llx;
    }

    /**
     * Returns the lower-left y coordinate.
     *
     * @return the lower-left y coordinate
     */
    public double getLLY() {
        return lly;
    }

    /**
     * Returns the upper-right x coordinate.
     *
     * @return the upper-right x coordinate
     */
    public double getURX() {
        return urx;
    }

    /**
     * Returns the upper-right y coordinate.
     *
     * @return the upper-right y coordinate
     */
    public double getURY() {
        return ury;
    }

    /**
     * Returns the width of this rectangle (urx - llx).
     *
     * @return the width
     */
    public double getWidth() {
        return urx - llx;
    }

    /**
     * Returns the height of this rectangle (ury - lly).
     *
     * @return the height
     */
    public double getHeight() {
        return ury - lly;
    }

    /**
     * Creates a Rectangle from a PDF array of four numbers.
     *
     * @param array the PDF array containing [llx, lly, urx, ury]
     * @return a new Rectangle
     * @throws IllegalArgumentException if the array is null or does not have exactly 4 elements
     */
    public static Rectangle fromPdfArray(PdfArray array) {
        if (array == null) {
            throw new IllegalArgumentException("PdfArray must not be null");
        }
        if (array.size() != 4) {
            throw new IllegalArgumentException("Rectangle PdfArray must have exactly 4 elements, got " + array.size());
        }
        return new Rectangle(
                doubleValue(array.get(0)),
                doubleValue(array.get(1)),
                doubleValue(array.get(2)),
                doubleValue(array.get(3))
        );
    }

    private static double doubleValue(PdfBase value) {
        if (value instanceof PdfFloat) return ((PdfFloat) value).doubleValue();
        if (value instanceof PdfInteger) return ((PdfInteger) value).longValue();
        return 0;
    }

    /**
     * Converts this rectangle to a PDF array of four numbers.
     *
     * @return a PdfArray containing [llx, lly, urx, ury]
     */
    public PdfArray toPdfArray() {
        PdfArray array = new PdfArray(4);
        array.add(new PdfFloat(llx));
        array.add(new PdfFloat(lly));
        array.add(new PdfFloat(urx));
        array.add(new PdfFloat(ury));
        return array;
    }

    /**
     * Determines whether this rectangle intersects with the specified rectangle.
     *
     * @param other the other rectangle to test
     * @return {@code true} if the rectangles overlap, {@code false} otherwise
     */
    public boolean isIntersect(Rectangle other) {
        if (other == null) {
            return false;
        }
        // Two rectangles do NOT intersect if one is entirely to the left, right,
        // above, or below the other.
        return !(this.urx <= other.llx || other.urx <= this.llx
                || this.ury <= other.lly || other.ury <= this.lly);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Rectangle)) return false;
        Rectangle r = (Rectangle) o;
        return Double.compare(llx, r.llx) == 0
                && Double.compare(lly, r.lly) == 0
                && Double.compare(urx, r.urx) == 0
                && Double.compare(ury, r.ury) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(llx, lly, urx, ury);
    }

    @Override
    public String toString() {
        return "Rectangle[" + llx + ", " + lly + ", " + urx + ", " + ury + "]";
    }
}
