package org.aspose.pdf.annotations;

/**
 * Options for applying a redaction annotation.
 *
 * <p>The default scope is {@link SharedFormScope#SELECTED_PLACEMENT}. Other
 * placements of a shared form or image are preserved and may still expose the
 * same content. Applying a redaction is separate from saving the document; save
 * after all required redactions using a history-free full rewrite.</p>
 *
 * <p>{@link SharedFormScope#ALL_USES} concerns uses of the same PDF form, not
 * independent copies of similar text, images or other content. The present
 * implementation rejects this scope until it can verify and edit every use
 * atomically.</p>
 *
 * <p>To apply a redaction and check for a retained shared form:</p>
 * <pre>{@code
 * RedactionOptions options = new RedactionOptions();
 * options.setSharedFormScope(SharedFormScope.SELECTED_PLACEMENT);
 * RedactionResult result = annotation.redact(options);
 * if (result.isSharedContentRetained()) {
 *     // Tell the user that another use may still expose the content.
 * }
 * document.save(outputPath);
 * }</pre>
 * <p>A retained form may expose the original content even after saving.
 * The result does not search for separately stored copies, and must not be
 * used as proof that the content is absent from the entire document.</p>
 */
public final class RedactionOptions {
    private static final java.util.logging.Logger LOG = java.util.logging.Logger.getLogger(RedactionOptions.class.getName());
    private SharedFormScope sharedFormScope = SharedFormScope.SELECTED_PLACEMENT;

    /** Creates options with the selected-placement scope. */
    public RedactionOptions() { }

    /**
     * Returns the scope used for shared forms and images.
     * @return the shared resource scope
     */
    public SharedFormScope getSharedFormScope() { return sharedFormScope; }

    /**
     * Sets the scope used for shared forms and images.
     * @param scope the scope; must not be null
     * @throws IllegalArgumentException if scope is null
     */
    public void setSharedFormScope(SharedFormScope scope) {
        if (scope == null) throw new IllegalArgumentException("Shared form scope must not be null");
        sharedFormScope = scope;
        LOG.fine(() -> "Shared form scope set to " + scope);
    }
}
