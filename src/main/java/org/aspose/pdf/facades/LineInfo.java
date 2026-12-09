package org.aspose.pdf.facades;

import java.awt.Color;

/** Line and vertex attributes used when creating a curve annotation. */
public final class LineInfo {
    private float[] vertices;
    private boolean visible = true;
    private Color color = Color.BLACK;
    private int width = 1;
    private int borderStyle;
    private int[] dash;

    /** Creates default line attributes. */
    public LineInfo() { }
    /** @return alternating x and y vertex coordinates, or null */
    public float[] getVerticeCoordinate() { return vertices == null ? null : vertices.clone(); }
    /** @param values alternating x and y vertex coordinates */
    public void setVerticeCoordinate(float[] values) { vertices = values == null ? null : values.clone(); }
    /** @return whether the annotation is visible */
    public boolean getVisibility() { return visible; }
    /** @param value whether the annotation is visible */
    public void setVisibility(boolean value) { visible = value; }
    /** @return line color */
    public Color getLineColor() { return color; }
    /** @param value line color */
    public void setLineColor(Color value) { if (value == null) throw new IllegalArgumentException("color must not be null"); color = value; }
    /** @return line width in points */
    public int getLineWidth() { return width; }
    /** @param value nonnegative line width in points */
    public void setLineWidth(int value) { if (value < 0) throw new IllegalArgumentException("width must be nonnegative"); width = value; }
    /** @return border style: solid 0, dashed 1, beveled 2, inset 3, underline 4 */
    public int getBorderStyle() { return borderStyle; }
    /** @param value border style from 0 to 4 */
    public void setBorderStyle(int value) { if (value < 0 || value > 4) throw new IllegalArgumentException("invalid border style"); borderStyle = value; }
    /** @return dash pattern, or null */
    public int[] getLineDashPattern() { return dash == null ? null : dash.clone(); }
    /** @param value dash lengths */
    public void setLineDashPattern(int[] value) { dash = value == null ? null : value.clone(); }
}
