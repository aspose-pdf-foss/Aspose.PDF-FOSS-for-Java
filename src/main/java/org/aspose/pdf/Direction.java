package org.aspose.pdf;

/** The predominant reading direction of a PDF document. */
public enum Direction {
    /** Left-to-right reading order. */
    L2R,
    /** Right-to-left reading order. */
    R2L;

    /** @return the numerical value of the direction */
    public int getValue() { return ordinal(); }

    /** Returns the direction for a numerical value.
     * @param value the numerical value
     * @return the direction
     * @throws IllegalArgumentException if the value is not recognized
     */
    public static Direction getByValue(int value) {
        if (value < 0 || value >= values().length) {
            throw new IllegalArgumentException("Unknown direction: " + value);
        }
        return values()[value];
    }
}
