package org.aspose.pdf.exceptions;

/** An error encountered while processing a PDF document. */
public class PdfException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** Creates an exception without a detail message. */
    public PdfException() { super(); }

    /** Creates an exception with a detail message.
     * @param message the detail message
     */
    public PdfException(String message) { super(message); }

    /** Creates an exception with an underlying cause.
     * @param cause the underlying cause
     */
    public PdfException(Throwable cause) { super(cause); }

    /** Creates an exception with a detail message and underlying cause.
     * @param message the detail message
     * @param cause the underlying cause
     */
    public PdfException(String message, Throwable cause) { super(message, cause); }
}
