package org.aspose.pdf;

import java.util.logging.Logger;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;

/**
 * A legacy page-only destination with no explicit view operator.
 *
 * <p>The constructor accepts a one-based page number; the stored PDF array
 * contains the corresponding zero-based page index. Although ISO 32000-1
 * 12.3.2.2 normally requires a view operator, existing documents can carry
 * this abbreviated representation and it must survive a round trip.</p>
 */
public final class CustomExplicitDestination extends ExplicitDestination {
    private static final Logger LOG = Logger.getLogger(CustomExplicitDestination.class.getName());
    private final PdfArray values;

    /**
     * Creates a page-only destination.
     *
     * @param pageNumber one-based target page number
     * @throws IllegalArgumentException if the page number is less than one
     */
    public CustomExplicitDestination(int pageNumber) {
        super(checkPageNumber(pageNumber));
        values = new PdfArray();
        values.add(PdfInteger.valueOf(pageNumber - 1));
    }

    CustomExplicitDestination(Page page, int pageNumber, PdfArray source) {
        super(page, pageNumber);
        values = copy(source);
    }

    private static int checkPageNumber(int pageNumber) {
        if (pageNumber < 1) throw new IllegalArgumentException("pageNumber must be at least 1");
        return pageNumber;
    }

    private static PdfArray copy(PdfArray source) {
        PdfArray result = new PdfArray(source.size());
        for (PdfBase value : source) result.add(value);
        return result;
    }

    /** Returns a copy of the destination's PDF array. */
    @Override
    public PdfArray toPdfArray() {
        return copy(values);
    }

    /** Returns the one-based page number followed by a space. */
    @Override
    public String toString() {
        return pageNumber + " ";
    }
}
