package org.aspose.pdf.sdm;

/**
 * Resource limits applied while reading an OOXML ZIP package.
 *
 * <p>The limits are deliberately enforced on bytes actually read from the
 * ZIP stream. ZIP metadata is advisory and is not used as a safety boundary.</p>
 */
public final class OoxmlReadLimits {
    private long maxArchiveBytes = 64L * 1024L * 1024L;
    private long maxPartBytes = 4L * 1024L * 1024L;
    private long maxTotalPartBytes = 32L * 1024L * 1024L;
    private int maxEntryCount = 4096;

    /** Creates limits with the library defaults. */
    public OoxmlReadLimits() {
    }

    /** @return maximum compressed/input archive size in bytes */
    public long getMaxArchiveBytes() { return maxArchiveBytes; }

    /** @return maximum expanded size of one ZIP part */
    public long getMaxPartBytes() { return maxPartBytes; }

    /** @return maximum expanded size of all ZIP parts */
    public long getMaxTotalPartBytes() { return maxTotalPartBytes; }

    /** @return maximum number of ZIP entries */
    public int getMaxEntryCount() { return maxEntryCount; }

    /** Sets the maximum compressed/input archive size. */
    public OoxmlReadLimits setMaxArchiveBytes(long value) {
        maxArchiveBytes = positive(value, "maxArchiveBytes");
        return this;
    }

    /** Sets the maximum expanded size of one ZIP part. */
    public OoxmlReadLimits setMaxPartBytes(long value) {
        maxPartBytes = positive(value, "maxPartBytes");
        return this;
    }

    /** Sets the maximum expanded size of all ZIP parts. */
    public OoxmlReadLimits setMaxTotalPartBytes(long value) {
        maxTotalPartBytes = positive(value, "maxTotalPartBytes");
        return this;
    }

    /** Sets the maximum number of ZIP entries. */
    public OoxmlReadLimits setMaxEntryCount(int value) {
        if (value <= 0) {
            throw new IllegalArgumentException("maxEntryCount must be positive");
        }
        maxEntryCount = value;
        return this;
    }

    /** Returns an independent copy suitable for storing in a reader. */
    public OoxmlReadLimits copy() {
        return new OoxmlReadLimits()
                .setMaxArchiveBytes(maxArchiveBytes)
                .setMaxPartBytes(maxPartBytes)
                .setMaxTotalPartBytes(maxTotalPartBytes)
                .setMaxEntryCount(maxEntryCount);
    }

    private static long positive(long value, String name) {
        if (value <= 0) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return value;
    }
}
