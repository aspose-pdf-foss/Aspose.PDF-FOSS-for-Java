package org.aspose.pdf;

/** Indicates that a requested form type conversion is not valid. */
public final class InvalidFormTypeOperationException extends IllegalStateException {
    private static final long serialVersionUID = 1L;

    /** Creates an exception with the default invalid-operation message. */
    public InvalidFormTypeOperationException() {
        super("Operation is not valid due to the current state of the object.");
    }

    /**
     * Creates an exception with the specified message.
     * @param message the explanation
     */
    public InvalidFormTypeOperationException(String message) {
        super(message);
    }

    /**
     * Creates an exception with a cause and no explicit message.
     * @param cause the underlying exception
     */
    public InvalidFormTypeOperationException(Throwable cause) {
        super(null, cause);
    }

    /**
     * Creates an exception with the specified message and cause.
     * @param message the explanation
     * @param cause the underlying exception
     */
    public InvalidFormTypeOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
