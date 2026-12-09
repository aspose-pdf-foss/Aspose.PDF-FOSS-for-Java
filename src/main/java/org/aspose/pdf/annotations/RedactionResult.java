package org.aspose.pdf.annotations;

import java.util.Collections;
import java.util.List;

/**
 * Outcome of applying one redaction annotation. The result describes the
 * operation on the in-memory document; it does not mean that the document
 * has been saved or that unrelated copies of the content have been found.
 */
public final class RedactionResult {
    private static final java.util.logging.Logger LOG = java.util.logging.Logger.getLogger(RedactionResult.class.getName());
    private final int pageNumber;
    private final boolean sharedFormRetained;
    private final boolean sharedImageRetained;

    RedactionResult(int pageNumber, boolean sharedFormRetained, boolean sharedImageRetained) {
        this.pageNumber = pageNumber;
        this.sharedFormRetained = sharedFormRetained;
        this.sharedImageRetained = sharedImageRetained;
        LOG.fine(() -> "Redaction result: page=" + pageNumber + ", shared form retained="
                + sharedFormRetained + ", shared image retained=" + sharedImageRetained);
    }

    /**
     * Returns the one-based page number changed by this operation.
     * @return the affected page number
     */
    public int getPageNumber() { return pageNumber; }

    /**
     * Returns the one-based page numbers changed by the operation.
     * @return an immutable list of affected page numbers
     */
    public List<Integer> getAffectedPages() { return Collections.singletonList(pageNumber); }

    /**
     * Reports whether an original shared form remains reachable, or its
     * reachability could not be determined within the inspection limit, after
     * creating an edited copy. If true, content removed from the selected
     * placement may still be recoverable from that form. A false value does
     * not establish that independent copies are absent elsewhere in the document.
     * @return true if an original shared form remains or may remain reachable
     */
    public boolean isSharedFormRetained() { return sharedFormRetained; }

    /**
     * Reports whether an original image or its soft mask remains reachable,
     * or its reachability could not be determined, after a redacted copy was
     * created for the selected placement. A retained resource can expose the
     * original pixels. A false value does not exclude independent copies.
     *
     * @return true if an original image or mask remains or may remain reachable
     */
    public boolean isSharedImageRetained() { return sharedImageRetained; }

    /**
     * Reports whether an original shared form, image or image soft mask may
     * remain reachable after editing a selected placement. A false result does
     * not rule out other independently stored copies of the same content.
     *
     * @return true if an original shared resource remains or may remain
     */
    public boolean isSharedContentRetained() { return sharedFormRetained || sharedImageRetained; }
}
