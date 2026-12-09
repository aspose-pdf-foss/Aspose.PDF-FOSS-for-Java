package org.aspose.pdf;

/** Image compression filter types exposed by {@link XImage}. */
public enum ImageFilterType {
    /** JPEG 2000 compression. */ Jpeg2000(0),
    /** JPEG (DCT) compression. */ Jpeg(1),
    /** Flate compression. */ Flate(2),
    /** CCITT fax compression. */ CCITTFax(3);

    private static final java.util.logging.Logger LOG = java.util.logging.Logger.getLogger(ImageFilterType.class.getName());
    private final int value;
    ImageFilterType(int value) { this.value = value; }
    /** @return the numeric value used by the public API */
    public int getValue() { return value; }
    /**
     * Finds an image filter type by its numeric value.
     * @param value numeric filter value
     * @return the matching type
     * @throws IllegalArgumentException if the value is unknown
     */
    public static ImageFilterType getByValue(int value) {
        for (ImageFilterType type : values()) if (type.value == value) return type;
        LOG.fine(() -> "Unknown image filter value: " + value);
        throw new IllegalArgumentException("Unknown image filter type: " + value);
    }
}
