package org.aspose.pdf;

import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfFloat;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Represents a PDF content stream operator (e.g., "BT", "Tf", "Td", "Tj", "q", "Q", "cm", "re").
 * <p>
 * A content stream is a sequence of operators, each preceded by zero or more operands.
 * This class captures both the operator keyword and its operands as PDF objects.
 * See ISO 32000-1:2008, §7.8.2.
 * </p>
 * <p>
 * Typed subclasses in {@code org.aspose.pdf.operators} provide convenience
 * constructors and typed getters for each PDF operator.
 * </p>
 */
public class Operator {

    private static final Logger LOGGER = Logger.getLogger(Operator.class.getName());

    private final String name;
    private final List<PdfBase> operands;
    private Runnable changeListener;
    private java.util.Set<Runnable> additionalChangeListeners;
    private int index = -1;

    /**
     * Creates an operator with the given name and operands.
     *
     * @param name     the operator keyword (e.g., "BT", "Tf", "cm")
     * @param operands the operands preceding this operator in the content stream
     * @throws IllegalArgumentException if name is null or empty
     */
    public Operator(String name, List<PdfBase> operands) {
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Operator name must not be null or empty");
        }
        this.name = name;
        this.operands = operands != null ? new ArrayList<>(operands) : new ArrayList<>();
    }

    /**
     * Creates an operator with no operands.
     *
     * @param name the operator keyword (e.g., "BT", "ET", "q", "Q")
     * @throws IllegalArgumentException if name is null or empty
     */
    public Operator(String name) {
        this(name, Collections.emptyList());
    }

    /**
     * Returns the operator keyword.
     *
     * @return the operator name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the index of this operator within its parent {@link OperatorCollection},
     * or -1 if not set.
     *
     * @return the zero-based index, or -1 if unknown
     */
    public int getIndex() {
        return index;
    }

    /**
     * Sets the index of this operator within its parent collection.
     * Typically called by {@link OperatorCollection}.
     *
     * @param index the zero-based index
     */
    public void setIndex(int index) {
        this.index = index;
    }

    /**
     * Returns the operands as an unmodifiable list.
     *
     * @return the operands
     */
    public List<PdfBase> getOperands() {
        return Collections.unmodifiableList(operands);
    }

    /** Replaces an operand and notifies collections containing this operator. */
    protected final void setOperand(int index, PdfBase value) {
        if (index < 0) throw new IllegalArgumentException("Operand index must be non-negative");
        while (operands.size() <= index) operands.add(PdfInteger.valueOf(0));
        operands.set(index, Objects.requireNonNull(value, "operand"));
        if (changeListener != null) changeListener.run();
        if (additionalChangeListeners != null) {
            for (Runnable listener : new ArrayList<>(additionalChangeListeners)) listener.run();
        }
    }

    void addChangeListener(Runnable listener) {
        if (changeListener == null) {
            changeListener = listener;
        } else if (changeListener != listener) {
            if (additionalChangeListeners == null) {
                additionalChangeListeners = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            }
            additionalChangeListeners.add(listener);
        }
    }

    void removeChangeListener(Runnable listener) {
        if (changeListener == listener) {
            changeListener = null;
            if (additionalChangeListeners != null && !additionalChangeListeners.isEmpty()) {
                java.util.Iterator<Runnable> iterator = additionalChangeListeners.iterator();
                changeListener = iterator.next();
                iterator.remove();
            }
        } else if (additionalChangeListeners != null) {
            additionalChangeListeners.remove(listener);
        }
        if (additionalChangeListeners != null && additionalChangeListeners.isEmpty()) {
            additionalChangeListeners = null;
        }
    }

    /**
     * Returns a string representation of this operator in content stream syntax.
     * For example: "BT", "12 0 0 12 100 700 cm", "/F1 12 Tf".
     *
     * @return the string representation
     */
    @Override
    public String toString() {
        if (operands.isEmpty()) {
            return name;
        }
        StringBuilder sb = new StringBuilder();
        for (PdfBase operand : operands) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(formatOperand(operand));
        }
        sb.append(' ');
        sb.append(name);
        return sb.toString();
    }

    /**
     * Writes this operator's content-stream serialization to {@code os} preserving
     * exact operand bytes. Unlike {@link #toString()} (which routes operands through
     * a {@code US-ASCII} String and replaces any byte &ge; 0x80), this delegates to
     * each operand's {@link PdfBase#writeTo(OutputStream)} directly — so PdfString
     * operands carrying high bytes (CID/Identity-H glyph codes, MacRoman, raw binary)
     * survive a serialize→reparse round-trip intact. ISO 32000-1:2008 §7.8.2.
     *
     * @param os the output stream to write to
     * @throws IOException if writing fails
     */
    public void writeTo(OutputStream os) throws IOException {
        boolean first = true;
        for (PdfBase operand : operands) {
            if (!first) {
                os.write(' ');
            }
            operand.writeTo(os);
            first = false;
        }
        if (!operands.isEmpty()) {
            os.write(' ');
        }
        // Operator keywords are always ASCII (ISO 32000-1 §7.8.2).
        os.write(name.getBytes(StandardCharsets.US_ASCII));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Operator)) return false;
        Operator other = (Operator) o;
        return name.equals(other.name) && operands.equals(other.operands);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, operands);
    }

    // ---- Static helper methods for subclasses ----

    /**
     * Extracts a numeric value from a PDF object.
     *
     * @param val the PDF object
     * @return the numeric value, or 0 if not a number
     */
    protected static double getNumber(PdfBase val) {
        // Use longValue(), not intValue(): operands are returned as double, and a
        // bogus-but-large coordinate (e.g. a corrupt content stream with a value
        // above 2^31) must not throw ArithmeticException and abort text extraction.
        if (val instanceof PdfInteger) return (double) ((PdfInteger) val).longValue();
        if (val instanceof PdfFloat) return ((PdfFloat) val).doubleValue();
        return 0;
    }

    /**
     * Creates a PdfBase number — PdfInteger for whole numbers, PdfFloat otherwise.
     *
     * @param v the numeric value
     * @return the PDF number object
     */
    protected static PdfBase num(double v) {
        if (v == Math.floor(v) && !Double.isInfinite(v) && Math.abs(v) < Long.MAX_VALUE) {
            return PdfInteger.valueOf((long) v);
        }
        return new PdfFloat(v);
    }

    /**
     * Creates an operand list from two coordinate values.
     *
     * @param x the x coordinate
     * @param y the y coordinate
     * @return a two-element list
     */
    protected static List<PdfBase> coords(double x, double y) {
        return Arrays.asList(num(x), num(y));
    }

    /**
     * Creates an operand list from a Matrix's six values.
     *
     * @param m the matrix
     * @return a six-element list
     */
    protected static List<PdfBase> matrixToOperands(Matrix m) {
        double[] v = m.getValues();
        return Arrays.asList(num(v[0]), num(v[1]), num(v[2]), num(v[3]), num(v[4]), num(v[5]));
    }

    /**
     * Formats a single operand for content stream output.
     */
    private String formatOperand(PdfBase operand) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            operand.writeTo(baos);
            return baos.toString("US-ASCII");
        } catch (IOException e) {
            return operand.toString();
        }
    }
}
