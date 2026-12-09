package org.aspose.pdf.operators;

import org.aspose.pdf.engine.pdfobjects.PdfBase;

import java.util.List;

/**
 * Abstract base class for text showing operators (ISO 32000-1:2008, §9.4.3).
 * <p>
 * Text showing operators render one or more glyphs into the content stream. Concrete
 * subclasses include operators for showing a single string (Tj), showing an array of
 * strings with individual glyph positioning (TJ), moving to the next line and showing
 * a string ('), and setting word/character spacing before showing a string (").
 * </p>
 */
public abstract class TextShowOperator extends TextOperator {

    /** Returns the text character codes emitted by this operator.
     * The active font is needed to interpret these codes as document text.
     * @return the operator's text
     */
    public abstract String getText();

    /**
     * Creates a text showing operator with the given name and no operands.
     *
     * @param name the operator keyword (e.g., "Tj", "TJ", "'", "\"")
     */
    protected TextShowOperator(String name) {
        super(name);
    }

    /**
     * Creates a text showing operator with the given name and operands.
     *
     * @param name     the operator keyword
     * @param operands the operands preceding this operator in the content stream
     */
    protected TextShowOperator(String name, List<PdfBase> operands) {
        super(name, operands);
    }
}
