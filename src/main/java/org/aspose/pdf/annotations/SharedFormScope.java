package org.aspose.pdf.annotations;

/**
 * Controls how a redaction treats repeated uses of a Form XObject or image.
 * The existing type name is retained for API compatibility.
 */
public enum SharedFormScope {
    /** Redact only the selected placement, leaving other placements unchanged. */
    SELECTED_PLACEMENT,
    /**
     * Redact the corresponding content in every use of the affected form or image.
     * This value is reserved; {@link RedactionAnnotation#redact(RedactionOptions)}
     * currently rejects it before changing the document.
     */
    ALL_USES
}
