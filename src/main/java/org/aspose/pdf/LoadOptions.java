package org.aspose.pdf;

/**
 * Base class for all document load options. API-compatible with Aspose.PDF
 * {@code com.aspose.pdf.LoadOptions}.
 *
 * <p>The concrete subtype selects the source format: passing an
 * {@link HtmlLoadOptions} to {@link Document#Document(String, LoadOptions)}
 * loads and converts HTML. This is the uniform load entry point — the format is
 * determined by the runtime type of the options object (reported by
 * {@link #getLoadFormat()}), mirroring how {@link SaveOptions} selects the
 * output format on save.</p>
 */
public abstract class LoadOptions {

    /** Loads an externally referenced resource for an input document. */
    @FunctionalInterface
    public interface ResourceLoadingStrategy {
        /** Loads the supplied resource identifier.
         * @param resourceURI the URI or path referenced by the document
         * @return the loaded resource and optional metadata */
        ResourceLoadingResult invoke(String resourceURI);
    }

    /** Result of a custom external-resource load. */
    public static class ResourceLoadingResult {
        private final byte[] data;
        private java.nio.charset.Charset encodingIfKnown;
        private String mimeTypeIfKnown;
        private Exception exceptionOfLoadingIfAny;
        private boolean loadingCancelled;

        /** Creates a result with the loaded bytes.
         * @param data bytes, or an empty array when loading failed */
        public ResourceLoadingResult(byte[] data) {
            if (data == null) throw new IllegalArgumentException("resource data must not be null");
            this.data = data.clone();
        }

        /** @return the loaded bytes */
        public byte[] getData() { return data.clone(); }
        /** @return the known encoding, or null */
        public java.nio.charset.Charset getEncodingIfKnown() { return encodingIfKnown; }
        /** @param value the known encoding, or null */
        public void setEncodingIfKnown(java.nio.charset.Charset value) { encodingIfKnown = value; }
        /** @return the known MIME type, or null */
        public String getMIMETypeIfKnown() { return mimeTypeIfKnown; }
        /** @param value the known MIME type, or null */
        public void setMIMETypeIfKnown(String value) { mimeTypeIfKnown = value; }
        /** @return a reported load exception, or null */
        public Exception getExceptionOfLoadingIfAny() { return exceptionOfLoadingIfAny; }
        /** @param value a reported load exception, or null */
        public void setExceptionOfLoadingIfAny(Exception value) { exceptionOfLoadingIfAny = value; }
        /** @return whether the default loader should be used */
        public boolean isLoadingCancelled() { return loadingCancelled; }
        /** @param value true to fall back to the default loader */
        public void setLoadingCancelled(boolean value) { loadingCancelled = value; }
    }

    /**
     * Returns the source format this options object loads from.
     *
     * @return the load format
     */
    public abstract LoadFormat getLoadFormat();
}
