package org.aspose.pdf.operators;

import org.aspose.pdf.engine.pdfobjects.PdfBase;

import java.util.Arrays;
import java.util.List;

/**
 * Set RGB color for non-stroking operations operator (rg).
 * <p>
 * Sets the non-stroking color to the specified RGB values. Each component
 * must be in the range 0.0 to 1.0.
 * See ISO 32000-1:2008, §8.6.8, Table 74.
 * </p>
 */
public class SetRGBColor extends SetColorOperator {

    /**
     * Creates a SetRGBColor (rg) operator with the specified RGB components.
     *
     * @param r the red component (0.0 to 1.0)
     * @param g the green component (0.0 to 1.0)
     * @param b the blue component (0.0 to 1.0)
     */
    public SetRGBColor(double r, double g, double b) {
        super("rg", Arrays.asList(num(r), num(g), num(b)));
    }

    /**
     * Creates a SetRGBColor (rg) operator from parsed operands.
     * <p>
     * Expects three numeric operands: red, green, blue.
     * </p>
     *
     * @param operands the operands from the content stream parser
     */
    public SetRGBColor(List<PdfBase> operands) {
        super("rg", operands);
    }

    /**
     * Returns the red component.
     *
     * @return the red value (0.0 to 1.0)
     */
    public double getR() {
        return getOperands().size() > 0 ? getNumber(getOperands().get(0)) : 0;
    }

    /**
     * Returns the green component.
     *
     * @return the green value (0.0 to 1.0)
     */
    public double getG() {
        return getOperands().size() > 1 ? getNumber(getOperands().get(1)) : 0;
    }

    /**
     * Returns the blue component.
     *
     * @return the blue value (0.0 to 1.0)
     */
    public double getB() {
        return getOperands().size() > 2 ? getNumber(getOperands().get(2)) : 0;
    }

    /** @param r the red component */
    public void setR(double r) { setOperand(0, num(r)); }

    /** @param g the green component */
    public void setG(double g) { setOperand(1, num(g)); }

    /** @param b the blue component */
    public void setB(double b) { setOperand(2, num(b)); }
}
