package org.aspose.pdf;

/**
 * Describes the placement of an image on a PDF page.
 * <p>
 * Contains the image reference, the current transformation matrix (CTM)
 * at the point the image was rendered, and the computed bounding rectangle
 * and resolution.
 * </p>
 */
public class ImagePlacement {

    private final XImage image;
    private final Matrix matrix;
    private final Rectangle rectangle;
    private final Page page;
    private final int pageContentOperatorIndex;

    /**
     * Creates an ImagePlacement.
     *
     * @param image  the image XObject
     * @param matrix the CTM at the Do operator
     * @param page   the page containing this placement
     */
    public ImagePlacement(XImage image, Matrix matrix, Page page) {
        this(image, matrix, page, -1);
    }

    ImagePlacement(XImage image, Matrix matrix, Page page, int pageContentOperatorIndex) {
        this.image = image;
        this.matrix = matrix != null ? matrix : Matrix.IDENTITY;
        this.page = page;
        this.pageContentOperatorIndex = pageContentOperatorIndex;
        this.rectangle = computeRectangle();
    }

    /**
     * Returns the placed image.
     *
     * @return the XImage
     */
    public XImage getImage() {
        return image;
    }

    /**
     * Returns the CTM at the point of rendering.
     *
     * @return the transformation matrix
     */
    public Matrix getMatrix() {
        return matrix;
    }

    /**
     * Returns the bounding rectangle of the image on the page (in page coordinates).
     *
     * @return the rectangle
     */
    public Rectangle getRectangle() {
        return rectangle;
    }

    /**
     * Returns the page containing this image placement.
     *
     * @return the page
     */
    public Page getPage() {
        return page;
    }

    /**
     * Returns the zero-based index of the page content operator that invokes
     * this image, or {@code -1} for an image inside a form or a placement not
     * obtained directly from the page content. The index is a snapshot and
     * may change when the page content is edited.
     *
     * @return the direct page operator index, or {@code -1}
     */
    public int getPageContentOperatorIndex() {
        return pageContentOperatorIndex;
    }

    /**
     * Returns the horizontal resolution in DPI.
     *
     * @return the resolution (dots per inch)
     */
    public double getResolution() {
        // ISO 32000-1 §8.9.5: the CTM maps each unit image axis to a
        // page-space vector. Its length, not the axis-aligned bounding box,
        // determines the displayed width when the image is rotated or sheared.
        double widthPts = Math.hypot(matrix.getA(), matrix.getB());
        int widthPx = image.getWidth();
        return widthPx > 0 && widthPts > 0 ? widthPx / widthPts * 72.0 : 72.0;
    }

    /**
     * Returns the image rotation relative to the displayed page, in degrees.
     * Image rotation is counter-clockwise and page rotation is clockwise.
     *
     * @return angle in the range [0, 360)
     */
    public float getRotation() {
        double angle = Math.toDegrees(Math.atan2(matrix.getB(), matrix.getA()));
        if (page != null) {
            angle -= page.getRotate();
        }
        angle = ((angle % 360) + 360) % 360;
        float result = (float) angle;
        return result >= 360 ? 0 : result;
    }

    private Rectangle computeRectangle() {
        // Image occupies unit square [0,0]-[1,1], transformed by CTM
        double[] ll = matrix.transformPoint(0, 0);
        double[] lr = matrix.transformPoint(1, 0);
        double[] ul = matrix.transformPoint(0, 1);
        double[] ur = matrix.transformPoint(1, 1);

        double minX = Math.min(Math.min(ll[0], lr[0]), Math.min(ul[0], ur[0]));
        double minY = Math.min(Math.min(ll[1], lr[1]), Math.min(ul[1], ur[1]));
        double maxX = Math.max(Math.max(ll[0], lr[0]), Math.max(ul[0], ur[0]));
        double maxY = Math.max(Math.max(ll[1], lr[1]), Math.max(ul[1], ur[1]));

        return new Rectangle(minX, minY, maxX, maxY);
    }
}
