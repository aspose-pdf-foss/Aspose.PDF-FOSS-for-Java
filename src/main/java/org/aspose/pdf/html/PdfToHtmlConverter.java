package org.aspose.pdf.html;

import org.aspose.pdf.*;
import org.aspose.pdf.text.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.logging.Logger;

/**
 * Converts a PDF {@link Document} to HTML markup.
 * <p>
 * Supports two layout modes:
 * <ul>
 *   <li><b>Fixed layout</b> (default) — each text span is absolutely positioned,
 *       faithfully reproducing the original PDF layout.</li>
 *   <li><b>Reflowable layout</b> — text is grouped into paragraphs and headings
 *       for responsive display.</li>
 * </ul>
 * Images can be embedded as Base64 data URIs or saved to an external folder.
 * </p>
 */
public class PdfToHtmlConverter {

    private static final Logger LOG = Logger.getLogger(PdfToHtmlConverter.class.getName());
    private final java.nio.file.Path outputFile;
    private int resourceCounter;
    private String sharedCssUrl;

    /** Creates a converter for HTML without an external file destination. */
    public PdfToHtmlConverter() { this(null); }

    /** Creates a converter for a file destination used by default resource saving.
     * @param outputFile target HTML file, or null for a stream target
     */
    public PdfToHtmlConverter(java.nio.file.Path outputFile) { this.outputFile = outputFile; }

    /**
     * Converts the given PDF document to an HTML string.
     *
     * @param document the PDF document to convert
     * @param options  save options controlling layout, images, etc.
     * @return the HTML string
     * @throws IOException if reading the document fails
     */
    public String convert(Document document, HtmlSaveOptions options) throws IOException {
        if (options == null) options = new HtmlSaveOptions();
        return convertPages(document, options, selectedPageNumbers(document, options));
    }

    /**
     * Returns the requested source pages in output order, validating the 1-based indices.
     *
     * @param document source document
     * @param options save options, or null for all pages
     * @return a new array containing the selected page numbers
     * @throws IOException if the page collection cannot be read
     * @throws IllegalArgumentException if the list is empty, duplicated or out of range
     */
    public static int[] selectedPageNumbers(Document document, HtmlSaveOptions options) throws IOException {
        if (document == null) throw new IllegalArgumentException("Document must not be null");
        int count = document.getPages().getCount();
        int[] specified = options == null ? null : options.getExplicitListOfSavedPages();
        if (specified == null) {
            int[] all = new int[count];
            for (int i = 0; i < count; i++) all[i] = i + 1;
            return all;
        }
        if (specified.length == 0) {
            throw new IllegalArgumentException("Page numbers list: the list must contain at least one item!");
        }
        int[] pages = specified.clone();
        Set<Integer> seen = new HashSet<>();
        for (int page : pages) {
            if (page <= 0) throw new IllegalArgumentException("Page numbers list: page number must be positive.");
            if (!seen.add(page)) {
                throw new IllegalArgumentException("Page numbers list: Page number (" + page + ") occures more than once.");
            }
            if (page > count) {
                throw new IllegalArgumentException("Page numbers list: page number (" + page
                        + ") is greater then the number of pages in the document (" + count + ").");
            }
        }
        return pages;
    }

    /**
     * Converts only the given 1-based source pages, in the supplied order.
     *
     * @param document source document
     * @param options HTML options; null uses defaults
     * @param pageNumbers source page numbers
     * @return complete HTML containing the selected pages
     * @throws IOException if page content cannot be read
     */
    public String convertPages(Document document, HtmlSaveOptions options, int[] pageNumbers) throws IOException {
        return convertPages(document, options, pageNumbers, 1);
    }

    /** Converts selected pages for a numbered output HTML page.
     * @param document source document
     * @param options HTML options
     * @param pageNumbers source page numbers
     * @param htmlPageNumber one-based output page number
     * @return complete HTML
     * @throws IOException if conversion fails
     */
    public String convertPages(Document document, HtmlSaveOptions options, int[] pageNumbers,
                               int htmlPageNumber) throws IOException {
        if (document == null || pageNumbers == null) {
            throw new IllegalArgumentException("Document and page numbers must not be null");
        }
        if (options == null) options = new HtmlSaveOptions();

        StringBuilder html = new StringBuilder(4096);
        boolean bodyOnly = options.getHtmlMarkupGenerationMode()
                == HtmlSaveOptions.HtmlMarkupGenerationModes.WriteOnlyBodyContent;
        if (!bodyOnly) appendHtmlHead(html, options, htmlPageNumber);

        PageCollection pages = document.getPages();
        // Read the preference without creating ViewerPreferences in documents
        // which do not already have it (export must not mutate the catalog).
        org.aspose.pdf.engine.pdfobjects.PdfDictionary preferences =
                document.getCatalog().getDictionary("ViewerPreferences");
        boolean rightToLeft = preferences != null && "R2L".equals(preferences.getNameAsString("Direction"));
        for (int i : pageNumbers) {
            if (i < 1 || i > pages.getCount()) {
                throw new IllegalArgumentException("Page number out of range: " + i);
            }
            Page page = pages.get(i);
            appendPageDiv(html, page, i, htmlPageNumber, options, rightToLeft);
        }

        if (!bodyOnly) html.append("</body>\n</html>\n");
        return html.toString();
    }

    private void appendHtmlHead(StringBuilder html, HtmlSaveOptions options, int htmlPageNumber) throws IOException {
        if (options.getDocumentType() == HtmlDocumentType.Xhtml) {
            html.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
            html.append("<!DOCTYPE html PUBLIC \"-//W3C//DTD XHTML 1.0 Transitional//EN\" ");
            html.append("\"http://www.w3.org/TR/xhtml1/DTD/xhtml1-transitional.dtd\">\n");
            html.append("<html xmlns=\"http://www.w3.org/1999/xhtml\">\n<head>\n");
            html.append("<meta http-equiv=\"Content-Type\" content=\"text/html; charset=UTF-8\"/>\n");
        } else {
            html.append("<!DOCTYPE html>\n");
            html.append("<html>\n<head>\n<meta charset=\"UTF-8\"/>\n");
        }
        StringBuilder css = new StringBuilder();
        css.append("body { margin: 0; padding: 0; background: #e0e0e0; }\n");
        css.append(cssSelector(options, "page")).append(" { position: relative; margin: 20px auto; background: white; ");
        css.append("overflow: hidden; box-shadow: 0 2px 8px rgba(0,0,0,0.15); }\n");
        // Text paints above images (watermarks, logos and photos sit behind the
        // glyphs, exactly as the PDF paints them) — z-index, not DOM order, so a
        // full-page watermark emitted last never covers the body copy.
        css.append(cssSelector(options, "t")).append(" { position: absolute; white-space: pre; z-index: 2; }\n");
        css.append(cssSelector(options, "i")).append(" { position: absolute; z-index: 1; }\n");
        // Vector underlay: the page's path/fill/stroke/shading content rendered
        // to a raster, behind both images and text.
        css.append(cssSelector(options, "v")).append(" { position: absolute; left: 0; top: 0; z-index: 0; }\n");
        // Interactive form fields sit above everything; transparent chrome so
        // the vector underlay (the printed field boxes) stays the visual frame.
        css.append(cssSelector(options, "f")).append(" { position: absolute; z-index: 3; box-sizing: border-box; ");
        css.append("background: transparent; border: none; padding: 0; margin: 0; ");
        css.append("font: inherit; }\n");
        String externalUrl = saveCss(css.toString(), options, htmlPageNumber);
        if (externalUrl != null) {
            html.append("<link rel=\"stylesheet\" type=\"text/css\" href=\"")
                    .append(escapeHtml(externalUrl)).append("\"/>\n");
        } else {
            html.append(options.getDocumentType() == HtmlDocumentType.Xhtml
                    ? "<style type=\"text/css\">\n" : "<style>\n");
            html.append(css).append("</style>\n");
        }
        String context = contextClasses(options);
        html.append("</head>\n<body");
        if (!context.isEmpty()) html.append(" class=\"").append(escapeHtml(context)).append('"');
        html.append(">\n");
    }

    /** Saves CSS once per document or once per page, and returns its URL; null embeds it. */
    private String saveCss(String css, HtmlSaveOptions options, int htmlPageNumber) throws IOException {
        boolean splitCss = options.isSplitIntoPages() && options.isSplitCssIntoPages();
        boolean splitShared = options.isSplitIntoPages() && !splitCss;
        if (splitShared && htmlPageNumber > 1 && sharedCssUrl != null) return sharedCssUrl;
        if (htmlPageNumber == 1) sharedCssUrl = null;
        boolean externalByMode = options.getPartsEmbeddingMode() == HtmlSaveOptions.PartsEmbeddingModes.NoEmbedding;
        HtmlSaveOptions.CssSavingStrategy saver = options.getCustomCssSavingStrategy();
        HtmlSaveOptions.CssUrlMakingStrategy urlStrategy = options.getCustomStrategyOfCssUrlCreation();
        if ((saver == null) != (urlStrategy == null)) {
            throw new IllegalArgumentException("Inconsistent saving options detected: 'CustomStrategyOfCssUrlCreation' and 'CustomCssSavingStrategy' must be both set or both unset!");
        }
        if (!externalByMode && saver == null && urlStrategy == null) return null;
        String cssName = splitCss ? "style" + htmlPageNumber + ".css" : "style.css";
        String defaultUrl = outputFile == null ? cssName : outputResourceFolderName() + "/" + cssName;
        String url = defaultUrl;
        boolean urlCancelled = false;
        if (urlStrategy != null) {
            HtmlSaveOptions.CssUrlRequestInfo request = new HtmlSaveOptions.CssUrlRequestInfo();
            String proposed = urlStrategy.invoke(request);
            urlCancelled = request.isCustomProcessingCancelled();
            if (!urlCancelled) {
                if (proposed == null || proposed.trim().isEmpty()) throw new IOException("Custom CSS URL strategy returned an empty URL");
                if (splitCss && !proposed.contains("{0}")) {
                    throw new IllegalArgumentException("Inconsistent saving options detected: if 'SplitCssIntoPages' set as 'true' and 'CustomStrategyOfCssUrlCreation' set, then 'CustomStrategyOfCssUrlCreation()' must return formatting string like this one : 'SomeTargetLocation-page_{0}.css' that can be used with string.Format() method to generate URL for this or that page number!");
                }
                url = proposed.replace("{0}", splitCss ? Integer.toString(htmlPageNumber) : "");
            }
        }
        if (urlCancelled && !externalByMode) return null;
        if (saver != null && !urlCancelled) {
            // Custom CSS may use the default resource folder; provide it before
            // invoking user code without manufacturing placeholder resources.
            if (outputFile != null) {
                java.nio.file.Files.createDirectories(outputFile.toAbsolutePath().getParent().resolve(outputResourceFolderName()));
            }
            HtmlSaveOptions.CssSavingInfo info = new HtmlSaveOptions.CssSavingInfo();
            info.setCssNumber(splitCss ? htmlPageNumber : 1);
            info.setSupposedURL(url);
            try (java.io.InputStream content = new java.io.ByteArrayInputStream(css.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
                info.setContentStream(content);
                saver.invoke(info);
            }
        } else {
            if (outputFile == null) throw new IOException("External CSS requires an HTML file destination or a custom CSS saving strategy");
            java.nio.file.Path cssDir = outputFile.toAbsolutePath().getParent().resolve(outputResourceFolderName());
            java.nio.file.Files.createDirectories(cssDir);
            java.nio.file.Files.writeString(cssDir.resolve(cssName), css, java.nio.charset.StandardCharsets.UTF_8);
        }
        if (splitShared) sharedCssUrl = url;
        return url;
    }

    private void appendPageDiv(StringBuilder html, Page page, int pageNum, int htmlPageNum,
                                HtmlSaveOptions options, boolean rightToLeft) throws IOException {
        Rectangle box = page.getCropBox() != null ? page.getCropBox() : page.getMediaBox();
        if (box == null) box = new Rectangle(0, 0, 595, 842); // A4 fallback
        double w = box.getWidth() * options.getScale();
        double h = box.getHeight() * options.getScale();

        // A page's /Rotate (ISO 32000-1 §7.7.3.3, a multiple of 90 applied
        // clockwise when displaying) swaps the visible dimensions for 90/270
        // and turns the whole page. The vector underlay is rasterised by the
        // renderer, which already applies /Rotate, so it is emitted at the
        // DISPLAYED size. The positioned text/image/field layers, however,
        // carry raw (unrotated) PDF coordinates, so they are wrapped in a
        // container that CSS-rotates them into the displayed frame. Without
        // this a landscape-authored /Rotate 270 form (41736) rendered sideways.
        int rotate = ((page.getRotate() % 360) + 360) % 360;
        boolean swap = rotate == 90 || rotate == 270;
        double dispW = swap ? h : w;
        double dispH = swap ? w : h;

        String pageBase = bodyOnly(options)
                ? "position:relative;margin:20px auto;background:white;overflow:hidden;box-shadow:0 2px 8px rgba(0,0,0,0.15);" : "";
        StringBuilder pageStyle = new StringBuilder(pageBase);
        if (!options.isSplitIntoPages()) {
            double margin = options.getAdditionalMarginWidthInPoints() * options.getScale();
            if (options.isPagesFlowTypeDependsOnViewersScreenSize()) {
                pageStyle.append("display:inline-block;vertical-align:top;");
                pageStyle.append(String.format(Locale.US, "margin:%.2fpx;", margin > 0 ? margin : 20.0));
            } else if (margin > 0) {
                pageStyle.append(String.format(Locale.US, "margin:%.2fpx auto;", margin));
            }
        }
        SaveOptions.BorderInfo border = options.getPageBorderIfAny();
        if (border != null) {
            appendBorder(pageStyle, "top", border.getTopStyleIfAny(), options.getScale());
            appendBorder(pageStyle, "right", border.getRightStyleIfAny(), options.getScale());
            appendBorder(pageStyle, "bottom", border.getBottomStyleIfAny(), options.getScale());
            appendBorder(pageStyle, "left", border.getLeftStyleIfAny(), options.getScale());
        }
        html.append(String.format(Locale.US,
            "<div class=\"%s\"%s id=\"p%d\" style=\"%swidth:%.0fpx;height:%.0fpx;\">\n",
            escapeHtml(className(options, "page")), hasPrefix(options) ? " data-aspose-fixed-page=\"1\"" : "", pageNum, pageStyle, dispW, dispH));

        if (options.isFixedLayout()) {
            // Vector graphics first (DOM order matters little — .v carries
            // z-index 0): everything drawn with path/fill/stroke/shading ops
            // would otherwise be lost entirely, blanking charts and shapes.
            // Page-capped: each underlay is a full page render + embedded PNG,
            // which on a thousands-page document means hours and an OOM-sized
            // output string. -Dhtml.vectorUnderlayMaxPages overrides.
            int underlayCap = Integer.getInteger("html.vectorUnderlayMaxPages", 200);
            if (options.isRasterizeVectorGraphics()) {
                if (pageNum <= underlayCap) {
                    // Underlay is already rasterised in the DISPLAYED orientation
                    // (the renderer applies /Rotate), so it fills the .page box.
                    appendVectorUnderlay(html, page, pageNum, htmlPageNum, options, dispW, dispH);
                } else if (pageNum == underlayCap + 1) {
                    LOG.warning("Vector underlay capped at " + underlayCap
                            + " pages — later pages omit vector graphics"
                            + " (-Dhtml.vectorUnderlayMaxPages to raise)");
                }
            }
            // Positioned layers (text/images/fields) carry unrotated PDF
            // coordinates; wrap them so a page /Rotate turns them as a unit.
            boolean wrap = rotate != 0;
            if (wrap) {
                html.append("  <div style=\"")
                    .append(rotationWrapperStyle(rotate, w, h)).append("\">\n");
            }
            // Fixed layout is a pixel-faithful visual copy: every glyph run keeps
            // its absolute PDF coordinate. Emitting detected tables as normal-flow
            // <table> blocks would (a) pull their text out of the positioned flow
            // and (b) stack the tables into a shrink-to-content column at the
            // top-left, collapsing the whole page into a narrow left strip. So in
            // this mode no <table> is emitted — the cell text positions itself.
            List<UriLink> uriLinks = collectUriLinks(page);
            appendFixedLayoutContent(html, page, options, box,
                    java.util.Collections.<Rectangle>emptyList(), uriLinks, rightToLeft);
            appendFormFields(html, page, options, box);
            appendImages(html, page, pageNum, htmlPageNum, options, box);
            appendUriLinks(html, uriLinks, options, box);
            if (wrap) {
                html.append("  </div>\n");
            }
        } else {
            // Reflowable layout: ruled tables render as real <table> markup
            // (PDFNET-39027); their text is excluded from the paragraph flow to
            // avoid duplicates.
            List<Rectangle> tableRects = appendTables(html, page, options, box);
            appendReflowableContent(html, page, options, box, tableRects);
            appendImages(html, page, pageNum, htmlPageNum, options, box);
        }

        html.append("</div>\n");
    }

    private static final class UriLink {
        final String uri;
        final Rectangle rect;
        boolean hasText;
        UriLink(String uri, Rectangle rect) { this.uri = uri; this.rect = rect; }
    }

    /** Collects visible URI link annotations from the original page. */
    private List<UriLink> collectUriLinks(Page page) {
        List<UriLink> links = new ArrayList<>();
        org.aspose.pdf.annotations.AnnotationCollection annotations = page.getAnnotations();
        for (int i = 1; i <= annotations.size(); i++) {
            org.aspose.pdf.annotations.Annotation annotation = annotations.get(i);
            if (!(annotation instanceof org.aspose.pdf.annotations.LinkAnnotation)
                    || annotation.isInvisible() || annotation.isHidden()
                    || annotation.isNoView() || annotation.isReadOnly()) continue;
            try {
                PdfAction action = ((org.aspose.pdf.annotations.LinkAnnotation) annotation).getAction();
                if (!(action instanceof UriAction)) continue;
                String uri = ((UriAction) action).getUri();
                Rectangle rect = annotation.getRect();
                if (!safeLinkUri(uri) || rect == null || rect.getWidth() <= 0 || rect.getHeight() <= 0) continue;
                links.add(new UriLink(uri, rect));
            } catch (IOException | RuntimeException e) {
                LOG.fine("Could not project link annotation: " + e.getMessage());
            }
        }
        return links;
    }

    /** Emits image-only links below the text and interactive-field layers. */
    private void appendUriLinks(StringBuilder html, List<UriLink> links, HtmlSaveOptions options, Rectangle box) {
        for (UriLink link : links) {
            if (link.hasText) continue;
            Rectangle rect = link.rect;
            double scale = options.getScale();
            double left = (rect.getLLX() - box.getLLX()) * scale;
            double top = (box.getURY() - rect.getURY()) * scale;
            html.append("  <a href=\"").append(escapeHtml(link.uri))
                .append("\" aria-label=\"").append(escapeHtml(link.uri))
                .append("\" style=\"position:absolute;z-index:1;")
                .append(String.format(Locale.US, "left:%.1fpx;top:%.1fpx;width:%.1fpx;height:%.1fpx;",
                        left, top, rect.getWidth() * scale, rect.getHeight() * scale))
                .append("\"></a>\n");
        }
    }

    /** Only navigational URI schemes should become browser-executable links. */
    private static boolean safeLinkUri(String uri) {
        if (uri == null || uri.isEmpty() || !uri.equals(uri.trim())) return false;
        for (int i = 0; i < uri.length(); i++) {
            if (Character.isISOControl(uri.charAt(i))) return false;
        }
        int colon = uri.indexOf(':');
        if (colon < 0) return true;
        int delimiter = uri.length();
        for (char c : new char[] {'/', '?', '#'}) {
            int at = uri.indexOf(c);
            if (at >= 0 && at < delimiter) delimiter = at;
        }
        if (delimiter < colon) return true;
        String scheme = uri.substring(0, colon).toLowerCase(Locale.ROOT);
        return scheme.equals("http") || scheme.equals("https") || scheme.equals("mailto")
                || scheme.equals("tel") || scheme.equals("ftp");
    }

    /**
     * CSS for the wrapper that rotates the positioned (text/image/field) layers
     * of a page whose /Rotate is non-zero. The wrapper keeps the UNROTATED
     * content dimensions {@code w×h} and is turned about its top-left corner,
     * then translated back into the visible quadrant so it exactly overlays the
     * displayed .page box. /Rotate is clockwise (ISO 32000-1 §7.7.3.3).
     */
    private static String rotationWrapperStyle(int rotate, double w, double h) {
        String base = "position:absolute;left:0;top:0;transform-origin:0 0;";
        switch (rotate) {
            case 90:
                return base + String.format(Locale.US,
                    "width:%.0fpx;height:%.0fpx;transform:translate(%.0fpx,0) rotate(90deg);", w, h, h);
            case 180:
                return base + String.format(Locale.US,
                    "width:%.0fpx;height:%.0fpx;transform:translate(%.0fpx,%.0fpx) rotate(180deg);", w, h, w, h);
            case 270:
                return base + String.format(Locale.US,
                    "width:%.0fpx;height:%.0fpx;transform:translate(0,%.0fpx) rotate(270deg);", w, h, w);
            default:
                return base + String.format(Locale.US, "width:%.0fpx;height:%.0fpx;", w, h);
        }
    }

    /**
     * Emits every ruled table of the page (detected by {@link TableAbsorber})
     * as an HTML {@code <table>} with one {@code <td>} per detected cell.
     * Border-box-only regions (a single row or column) are left to the text
     * flow. Returns the page rectangles the emitted tables cover so the
     * caller can exclude their text from the regular flow.
     */
    private List<Rectangle> appendTables(StringBuilder html, Page page,
                                         HtmlSaveOptions options, Rectangle box) {
        List<Rectangle> covered = new ArrayList<>();
        org.aspose.pdf.text.TableAbsorber absorber = new org.aspose.pdf.text.TableAbsorber();
        try {
            absorber.visit(page);
        } catch (IOException e) {
            LOG.warning("Table detection failed for HTML export: " + e.getMessage());
            return covered;
        }
        for (org.aspose.pdf.text.AbsorbedTable table : absorber.getTableList()) {
            List<org.aspose.pdf.text.AbsorbedRow> rows = table.getRowList();
            if (rows.size() < 2 || rows.get(0).getCellList().size() < 2) {
                continue;   // plain border box, not tabular content
            }
            Rectangle rect = table.getRectangle();
            // Emit the bare <table> tag (Aspose does the same; PDFNET-39027
            // checks for it literally). Cell geometry is carried by the
            // detected structure, not inline CSS.
            html.append("<table>\n");
            for (org.aspose.pdf.text.AbsorbedRow row : rows) {
                html.append("<tr>");
                for (org.aspose.pdf.text.AbsorbedCell cell : row.getCellList()) {
                    html.append("<td>").append(escapeHtml(cell.getText())).append("</td>");
                }
                html.append("</tr>\n");
            }
            html.append("</table>\n");
            if (rect != null) {
                covered.add(rect);
            }
        }
        return covered;
    }

    /** Whether the text position lies inside any of the covered rectangles. */
    private static boolean insideAny(List<Rectangle> rects, Position pos) {
        if (pos == null || rects.isEmpty()) {
            return false;
        }
        for (Rectangle r : rects) {
            if (pos.getXIndent() >= r.getLLX() - 1 && pos.getXIndent() <= r.getURX() + 1
                    && pos.getYIndent() >= r.getLLY() - 1 && pos.getYIndent() <= r.getURY() + 1) {
                return true;
            }
        }
        return false;
    }

    // ── Fixed Layout ──

    private void appendFixedLayoutContent(StringBuilder html, Page page,
                                           HtmlSaveOptions options, Rectangle box,
                                           List<Rectangle> tableRects, List<UriLink> uriLinks,
                                           boolean rightToLeft) {
        double scale = options.getScale();
        double pageH = box.getHeight();

        // Type 3 fonts with no /ToUnicode yield non-recoverable text (their glyph
        // codes map only to drawing procedures). Emitting them as spans prints
        // the raw codes as garbage over the page; the vector underlay renders the
        // real glyphs instead (see appendVectorUnderlay). Skip such fragments.
        java.util.Set<String> type3NoUni = type3NoUnicodeFontNames(page);

        TextFragmentAbsorber absorber = new TextFragmentAbsorber();
        try {
            page.accept(absorber);
        } catch (IOException e) {
            LOG.warning("Failed to extract text from page: " + e.getMessage());
            return;
        }

        PendingSpan pending = null;
        for (TextFragment tf : absorber.getTextFragments()) {
            if (insideAny(tableRects, tf.getPosition())) {
                if (pending != null) pending.emit(html, scale, pageH, options, this);
                pending = null;
                continue;   // already rendered inside a <table>
            }
            if (tf.getTextState() != null
                    && type3NoUni.contains(tf.getTextState().getFontName())) {
                if (pending != null) pending.emit(html, scale, pageH, options, this);
                pending = null;
                continue;   // non-extractable Type 3 — carried by the vector underlay
            }
            List<TextSegment> segments = tf.getSegments();
            if (segments == null || segments.isEmpty()) {
                pending = accumulateSpan(pending, tf.getText(), tf.getPosition(), tf.getRectangle(),
                        tf.getTextState(), html, scale, pageH, options, uriLinks, box, rightToLeft);
                continue;
            }
            for (TextSegment seg : segments) {
                pending = accumulateSpan(pending, seg.getText(), seg.getPosition(), seg.getRectangle(),
                        seg.getTextState(), html, scale, pageH, options, uriLinks, box, rightToLeft);
            }
        }
        if (pending != null) pending.emit(html, scale, pageH, options, this);
    }

    /** A positioned span waiting for a possible same-style continuation. */
    private static final class PendingSpan {
        final StringBuilder text;
        Position position;
        final TextState state;
        final UriLink link;
        Rectangle lastBounds;
        boolean rtlNumeric;

        PendingSpan(String text, Position position, Rectangle bounds, TextState state, UriLink link) {
            this.text = new StringBuilder(text);
            this.position = position;
            this.lastBounds = bounds;
            this.state = state;
            this.link = link;
        }

        void emit(StringBuilder html, double scale, double pageH, HtmlSaveOptions options,
                  PdfToHtmlConverter converter) {
            if (link != null) html.append("  <a href=\"").append(escapeHtml(link.uri)).append("\">");
            converter.appendTextSpan(html, text.toString(), position, state, scale, pageH, options, rtlNumeric);
            if (link != null) html.append("</a>\n");
        }
    }

    private PendingSpan accumulateSpan(PendingSpan pending, String text, Position position,
                                       Rectangle bounds, TextState state, StringBuilder html,
                                       double scale, double pageH, HtmlSaveOptions options,
                                       List<UriLink> links, Rectangle box, boolean rightToLeft) {
        UriLink link = linkForBounds(links, bounds, box);
        if (rightToLeft && pending != null && pending.link == link
                && canJoinRtlNumeric(pending, text, position, bounds, state)) {
            pending.text.insert(0, text);
            pending.position = position;
            pending.lastBounds = bounds;
            pending.rtlNumeric = true;
            return pending;
        }
        if (pending != null && !pending.rtlNumeric && pending.link == link
                && canJoinWord(pending, text, position, bounds, state)) {
            pending.text.append(text);
            pending.lastBounds = bounds;
            return pending;
        }
        if (pending != null) pending.emit(html, scale, pageH, options, this);
        if (text == null || text.trim().isEmpty() || position == null) return null;
        if (link != null) link.hasText = true;
        return new PendingSpan(text, position, bounds, state, link);
    }

    /**
     * A PDF may paint the pieces of a number in an RTL line from right to
     * left. Join only contiguous, same-style ASCII numeric/punctuation pieces;
     * preserve the order within each piece and leave surrounding RTL text in
     * its own positioned span. PDF 1.7 section 9.4 permits either paint order.
     */
    private static boolean canJoinRtlNumeric(PendingSpan previous, String text, Position position,
                                             Rectangle bounds, TextState state) {
        if (text == null || text.trim().isEmpty() || position == null || bounds == null
                || previous.lastBounds == null || previous.position == null
                || !numericPunctuation(previous.text) || !numericPunctuation(text)
                || !containsAsciiDigit(previous.text, text)
                || !sameTextState(previous.state, state)
                || Math.abs(previous.position.getYIndent() - position.getYIndent()) > 0.1) return false;
        Rectangle prior = previous.lastBounds;
        if (bounds.getLLX() >= prior.getLLX() || bounds.getURX() >= prior.getURX()) return false;
        double size = state != null && state.getFontSize() > 0 ? state.getFontSize() : 12;
        double gap = prior.getLLX() - bounds.getURX();
        return gap >= -Math.max(0.15, size * 0.03) && gap <= Math.max(0.25, size * 0.05);
    }

    private static boolean numericPunctuation(CharSequence value) {
        if (value.length() == 0) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(c >= '0' && c <= '9') && " ()[]{}-+.,:/%".indexOf(c) < 0) return false;
        }
        return true;
    }

    private static boolean containsAsciiDigit(CharSequence first, CharSequence second) {
        for (CharSequence value : new CharSequence[] {first, second}) {
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                if (c >= '0' && c <= '9') return true;
            }
        }
        return false;
    }

    /** Text extraction returns crop-relative bounds; annotations use page coordinates. */
    private static UriLink linkForBounds(List<UriLink> links, Rectangle bounds, Rectangle box) {
        if (bounds == null) return null;
        double x = (bounds.getLLX() + bounds.getURX()) / 2 + box.getLLX();
        double y = (bounds.getLLY() + bounds.getURY()) / 2 + box.getLLY();
        for (UriLink link : links) {
            Rectangle r = link.rect;
            if (x >= r.getLLX() && x <= r.getURX() && y >= r.getLLY() && y <= r.getURY()) return link;
        }
        return null;
    }

    /**
     * Rejoins a word divided by PDF text-show operators only when the source
     * baselines, formatting and glyph bounds show a continuous run. Distinct
     * columns, lines and style changes must retain independently positioned spans.
     */
    private static boolean canJoinWord(PendingSpan previous, String text, Position position,
                                       Rectangle bounds, TextState state) {
        if (text == null || text.isEmpty() || position == null || bounds == null
                || previous.lastBounds == null || previous.position == null || previous.text.length() == 0) {
            return false;
        }
        if (!Character.isLetterOrDigit(previous.text.codePointBefore(previous.text.length()))
                || !Character.isLetterOrDigit(text.codePointAt(0))) return false;
        if (Math.abs(previous.position.getYIndent() - position.getYIndent()) > 0.1) return false;
        double gap = bounds.getLLX() - previous.lastBounds.getURX();
        double size = state != null && state.getFontSize() > 0 ? state.getFontSize() : 12;
        if (gap < -0.15 || gap > Math.max(0.25, size * 0.03)) return false;
        return sameTextState(previous.state, state);
    }

    private static boolean sameTextState(TextState a, TextState b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        return Objects.equals(a.getFontName(), b.getFontName())
                && Objects.equals(a.getForegroundColor(), b.getForegroundColor())
                && Objects.equals(a.getBackgroundColor(), b.getBackgroundColor())
                && Double.compare(a.getFontSize(), b.getFontSize()) == 0
                && Double.compare(a.getHorizontalScaling(), b.getHorizontalScaling()) == 0
                // Tiny spacing differences commonly result from PDF numeric
                // rounding and are below this exporter's 0.1px coordinate precision.
                && Math.abs(a.getCharacterSpacing() - b.getCharacterSpacing()) <= 0.01
                && Math.abs(a.getWordSpacing() - b.getWordSpacing()) <= 0.01
                && Double.compare(a.getTextRise(), b.getTextRise()) == 0
                && a.getRenderingMode() == b.getRenderingMode()
                && a.getFontStyle() == b.getFontStyle()
                && a.isInvisible() == b.isInvisible()
                && a.isUnderline() == b.isUnderline()
                && a.isStrikeOut() == b.isStrikeOut();
    }

    private void appendTextSpan(StringBuilder html, String text, Position pos,
                                 TextState ts, double scale, double pageH,
                                 HtmlSaveOptions options, boolean rtlNumeric) {
        if (text == null || text.trim().isEmpty()) return;
        if (pos == null) return;

        // TextExtractor already normalises every Position to the page box's
        // lower-left origin (it subtracts page.getRect()'s LLX/LLY — see
        // TextExtractor#flushText). The page box used here (getCropBox() with a
        // MediaBox fallback) is the SAME box, so the coordinates are already
        // box-relative; subtracting the origin again shifts the whole text
        // layer off-page. A page with a non-zero-origin CropBox (e.g. p2:
        // CropBox LLX 716 inside a wide MediaBox) rendered completely blank
        // because every span landed at a large negative left.
        double x = pos.getXIndent() * scale;
        double fontSize = (ts != null && ts.getFontSize() > 0) ? ts.getFontSize() * scale : 12 * scale;
        double y = (pageH - pos.getYIndent()) * scale - fontSize * 0.8;

        StringBuilder style = new StringBuilder();
        if (bodyOnly(options)) style.append("position:absolute;white-space:pre;z-index:2;");
        if (rtlNumeric) style.append("direction:ltr;unicode-bidi:isolate;");
        style.append(String.format(Locale.US, "left:%.1fpx;top:%.1fpx;font-size:%.1fpx;", x, y, fontSize));

        if (ts != null) {
            String fontFamily = mapFontToCSS(ts.getFontName());
            style.append("font-family:").append(fontFamily).append(';');

            String fn = ts.getFontName();
            if (fn != null) {
                String lower = fn.toLowerCase();
                if (lower.contains("bold")) style.append("font-weight:bold;");
                if (lower.contains("italic") || lower.contains("oblique"))
                    style.append("font-style:italic;");
            }

            Color fg = ts.getForegroundColor();
            if (fg != null) {
                int r = clamp255(fg.getR());
                int g = clamp255(fg.getG());
                int b = clamp255(fg.getB());
                if (r != 0 || g != 0 || b != 0) {
                    style.append(String.format("color:rgb(%d,%d,%d);", r, g, b));
                }
            }
        }

        html.append("  <span class=\"").append(escapeHtml(className(options, "t"))).append("\" style=\"")
            .append(style).append("\">")
            .append(escapeHtml(text))
            .append("</span>\n");
    }

    // ── Reflowable Layout ──

    private void appendReflowableContent(StringBuilder html, Page page,
                                          HtmlSaveOptions options, Rectangle box,
                                          List<Rectangle> tableRects) {
        TextFragmentAbsorber absorber = new TextFragmentAbsorber();
        try {
            page.accept(absorber);
        } catch (IOException e) {
            LOG.warning("Failed to extract text from page: " + e.getMessage());
            return;
        }

        List<TextFragment> fragments = new ArrayList<>();
        for (TextFragment tf : absorber.getTextFragments()) {
            if (insideAny(tableRects, tf.getPosition())) {
                continue;   // already rendered inside a <table>
            }
            fragments.add(tf);
        }
        if (fragments.isEmpty()) return;

        // Group into lines by Y-coordinate (tolerance ±2pt)
        List<List<TextFragment>> lines = groupIntoLines(fragments, 2.0);

        // Group lines into paragraphs by inter-line gap
        List<List<List<TextFragment>>> paragraphs = groupIntoParagraphs(lines);

        for (List<List<TextFragment>> para : paragraphs) {
            double maxSize = 0;
            for (List<TextFragment> line : para) {
                for (TextFragment tf : line) {
                    TextState ts = tf.getTextState();
                    if (ts != null && ts.getFontSize() > maxSize) maxSize = ts.getFontSize();
                }
            }
            String tag = maxSize >= 20 ? "h1" : maxSize >= 16 ? "h2" : maxSize >= 13 ? "h3" : "p";

            html.append('<').append(tag).append('>');
            for (int li = 0; li < para.size(); li++) {
                List<TextFragment> line = para.get(li);
                line.sort(Comparator.comparingDouble(f ->
                    f.getPosition() != null ? f.getPosition().getXIndent() : 0));
                for (TextFragment tf : line) {
                    String text = tf.getText();
                    if (text == null || text.isEmpty()) continue;

                    TextState ts = tf.getTextState();
                    boolean isBold = false, isItalic = false;
                    if (ts != null && ts.getFontName() != null) {
                        String fn = ts.getFontName().toLowerCase();
                        isBold = fn.contains("bold");
                        isItalic = fn.contains("italic") || fn.contains("oblique");
                    }

                    if (isBold) html.append("<b>");
                    if (isItalic) html.append("<i>");
                    html.append(escapeHtml(text));
                    if (isItalic) html.append("</i>");
                    if (isBold) html.append("</b>");
                }
                if (li < para.size() - 1) html.append(' ');
            }
            html.append("</").append(tag).append(">\n");
        }
    }

    private List<List<TextFragment>> groupIntoLines(List<TextFragment> fragments, double tolerance) {
        fragments.sort(Comparator.comparingDouble(f ->
            f.getPosition() != null ? -f.getPosition().getYIndent() : 0));

        List<List<TextFragment>> lines = new ArrayList<>();
        List<TextFragment> currentLine = new ArrayList<>();
        double currentY = Double.NaN;

        for (TextFragment tf : fragments) {
            if (tf.getPosition() == null) continue;
            double y = tf.getPosition().getYIndent();
            if (Double.isNaN(currentY) || Math.abs(y - currentY) <= tolerance) {
                currentLine.add(tf);
                if (Double.isNaN(currentY)) currentY = y;
            } else {
                if (!currentLine.isEmpty()) lines.add(currentLine);
                currentLine = new ArrayList<>();
                currentLine.add(tf);
                currentY = y;
            }
        }
        if (!currentLine.isEmpty()) lines.add(currentLine);
        return lines;
    }

    private List<List<List<TextFragment>>> groupIntoParagraphs(List<List<TextFragment>> lines) {
        List<List<List<TextFragment>>> paragraphs = new ArrayList<>();
        List<List<TextFragment>> currentPara = new ArrayList<>();

        double prevY = Double.NaN;
        for (List<TextFragment> line : lines) {
            double lineY = line.get(0).getPosition().getYIndent();
            double fontSize = 12;
            TextState ts = line.get(0).getTextState();
            if (ts != null && ts.getFontSize() > 0) fontSize = ts.getFontSize();

            if (!Double.isNaN(prevY) && Math.abs(prevY - lineY) > fontSize * 2.0) {
                if (!currentPara.isEmpty()) paragraphs.add(currentPara);
                currentPara = new ArrayList<>();
            }
            currentPara.add(line);
            prevY = lineY;
        }
        if (!currentPara.isEmpty()) paragraphs.add(currentPara);
        return paragraphs;
    }

    // ── Vector underlay ──

    /**
     * Renders the page's vector content (paths, fills, strokes, shadings —
     * text and raster images suppressed) and, when it is not blank, emits it
     * as an absolutely positioned full-page {@code <img class="v">} behind the
     * text and image layers. This is what keeps charts, filled shapes, rules
     * and gradients visible in fixed-layout HTML.
     */
    /**
     * Resource names of this page's Type 3 fonts whose text is UNRECOVERABLE —
     * a Type 3 font with no /ToUnicode AND whose /Encoding /Differences glyph
     * names do not resolve to Unicode via the Adobe Glyph List (e.g. the custom
     * {@code /1 /2 /3 …} names of 43255). Those fragments extract as raw byte
     * codes (garbage), so they are dropped from the positioned text layer and
     * rendered as graphics by the vector underlay instead.
     *
     * <p>A Type 3 font whose Differences use standard glyph names ({@code /t
     * /r /u …}) extracts as real text and is LEFT as spans — dropping it would
     * lose readable, correctly-positioned content (regression on
     * 3362589-trustsecurityworkshop, a Type 3 font with AGL-mappable names).
     * Empty set when the page has no such font. Never throws.</p>
     */
    public static java.util.Set<String> type3NoUnicodeFontNames(Page page) {
        java.util.Set<String> out = java.util.Collections.emptySet();
        try {
            org.aspose.pdf.Resources res = page.getResources();
            org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts =
                    res != null ? res.getFonts() : null;
            if (fonts == null) return out;
            for (org.aspose.pdf.engine.pdfobjects.PdfName key : fonts.keySet()) {
                org.aspose.pdf.engine.pdfobjects.PdfBase f = fonts.get(key.getName());
                if (f instanceof org.aspose.pdf.engine.pdfobjects.PdfObjectReference) {
                    f = ((org.aspose.pdf.engine.pdfobjects.PdfObjectReference) f).dereference();
                }
                if (!(f instanceof org.aspose.pdf.engine.pdfobjects.PdfDictionary)) continue;
                org.aspose.pdf.engine.pdfobjects.PdfDictionary fd =
                        (org.aspose.pdf.engine.pdfobjects.PdfDictionary) f;
                if ("Type3".equals(fd.getNameAsString("Subtype"))
                        && fd.get("ToUnicode") == null
                        && !encodingNamesResolveToUnicode(fd)) {
                    if (out.isEmpty()) out = new java.util.HashSet<>();
                    out.add(key.getName());
                }
            }
        } catch (Exception e) {
            LOG.fine("Type3 font scan failed: " + e.getMessage());
        }
        return out;
    }

    /**
     * True when the font's {@code /Encoding /Differences} maps the majority of
     * its glyph names to Unicode via the Adobe Glyph List — i.e. text extraction
     * yields real characters. Absent Differences (a base encoding only) also
     * counts as resolvable (standard encoding). Used to tell an extractable
     * Type 3 font from one whose custom names produce garbage.
     */
    private static boolean encodingNamesResolveToUnicode(
            org.aspose.pdf.engine.pdfobjects.PdfDictionary fontDict) {
        try {
            org.aspose.pdf.engine.pdfobjects.PdfBase enc = fontDict.get("Encoding");
            if (enc instanceof org.aspose.pdf.engine.pdfobjects.PdfObjectReference) {
                enc = ((org.aspose.pdf.engine.pdfobjects.PdfObjectReference) enc).dereference();
            }
            if (!(enc instanceof org.aspose.pdf.engine.pdfobjects.PdfDictionary)) {
                return true; // named/base encoding → standard glyph names
            }
            org.aspose.pdf.engine.pdfobjects.PdfBase diff =
                    ((org.aspose.pdf.engine.pdfobjects.PdfDictionary) enc).get("Differences");
            if (diff instanceof org.aspose.pdf.engine.pdfobjects.PdfObjectReference) {
                diff = ((org.aspose.pdf.engine.pdfobjects.PdfObjectReference) diff).dereference();
            }
            if (!(diff instanceof org.aspose.pdf.engine.pdfobjects.PdfArray)) {
                return true; // no Differences → base encoding
            }
            org.aspose.pdf.engine.pdfobjects.PdfArray da =
                    (org.aspose.pdf.engine.pdfobjects.PdfArray) diff;
            int total = 0, mapped = 0;
            for (int i = 0; i < da.size(); i++) {
                org.aspose.pdf.engine.pdfobjects.PdfBase e = da.get(i);
                if (!(e instanceof org.aspose.pdf.engine.pdfobjects.PdfName)) continue;
                String gn = ((org.aspose.pdf.engine.pdfobjects.PdfName) e).getName();
                if (".notdef".equals(gn)) continue;
                total++;
                if (org.aspose.pdf.engine.font.AdobeGlyphList.getUnicode(gn) >= 0) mapped++;
            }
            if (total == 0) return true;
            return mapped * 2 >= total; // majority resolvable → treat as text
        } catch (Exception e) {
            return true; // on any doubt, keep as text (never drop readable content)
        }
    }

    private void appendVectorUnderlay(StringBuilder html, Page page, int pageNum, int htmlPageNum,
                                      HtmlSaveOptions options, double wPx, double hPx) throws IOException {
        String data;
        try {
            // The .i image layer carries rasters that ImagePlacementAbsorber
            // surfaces (images painted with Do). But a page can also paint
            // rasters through mechanisms the absorber does not report — an
            // image-based tiling/shading pattern (a PowerPoint slide's photo
            // background is a pattern fill) or an inline BI/ID/EI image. Those
            // land in NO layer: not text, not .i, and normally not the underlay
            // either (it suppresses rasters). So when the page has no discrete
            // image placements, let the underlay keep raster content so the
            // pattern/inline background survives; when placements do exist we
            // still suppress to avoid painting the .i rasters twice.
            boolean hasPlacements = false;
            try {
                ImagePlacementAbsorber probe = new ImagePlacementAbsorber();
                page.accept(probe);
                hasPlacements = !probe.getImagePlacements().isEmpty();
            } catch (Exception ignore) {
                // absorber failure → default to suppressing (safe: current behavior)
                hasPlacements = true;
            }
            org.aspose.pdf.engine.render.PdfPageRenderer renderer =
                    new org.aspose.pdf.engine.render.PdfPageRenderer();
            renderer.setSuppressText(true);
            renderer.setSuppressRasterImages(hasPlacements);
            // Non-extractable Type 3 glyphs are dropped from the text layer
            // (they would print as garbage codes); keep them painted here so the
            // underlay carries them as the graphics they actually are.
            renderer.setSuppressTextKeepType3(!type3NoUnicodeFontNames(page).isEmpty());
            // 2x the CSS pixel density so the underlay stays crisp when the
            // browser composites it under the text.
            double dpi = 144.0 * options.getScale();
            BufferedImage img = renderer.renderPage(page, dpi, dpi);
            if (img == null || isBlank(img)) {
                return;
            }
            data = "data:image/png;base64," + imageToBase64(img);
        } catch (Exception e) {
            LOG.fine("Vector underlay render failed: " + e.getMessage());
            return;
        }
        String source = resourceUrl(data, pageNum, htmlPageNum, options);
        html.append(String.format(Locale.US,
                "  <img class=\"%s\"%s style=\"%swidth:%.0fpx;height:%.0fpx;\" src=\"%s\"/>\n",
                escapeHtml(className(options, "v")), hasPrefix(options) ? " data-aspose-vector-underlay=\"1\"" : "",
                bodyOnly(options) ? "position:absolute;left:0;top:0;z-index:0;" : "", wPx, hPx, escapeHtml(source)));
    }

    /** True when every sampled pixel is white or fully transparent. */
    private static boolean isBlank(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        int step = Math.max(1, Math.min(w, h) / 512); // sample, don't scan 4k²
        for (int y = 0; y < h; y += step) {
            for (int x = 0; x < w; x += step) {
                int argb = img.getRGB(x, y);
                int a = argb >>> 24;
                if (a < 8) {
                    continue;
                }
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                if (r < 248 || g < 248 || b < 248) {
                    return false;
                }
            }
        }
        return true;
    }

    // ── Images ──

    private void appendImages(StringBuilder html, Page page, int pageNum, int htmlPageNum,
                               HtmlSaveOptions options, Rectangle box) throws IOException {

        double scale = options.getScale();
        double pageH = box.getHeight();

        ImagePlacementAbsorber imgAbsorber = new ImagePlacementAbsorber();
        try {
            page.accept(imgAbsorber);
        } catch (IOException e) {
            LOG.warning("Failed to extract images from page: " + e.getMessage());
            return;
        }

        List<ImagePlacement> placements = imgAbsorber.getImagePlacements();
        boolean mergeTiles = false;
        if (options.isTryMergeAdjacentSameBackgroundImages()) {
            try { mergeTiles = HtmlAdjacentImageMerger.safeImageOnlyPage(page, placements); }
            catch (IOException | RuntimeException e) { LOG.fine("Image tiles cannot be safely merged: " + e.getMessage()); }
        }
        for (int index = 0; index < placements.size(); index++) {
            ImagePlacement placement = placements.get(index);
            Rectangle rect = placement.getRectangle();
            if (rect == null) continue;

            String data;
            try {
                BufferedImage bimg = null;
                if (mergeTiles) {
                    int end = HtmlAdjacentImageMerger.runEnd(placements, index, box);
                    if (end > index + 1) {
                        HtmlAdjacentImageMerger.Merged merged = HtmlAdjacentImageMerger.merge(placements, index, end);
                        if (merged != null) {
                            bimg = merged.image;
                            rect = merged.rectangle;
                            index = end - 1;
                        }
                    }
                }
                if (bimg == null) bimg = placement.getImage().toBufferedImage();
                if (bimg == null) continue;
                // Cap the embedded raster at 2x its on-page CSS pixel size: the
                // browser can never show more detail, and full-resolution scans
                // (a 300-dpi A4 photo per page across hundreds of pages) blow
                // the base64 output — and the heap — by an order of magnitude.
                data = HtmlImageEncoder.dataUri(bimg, rect.getWidth() * scale, rect.getHeight() * scale);
            } catch (Exception e) {
                LOG.fine("Failed to convert image: " + e.getMessage());
                continue;
            }
            double x = (rect.getLLX() - box.getLLX()) * scale;
            double y = (pageH - (rect.getURY() - box.getLLY())) * scale;
            double w = rect.getWidth() * scale;
            double h = rect.getHeight() * scale;
            String source = resourceUrl(data, pageNum, htmlPageNum, options);
            html.append(String.format(Locale.US,
                    "  <img class=\"%s\" style=\"%sleft:%.0fpx;top:%.0fpx;width:%.0fpx;height:%.0fpx;\" src=\"%s\"/>\n",
                    escapeHtml(className(options, "i")), bodyOnly(options) ? "position:absolute;z-index:1;" : "", x, y, w, h, escapeHtml(source)));
        }
    }

    /** Delivers an encoded image to the custom saver or uses the regular fallback. */
    private String resourceUrl(String data, int pageNum, int htmlPageNum, HtmlSaveOptions options) throws IOException {
        HtmlSaveOptions.ResourceSavingStrategy strategy = options.getCustomResourceSavingStrategy();
        if (strategy == null && options.isEmbedImages()) return data;
        int comma = data.indexOf(',');
        if (comma < 0) throw new IOException("Invalid encoded image resource");
        String extension = data.startsWith("data:image/jpeg;") ? ".jpg" : ".png";
        byte[] bytes = Base64.getDecoder().decode(data.substring(comma + 1));
        String name = "img_p" + pageNum + "_" + (++resourceCounter) + extension;
        if (strategy != null) {
            HtmlSaveOptions.HtmlImageSavingInfo info = new HtmlSaveOptions.HtmlImageSavingInfo(bytes, name);
            info.setPdfHostPageNumber(pageNum);
            info.setHtmlHostPageNumber(htmlPageNum);
            info.setImageType(".jpg".equals(extension) ? HtmlSaveOptions.HtmlImageType.Jpeg : HtmlSaveOptions.HtmlImageType.Png);
            info.setParentType(HtmlSaveOptions.ImageParentTypes.HtmlPage);
            String url = strategy.invoke(info);
            if (!info.isCustomProcessingCancelled()) {
                if (url == null || url.trim().isEmpty()) throw new IOException("Custom resource saving strategy returned an empty URL for " + name);
                if (url.indexOf('\"') >= 0 || url.indexOf('\'') >= 0 || url.indexOf('\n') >= 0 || url.indexOf('\r') >= 0) {
                    throw new IllegalArgumentException("Custom resource saving method returned resource path that contains char(s) forbidden in that context (('\"' or ''' or '\n' or '\r')).");
                }
                return url;
            }
        }
        if (options.isEmbedImages()) return data;
        if (outputFile == null) throw new IOException("Cancelled external resource requires a file destination: " + name);
        String folderName = outputResourceFolderName();
        java.nio.file.Path dir = outputFile.toAbsolutePath().getParent().resolve(folderName);
        java.nio.file.Files.createDirectories(dir);
        java.nio.file.Path resource = dir.resolve(name);
        int suffix = 1;
        while (true) {
            try {
                java.nio.file.Files.write(resource, bytes, java.nio.file.StandardOpenOption.CREATE_NEW);
                break;
            } catch (java.nio.file.FileAlreadyExistsException e) {
                String base = name.substring(0, name.length() - extension.length());
                resource = dir.resolve(base + "_" + suffix++ + extension);
            }
        }
        return folderName + "/" + resource.getFileName();
    }

    private String outputResourceFolderName() {
        String fileName = outputFile.getFileName().toString();
        int dot = fileName.lastIndexOf('.');
        return (dot > 0 ? fileName.substring(0, dot) : fileName) + "_files";
    }

    // ── Utilities ──

    private static boolean bodyOnly(HtmlSaveOptions options) {
        return options.getHtmlMarkupGenerationMode() == HtmlSaveOptions.HtmlMarkupGenerationModes.WriteOnlyBodyContent;
    }

    /** Emits one outside border edge without changing the PDF content box. */
    private static void appendBorder(StringBuilder css, String edge, SaveOptions.BorderPartStyle style, double scale) {
        if (style == null) return;
        if (style.getLineType() == SaveOptions.HtmlBorderLineType.None) {
            css.append("border-").append(edge).append(":none;");
            return;
        }
        java.awt.Color color = style.getColor();
        css.append("border-").append(edge).append(':')
                .append(String.format(Locale.US, "%.2fpx ", style.getWidthInPoints() * scale))
                .append(style.getLineType().name().toLowerCase(Locale.ROOT)).append(' ');
        if (color.getAlpha() == 255) {
            css.append(String.format(Locale.US, "rgb(%d,%d,%d);", color.getRed(), color.getGreen(), color.getBlue()));
        } else {
            css.append(String.format(Locale.US, "rgba(%d,%d,%d,%.3f);", color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha() / 255.0));
        }
    }

    private static boolean hasPrefix(HtmlSaveOptions options) {
        String prefix = options.getCssPrefix();
        return prefix != null && !prefix.isEmpty();
    }

    /** Dot-prefixed tokens before the last one supply CSS ancestor classes. */
    private static String className(HtmlSaveOptions options, String base) {
        String prefix = options.getCssPrefix();
        if (prefix == null || prefix.isEmpty()) return base;
        StringBuilder classes = new StringBuilder();
        String[] parts = prefix.trim().split("\\s+");
        for (String part : parts) {
            if (part.startsWith(".")) part = part.substring(1);
            if (part.isEmpty()) continue;
            if (classes.length() != 0) classes.append(' ');
            classes.append(part);
        }
        if (classes.length() == 0) return base;
        for (int i = 0; i < prefix.length(); i++) {
            if (Character.isISOControl(prefix.charAt(i))) throw new IllegalArgumentException("CSS class prefix must not contain controls");
        }
        return classes.append(base).toString();
    }

    private static String contextClasses(HtmlSaveOptions options) {
        String value = className(options, "");
        int lastSpace = value.lastIndexOf(' ');
        return lastSpace < 0 ? "" : value.substring(0, lastSpace);
    }

    private static String cssSelector(HtmlSaveOptions options, String base) {
        String[] tokens = className(options, base).split(" ");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < tokens.length; i++) {
            if (i == tokens.length - 1 && i != 0) out.append(' ');
            out.append('.').append(cssIdentifier(tokens[i]));
        }
        return out.toString();
    }

    /** Escapes arbitrary non-whitespace HTML class tokens as CSS identifiers. */
    private static String cssIdentifier(String token) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < token.length();) {
            int cp = token.codePointAt(i);
            boolean digit = cp >= '0' && cp <= '9';
            boolean safe = cp >= 'a' && cp <= 'z' || cp >= 'A' && cp <= 'Z'
                    || cp == '_' || cp == '-'
                    || digit && i > 0 && !(i == 1 && token.charAt(0) == '-');
            if (safe) out.appendCodePoint(cp);
            else out.append('\\').append(Integer.toHexString(cp)).append(' ');
            i += Character.charCount(cp);
        }
        return out.toString();
    }

    private static String imageToBase64(BufferedImage img) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return java.util.Base64.getEncoder().encodeToString(baos.toByteArray());
    }

    /** Maps a PDF font name to a CSS font-family string. */
    public static String mapFontToCSS(String pdfFontName) {
        if (pdfFontName == null) return "'Helvetica',sans-serif";
        String lower = pdfFontName.toLowerCase();
        if (lower.contains("courier")) return "'Courier New',monospace";
        if (lower.contains("times")) return "'Times New Roman',serif";
        if (lower.contains("arial") || lower.contains("helvetica")) return "'Helvetica','Arial',sans-serif";
        if (lower.contains("symbol")) return "'Symbol',serif";
        if (lower.contains("zapf")) return "'ZapfDingbats',serif";
        return "'" + pdfFontName + "',sans-serif";
    }

    /** Escapes special HTML characters in text. */
    /**
     * Emits every Widget annotation of the page as an absolutely positioned,
     * transparent HTML control ({@code <input>}/{@code <select>}/
     * {@code <textarea>}/{@code <button>}) so the exported page is fillable.
     * The printed field frames come from the vector underlay; the controls add
     * only the interaction. Field facts (type, name, value, options) are
     * resolved through the shared IR helper
     * {@link org.aspose.pdf.sdm.reader.WidgetFieldInfo}.
     */
    private void appendFormFields(StringBuilder html, Page page,
                                  HtmlSaveOptions options, Rectangle box) {
        org.aspose.pdf.annotations.AnnotationCollection annots = page.getAnnotations();
        if (annots == null) {
            return;
        }
        double scale = options.getScale();
        double pageH = box.getHeight();
        for (int i = 1; i <= annots.getCount(); i++) {
            org.aspose.pdf.annotations.Annotation ann = annots.get(i);
            if (ann == null || !"Widget".equals(ann.getSubtype())) {
                continue;
            }
            Rectangle r = ann.getRect();
            if (r == null || r.getWidth() <= 0 || r.getHeight() <= 0) {
                continue;
            }
            org.aspose.pdf.sdm.reader.WidgetFieldInfo info =
                    org.aspose.pdf.sdm.reader.WidgetFieldInfo.resolve(ann.getPdfDictionary());
            if (info == null) {
                continue;
            }
            double x = (r.getLLX() - box.getLLX()) * scale;
            double y = (pageH - (r.getURY() - box.getLLY())) * scale;
            double w = r.getWidth() * scale;
            double h = r.getHeight() * scale;
            String pos = String.format(Locale.US,
                    "left:%.1fpx;top:%.1fpx;width:%.1fpx;height:%.1fpx;", x, y, w, h);
            if (bodyOnly(options)) pos = "position:absolute;z-index:3;box-sizing:border-box;background:transparent;border:none;padding:0;margin:0;font:inherit;" + pos;
            String name = info.getName() == null ? "" :
                    " name=\"" + escapeHtml(info.getName()) + "\"";
            boolean xhtml = options.getDocumentType() == HtmlDocumentType.Xhtml;
            String ro = info.isReadOnly() ? (xhtml ? " readonly=\"readonly\"" : " readonly") : "";
            switch (info.getKind()) {
                case CHECKBOX:
                case RADIO: {
                    html.append("<input class=\"").append(escapeHtml(className(options, "f"))).append("\" type=\"")
                        .append(info.getKind() == org.aspose.pdf.sdm.FormField.Kind.RADIO
                                ? "radio" : "checkbox")
                        .append('"').append(name);
                    if (info.getExportValue() != null) {
                        html.append(" value=\"").append(escapeHtml(info.getExportValue())).append('"');
                    }
                    if (info.isChecked()) {
                        html.append(xhtml ? " checked=\"checked\"" : " checked");
                    }
                    html.append(" style=\"").append(pos).append("\"/>\n");
                    break;
                }
                case COMBOBOX:
                case LISTBOX: {
                    html.append("<select class=\"").append(escapeHtml(className(options, "f"))).append('"').append(name)
                        .append(" style=\"").append(pos).append("\">\n");
                    for (String opt : info.getOptions()) {
                        String o = opt == null ? "" : opt;
                        html.append("<option");
                        if (o.equals(info.getValue())) {
                            html.append(xhtml ? " selected=\"selected\"" : " selected");
                        }
                        html.append('>').append(escapeHtml(o)).append("</option>\n");
                    }
                    html.append("</select>\n");
                    break;
                }
                case BUTTON: {
                    html.append("<button class=\"").append(escapeHtml(className(options, "f"))).append("\" type=\"button\"").append(name)
                        .append(" style=\"").append(pos).append("\">")
                        .append(escapeHtml(info.getValue() == null ? "" : info.getValue()))
                        .append("</button>\n");
                    break;
                }
                default: { // TEXT / SIGNATURE
                    if (info.isMultiline()) {
                        html.append("<textarea class=\"").append(escapeHtml(className(options, "f"))).append('"').append(name).append(ro)
                            .append(" style=\"").append(pos).append("\">")
                            .append(escapeHtml(info.getValue() == null ? "" : info.getValue()))
                            .append("</textarea>\n");
                    } else {
                        html.append("<input class=\"").append(escapeHtml(className(options, "f"))).append("\" type=\"text\"").append(name).append(ro);
                        if (info.getValue() != null) {
                            html.append(" value=\"").append(escapeHtml(info.getValue())).append('"');
                        }
                        if (info.getMaxLen() != null) {
                            html.append(" maxlength=\"").append(info.getMaxLen()).append('"');
                        }
                        html.append(" style=\"").append(pos).append("\"/>\n");
                    }
                }
            }
        }
    }

    public static String escapeHtml(String text) {
        if (text == null) return "";
        return stripInvalidXmlChars(text)
                   .replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#39;");
    }

    /**
     * Drops characters that are illegal in XML 1.0 (§2.2): the C0 control range
     * except tab/LF/CR, plus the non-characters U+FFFE/U+FFFF. PDF text extracted
     * from non-Unicode/symbol fonts frequently carries such control bytes; left in
     * place they render as garbage and — because the HTML export is parsed back by
     * a strict XML reader on the HTML->PDF return leg — abort the whole parse.
     */
    private static String stripInvalidXmlChars(String text) {
        boolean clean = true;
        for (int i = 0; i < text.length(); i++) {
            if (!isValidXmlChar(text.charAt(i))) { clean = false; break; }
        }
        if (clean) return text;
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (isValidXmlChar(c)) sb.append(c);
        }
        return sb.toString();
    }

    private static boolean isValidXmlChar(char c) {
        return c == 0x09 || c == 0x0A || c == 0x0D
                || (c >= 0x20 && c <= 0xD7FF)
                || (c >= 0xE000 && c <= 0xFFFD);
    }

    private static int clamp255(double v) {
        return Math.max(0, Math.min(255, (int) (v * 255)));
    }
}
