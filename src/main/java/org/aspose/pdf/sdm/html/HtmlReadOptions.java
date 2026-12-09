package org.aspose.pdf.sdm.html;

/**
 * Options for {@link HtmlSdmReader} (IR Stage 4, PART 1). Kept intentionally
 * small — page setup and font policy belong to the SDM&rarr;PDF layout stage, not
 * to the HTML&rarr;SDM structural read.
 */
public final class HtmlReadOptions {

    private String baseUri;
    private boolean collectUnsupportedCss = true;
    private boolean allowNetwork = false;
    private org.aspose.pdf.HtmlMediaType mediaType = org.aspose.pdf.HtmlMediaType.Print;
    private boolean collectPageRules;
    private double mediaWidth = 612, mediaHeight = 792;
    private org.aspose.pdf.LoadOptions.ResourceLoadingStrategy resourceLoader;

    /** @return optional loader for external images and stylesheets */
    public org.aspose.pdf.LoadOptions.ResourceLoadingStrategy getResourceLoader() { return resourceLoader; }
    /** Sets the optional external-resource loader.
     * @param value the loader, or null */
    public void setResourceLoader(org.aspose.pdf.LoadOptions.ResourceLoadingStrategy value) { resourceLoader = value; }

    /** @return whether CSS page rules should be collected */
    public boolean isCollectPageRules() { return collectPageRules; }

    /** Sets whether CSS page rules should be collected.
     * @param value true to collect CSS page rules */
    public void setCollectPageRules(boolean value) { collectPageRules = value; }

    /** @return media used to evaluate page rules */
    public org.aspose.pdf.HtmlMediaType getMediaType() { return mediaType; }

    /** Sets media used to evaluate page rules.
     * @param value the media type */
    public void setMediaType(org.aspose.pdf.HtmlMediaType value) { mediaType = value == null ? org.aspose.pdf.HtmlMediaType.Print : value; }

    /** @return media viewport width in PDF points */
    public double getMediaWidth() { return mediaWidth; }
    /** @return media viewport height in PDF points */
    public double getMediaHeight() { return mediaHeight; }
    /** Sets the media viewport dimensions in PDF points.
     * @param width viewport width, finite and positive
     * @param height viewport height, finite and positive */
    public void setMediaSize(double width, double height) {
        if (!Double.isFinite(width) || !Double.isFinite(height) || width <= 0 || height <= 0)
            throw new IllegalArgumentException("media dimensions must be finite and positive");
        mediaWidth = width;
        mediaHeight = height;
    }

    /** @return the base URI used to resolve relative resource references, or null. */
    public String getBaseUri() {
        return baseUri;
    }

    /**
     * Sets the base URI for resolving relative {@code img src} references.
     *
     * @param baseUri the base URI
     */
    public void setBaseUri(String baseUri) {
        this.baseUri = baseUri;
    }

    /** @return whether unsupported CSS properties are recorded on the read report. */
    public boolean isCollectUnsupportedCss() {
        return collectUnsupportedCss;
    }

    /**
     * Sets whether unsupported CSS properties are recorded (default true).
     *
     * @param collectUnsupportedCss the flag
     */
    public void setCollectUnsupportedCss(boolean collectUnsupportedCss) {
        this.collectUnsupportedCss = collectUnsupportedCss;
    }

    /** @return whether {@code http:}/{@code https:} resources may be fetched (default false). */
    public boolean isAllowNetwork() {
        return allowNetwork;
    }

    /**
     * Sets whether external {@code http:}/{@code https:} resources ({@code <img>},
     * {@code <link rel=stylesheet>}) may be fetched over the network. Default
     * {@code false} — the reader stays offline and only resolves {@code data:}
     * URIs and local/{@code file:} paths.
     *
     * @param allowNetwork {@code true} to permit network fetches
     */
    public void setAllowNetwork(boolean allowNetwork) {
        this.allowNetwork = allowNetwork;
    }
}
