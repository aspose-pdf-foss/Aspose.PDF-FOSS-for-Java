package org.aspose.pdf.facades;

import java.util.ArrayList;
import java.util.logging.Logger;

/**
 * Represents a typed list of {@link Bookmark} objects.
 * This class extends {@link ArrayList} to provide a strongly-typed collection
 * for use with {@link PdfBookmarkEditor}.
 */
public class Bookmarks extends ArrayList<Bookmark> {

    private static final Logger LOG = Logger.getLogger(Bookmarks.class.getName());

    private static final long serialVersionUID = 1L;

    /**
     * Creates a new empty bookmarks collection.
     */
    public Bookmarks() {
        super();
    }

    /** Copies all bookmarks into an existing array starting at the supplied index.
     * @param destination destination array
     * @param index starting index in the destination
     * @throws NullPointerException if destination is null
     * @throws IndexOutOfBoundsException if the bookmarks do not fit */
    public void copyTo(Bookmark[] destination, int index) {
        java.util.Objects.requireNonNull(destination, "destination");
        if (index < 0 || index > destination.length || size() > destination.length - index)
            throw new IndexOutOfBoundsException("Bookmarks do not fit in destination array");
        for (int i = 0; i < size(); i++) destination[index + i] = get(i);
    }
}
