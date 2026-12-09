package org.aspose.pdf;

/**
 * Base class for all document save options. API-compatible with Aspose.PDF
 * {@code com.aspose.pdf.SaveOptions}.
 *
 * <p>The concrete subtype selects the output format: passing a
 * {@link PdfSaveOptions} to {@link Document#save(String, SaveOptions)} writes a
 * PDF, an {@link HtmlSaveOptions} writes HTML, and so on. This is the single,
 * uniform save entry point — the desired format is determined by the runtime
 * type of the options object (reported by {@link #getSaveFormat()}) rather than
 * by a separate format argument or a per-format method.</p>
 */
public abstract class SaveOptions {

    /** Line styles supported by HTML borders. */
    public enum HtmlBorderLineType {
        /** No line. */ None, /** Dotted line. */ Dotted, /** Dashed line. */ Dashed,
        /** Solid line. */ Solid, /** Double line. */ Double, /** Groove line. */ Groove,
        /** Ridge line. */ Ridge, /** Inset line. */ Inset, /** Outset line. */ Outset;

        /** @return numeric value used by the compatible API */
        public int getValue() { return ordinal(); }
        /** Looks up a line style by its numeric value.
         * @param value value from 0 through 8
         * @return corresponding line style
         */
        public static HtmlBorderLineType getByValue(int value) {
            if (value < 0 || value >= values().length) throw new IllegalArgumentException("Unknown HTML border type: " + value);
            return values()[value];
        }
    }

    /** Style of one edge of an HTML page border. */
    public static class BorderPartStyle {
        private java.awt.Color color = java.awt.Color.BLACK;
        private int widthInPoints = 1;
        private HtmlBorderLineType lineType = HtmlBorderLineType.Solid;

        /** Creates a solid black one-point border style. */
        public BorderPartStyle() { }
        private BorderPartStyle(BorderPartStyle other) {
            color = other.color; widthInPoints = other.widthInPoints; lineType = other.lineType;
        }
        /** @return line colour */ public java.awt.Color getColor() { return color; }
        /** @param value line colour */ public void setColor(java.awt.Color value) {
            if (value == null) throw new IllegalArgumentException("Border color must not be null"); color = value;
        }
        /** @return width in points */ public int getWidthInPoints() { return widthInPoints; }
        /** @param value positive width in points */ public void setWidthInPoints(int value) {
            if (value <= 0) throw new IllegalArgumentException("Border width must be positive"); widthInPoints = value;
        }
        /** @return line style */ public HtmlBorderLineType getLineType() { return lineType; }
        /** @param value line style */ public void setLineType(HtmlBorderLineType value) {
            if (value == null) throw new IllegalArgumentException("Border line type must not be null"); lineType = value;
        }
    }

    /** Independent border styles for the four edges of an HTML page. */
    public static class BorderInfo {
        private BorderPartStyle top, right, bottom, left;
        /** Creates a border with no sides. */ public BorderInfo() { }
        /** Creates a border with independently copied styles for all sides.
         * @param style common border style, or null for no border
         */
        public BorderInfo(BorderPartStyle style) {
            if (style != null) { top = new BorderPartStyle(style); right = new BorderPartStyle(style);
                bottom = new BorderPartStyle(style); left = new BorderPartStyle(style); }
        }
        /** @return top edge, or null */ public BorderPartStyle getTopStyleIfAny() { return top; }
        /** @param value top edge, or null */ public void setTopStyleIfAny(BorderPartStyle value) { top = value; }
        /** @return right edge, or null */ public BorderPartStyle getRightStyleIfAny() { return right; }
        /** @param value right edge, or null */ public void setRightStyleIfAny(BorderPartStyle value) { right = value; }
        /** @return bottom edge, or null */ public BorderPartStyle getBottomStyleIfAny() { return bottom; }
        /** @param value bottom edge, or null */ public void setBottomStyleIfAny(BorderPartStyle value) { bottom = value; }
        /** @return left edge, or null */ public BorderPartStyle getLeftStyleIfAny() { return left; }
        /** @param value left edge, or null */ public void setLeftStyleIfAny(BorderPartStyle value) { left = value; }
    }

    /** Kind of resource supplied to a custom saving strategy. */
    public enum NodeLevelResourceType {
        /** A font resource. */ Font,
        /** An image resource. */ Image
    }

    /** Binary resource and suggested name supplied to a custom saving strategy. */
    public static class ResourceSavingInfo {
        private final byte[] contentStream;
        private final String supposedFileName;
        private final NodeLevelResourceType resourceType;
        private boolean customProcessingCancelled;

        /** Creates a resource description.
         * @param content binary contents
         * @param name suggested file name
         * @param type resource type
         */
        public ResourceSavingInfo(byte[] content, String name, NodeLevelResourceType type) {
            if (content == null || name == null || type == null) throw new IllegalArgumentException("Resource data, name and type are required");
            contentStream = content.clone(); supposedFileName = name; resourceType = type;
        }

        /** @return a copy of the binary content */
        public byte[] getContentStream() { return contentStream.clone(); }
        /** @return suggested file name */
        public String getSupposedFileName() { return supposedFileName; }
        /** @return type of the resource */
        public NodeLevelResourceType getResourceType() { return resourceType; }
        /** @return whether default saving was requested */
        public boolean isCustomProcessingCancelled() { return customProcessingCancelled; }
        /** @param value whether to use default saving */
        public void setCustomProcessingCancelled(boolean value) { customProcessingCancelled = value; }
    }

    /**
     * Returns the output format this options object produces.
     *
     * @return the save format
     */
    public abstract SaveFormat getSaveFormat();
}
