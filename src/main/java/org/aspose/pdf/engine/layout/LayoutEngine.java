package org.aspose.pdf.engine.layout;

import org.aspose.pdf.BaseParagraph;
import org.aspose.pdf.BorderInfo;
import org.aspose.pdf.Cell;
import org.aspose.pdf.Cells;
import org.aspose.pdf.Color;
import org.aspose.pdf.FloatingBox;
import org.aspose.pdf.HeaderFooter;
import org.aspose.pdf.Heading;
import org.aspose.pdf.HorizontalAlignment;
import org.aspose.pdf.HtmlFragment;
import org.aspose.pdf.Image;
import org.aspose.pdf.ImageStamp;
import org.aspose.pdf.MarginInfo;
import org.aspose.pdf.Note;
import org.aspose.pdf.Page;
import org.aspose.pdf.PageInfo;
import org.aspose.pdf.PageNumberStamp;
import org.aspose.pdf.Paragraphs;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.Row;
import org.aspose.pdf.Rows;
import org.aspose.pdf.Table;
import org.aspose.pdf.TextStamp;
import org.aspose.pdf.TocInfo;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextSegment;
import org.aspose.pdf.text.TextState;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * The main layout engine that converts high-level paragraph objects into PDF content
 * stream bytes during {@code Document.save()}.
 * <p>
 * For each page that has paragraphs, the engine:
 * <ol>
 *   <li>Determines page dimensions and margins</li>
 *   <li>Creates a {@link LayoutContext} to track cursor position</li>
 *   <li>Creates a {@link ContentStreamBuilder} and {@link ResourceBuilder}</li>
 *   <li>Lays out header paragraphs (if present)</li>
 *   <li>Lays out each paragraph (TextFragment, Table, FloatingBox, HtmlFragment, Image)</li>
 *   <li>Lays out footer paragraphs at the bottom (if present)</li>
 *   <li>Applies stamp overlays (TextStamp, ImageStamp, PageNumberStamp)</li>
 *   <li>Sets the resulting content stream and resources on the page dictionary</li>
 * </ol>
 * </p>
 * <p>
 * Text positioning uses PDF coordinates where the origin is at the bottom-left
 * and Y increases upward. Layout flows top-to-bottom: the cursor starts at
 * {@code pageHeight - marginTop} and decreases as content is placed.
 * </p>
 */
public class LayoutEngine {

    private static final Logger LOG = Logger.getLogger(LayoutEngine.class.getName());

    // Precompiled tag-stripping patterns for stripHtmlTags (Sprint 27 Part C).
    private static final java.util.regex.Pattern BR_TAG =
            java.util.regex.Pattern.compile("(?i)<br\\s*/?>");
    private static final java.util.regex.Pattern P_OPEN_TAG =
            java.util.regex.Pattern.compile("(?i)<p[^>]*>");
    private static final java.util.regex.Pattern P_CLOSE_TAG =
            java.util.regex.Pattern.compile("(?i)</p>");
    private static final java.util.regex.Pattern ANY_TAG =
            java.util.regex.Pattern.compile("<[^>]+>");

    /** Default font when none is specified in the TextState. */
    private static final String DEFAULT_FONT = "Helvetica";

    /** Default font size when none is specified (or zero). */
    private static final double DEFAULT_FONT_SIZE = 10.0;

    /** Default cell padding when none is specified. */
    private static final double DEFAULT_CELL_PADDING = 2.0;

    /** Fallback per-column width used when a table has no explicit ColumnWidths
     *  and the available content width could not be determined. */
    private static final double DEFAULT_AUTO_COLUMN_WIDTH = 100.0;

    /** Current page number (1-based) for $p substitution. */
    private int currentPageNumber = 1;

    /** Total page count for $P substitution. */
    private int totalPageCount = 1;

    /** Auto-numbering counter for footnotes; resets per document save. */
    private int nextFootnoteNumber = 1;

    /** Auto-numbering counter for endnotes; resets per document save. */
    private int nextEndnoteNumber = 1;

    /** Maximum heading depth that the auto-numbering counter tracks. */
    private static final int MAX_HEADING_LEVELS = 9;

    /**
     * Carried between paragraphs: baseline Y of the last rendered text line,
     * X of its right edge, and the line height used. Consumed by the next
     * paragraph if it has {@link BaseParagraph#isInLineParagraph()} set so
     * the new content continues on the same baseline. Reset whenever a
     * non-inline paragraph rebuilds the state, and on page boundaries.
     */
    private double lastLineBaselineY = Double.NaN;
    private double lastLineRightX = Double.NaN;
    private double lastLineHeight = Double.NaN;

    /**
     * When non-NaN, the next text fragment's FIRST line is rendered at this
     * X (instead of the content-left margin). Set by {@link #layoutParagraph}
     * before dispatching an inline paragraph; cleared by
     * {@link #layoutTextFragment} after it consumes it for the first line.
     */
    private double inlineFirstLineX = Double.NaN;

    // Parsed once per layout engine; ResourceBuilder still assigns page-local
    // resource names when a fallback font is used.
    private final java.util.Map<String, org.aspose.pdf.text.Font> unicodeFallbackFonts = new java.util.HashMap<>();
    private final java.util.Map<String, org.aspose.pdf.engine.font.ttf.TrueTypeReader> unicodeFallbackReaders = new java.util.HashMap<>();
    private final java.util.Set<String> unavailableUnicodeFonts = new java.util.HashSet<>();


    /**
     * Hierarchical heading counters per level (1-based level → 0-based index).
     * On encountering a {@code Heading} with {@code isAutoSequence} true at
     * level {@code L}, the counter at {@code L-1} is incremented and all
     * deeper levels are reset, then the marker is built from the non-zero
     * counters 1..L joined with '.'.
     */
    private final int[] headingCounters = new int[MAX_HEADING_LEVELS];

    /**
     * Notes pending render at the bottom of the current page. Each entry
     * holds the resolved marker text and the body text (already joined).
     * Cleared after every page's footnote block is rendered.
     */
    private final List<PendingNote> pendingFootnotes = new ArrayList<>();

    /**
     * Notes pending render at the end of the document. Accumulated across
     * pages and flushed on the last page only.
     */
    private final List<PendingNote> pendingEndnotes = new ArrayList<>();

    /** Footnote/endnote line height factor — smaller than body text. */
    private static final double NOTE_FONT_RATIO = 0.75;

    /** Superscript marker font ratio relative to the body fragment. */
    private static final double SUPERSCRIPT_FONT_RATIO = 0.65;

    /** Vertical raise of the superscript marker above the baseline. */
    private static final double SUPERSCRIPT_RAISE_RATIO = 0.33;

    /** Width of the horizontal separator above a footnote/endnote block (pt). */
    private static final double NOTE_SEPARATOR_WIDTH = 70.0;

    /** Held data for a queued footnote or endnote awaiting render. */
    private static final class PendingNote {
        final String marker;
        final String body;
        PendingNote(String marker, String body) {
            this.marker = marker;
            this.body = body;
        }
    }

    /**
     * Creates a new LayoutEngine.
     */
    public LayoutEngine() {
        LOG.fine("LayoutEngine created");
    }

    /**
     * Sets the page numbering context for $p / $P variable substitution.
     *
     * @param pageNumber 1-based current page number
     * @param totalPages total number of pages in the document
     */
    public void setPageNumbering(int pageNumber, int totalPages) {
        this.currentPageNumber = pageNumber;
        this.totalPageCount = totalPages;
    }

    /**
     * Performs layout on a page, converting its paragraphs into a PDF content stream.
     * <p>
     * After this method completes, the page's PDF dictionary will have its /Contents
     * entry set to a new PdfStream containing the rendered content, and its /Resources
     * entry set to the built resources dictionary.
     * </p>
     *
     * @param page the page to lay out
     */
    public void layout(Page page) {
        if (page == null) {
            throw new IllegalArgumentException("Page must not be null");
        }

        Paragraphs paragraphs = page.getParagraphs();
        boolean hasLayoutStamps = !page.getLayoutStamps().isEmpty();
        if ((paragraphs == null || paragraphs.size() == 0) && !hasLayoutStamps) {
            LOG.fine("Page has no paragraphs; skipping layout");
            return;
        }

        // 1. Get page dimensions and margins
        double pageWidth;
        double pageHeight;
        MarginInfo margins;

        // Aspose's Page.PageInfo.Margin defaults to 90pt on every side
        // (~1.25 inch). When the user did not set PageInfo at all — the
        // common case in tests that just call `doc.getPages().add()` —
        // fall back to the same 90pt box so positions line up with both
        // Aspose templates and absorber-based assertions.
        PageInfo pageInfo = page.getPageInfo();
        if (pageInfo != null) {
            pageWidth = pageInfo.getWidth();
            pageHeight = pageInfo.getHeight();
            margins = pageInfo.getMargin() != null
                    ? toMarginInfo(pageInfo.getMargin())
                    : new MarginInfo();
        } else {
            Rectangle mediaBox = page.getMediaBox();
            if (mediaBox != null) {
                pageWidth = mediaBox.getWidth();
                pageHeight = mediaBox.getHeight();
            } else {
                pageWidth = 595; // A4 default
                pageHeight = 842;
            }
            margins = new MarginInfo(90, 72, 90, 72);
        }

        // Inline-paragraph tracking is page-local: a paragraph cannot trail
        // off the previous page and resume on this one.
        lastLineBaselineY = Double.NaN;
        lastLineRightX = Double.NaN;
        lastLineHeight = Double.NaN;
        inlineFirstLineX = Double.NaN;

        // 2. Create LayoutContext
        LayoutContext ctx = new LayoutContext(pageWidth, pageHeight, margins);

        // 3. Create builders
        ContentStreamBuilder builder = new ContentStreamBuilder();
        ResourceBuilder resources = new ResourceBuilder();

        // 4. Lay out TOC title if this is a TOC page
        TocInfo tocInfo = page.getTocInfo();
        if (tocInfo != null && tocInfo.getTitle() != null) {
            layoutTextFragment(tocInfo.getTitle(), builder, resources, ctx);
            // Add some spacing after the title
            ctx.advanceCursor(10);
        }

        // 4b. Lay out header
        HeaderFooter header = page.getHeader();
        if (header != null && header.getParagraphs() != null) {
            for (BaseParagraph para : header.getParagraphs()) {
                layoutParagraph(para, builder, resources, ctx);
            }
        }

        // 5. Lay out each paragraph
        for (BaseParagraph para : paragraphs) {
            layoutParagraph(para, builder, resources, ctx);
        }

        // 5a. Positioned text overlays (e.g. layout showTextAligned): emitted inside
        // this same content build, at their absolute XIndent/YIndent, so they are not
        // lost when /Contents is rebuilt from the flowing paragraphs above.
        for (TextStamp overlay : page.getLayoutStamps()) {
            layoutTextStamp(overlay, builder, resources, pageWidth);
        }

        // 5b. Per-page footnote block + (on last page) endnote block. Both
        // anchor to the bottom of the content area; the space they consume
        // was already reserved by Document.paginateNewDocumentPagesIfNeeded
        // via estimateNoteReserve.
        layoutFootnoteBlockIfAny(builder, resources, ctx);
        layoutEndnoteBlockIfLastPage(builder, resources, ctx);

        // 6. Lay out footer at bottom
        HeaderFooter footer = page.getFooter();
        if (footer != null && footer.getParagraphs() != null) {
            // Position cursor at bottom margin area for footer
            double footerY = ctx.getContentBottom();
            // Calculate footer height first
            double savedY = ctx.getCursorY();
            ctx.setCursorY(footerY);
            for (BaseParagraph para : footer.getParagraphs()) {
                layoutParagraph(para, builder, resources, ctx);
            }
            // Restore cursor (footer doesn't consume main content area)
            ctx.setCursorY(savedY);
        }

        // 7. Build content stream and set on page
        byte[] contentBytes = builder.toByteArray();
        PdfStream contentStream = new PdfStream();
        contentStream.setDecodedData(contentBytes);

        PdfDictionary pageDict = page.getPdfDictionary();
        pageDict.set(PdfName.CONTENTS, contentStream);

        // 8. Build resources dictionary and set on page
        // Sync font registrations from builder to resources
        for (java.util.Map.Entry<String, String> entry : builder.getFontResources().entrySet()) {
            String baseFont = entry.getKey();
            // Ensure resource builder also has this font
            if (resources.getFontResourceName(baseFont) == null) {
                resources.addFont(baseFont);
            }
        }

        // Subset embedded fonts marked for subsetting now that all glyphs for
        // this page have been emitted (and thus recorded as used).
        resources.subsetEmbeddedFonts();

        PdfDictionary resourcesDict = resources.buildResourcesDictionary();
        addBuilderGraphicsStates(builder, resourcesDict);
        pageDict.set(PdfName.RESOURCES, resourcesDict);

        LOG.fine(() -> "Layout complete: " + contentBytes.length + " bytes of content stream");
    }

    /**
     * The rendered header/footer of a page, ready to be wrapped as a Form
     * XObject overlay. Used for documents loaded from disk, where the full
     * layout pass ({@link #layout(Page)}) does not run and would otherwise
     * overwrite the page's existing content.
     */
    public static final class HeaderFooterOverlay {
        /** Content-stream bytes drawing the header/footer in page user space. */
        public final byte[] content;
        /** The {@code /Resources} dictionary (fonts, image XObjects) referenced by {@link #content}. */
        public final PdfDictionary resources;

        HeaderFooterOverlay(byte[] content, PdfDictionary resources) {
            this.content = content;
            this.resources = resources;
        }
    }

    /**
     * Lays out only this page's header and footer paragraphs (set via
     * {@link Page#setHeader}/{@link Page#setFooter}) into a standalone content
     * stream, WITHOUT touching the page's existing {@code /Contents} or
     * {@code /Resources}. Callers wrap the result as a Form XObject overlay.
     * <p>
     * This is the loaded-document counterpart to {@link #layout(Page)}: that
     * method rebuilds the whole page from paragraphs (replacing content), which
     * is correct only for newly authored pages. PDFNET-38279: footers applied
     * to the pages of an existing PDF must be appended, not replace the original
     * content.
     * </p>
     *
     * @param page the page whose header/footer to render
     * @return the overlay content + resources, or {@code null} if the page has
     *         neither a header nor a footer with paragraphs
     */
    public HeaderFooterOverlay buildHeaderFooterOverlay(Page page) {
        if (page == null) {
            throw new IllegalArgumentException("Page must not be null");
        }
        HeaderFooter header = page.getHeader();
        HeaderFooter footer = page.getFooter();
        boolean hasHeader = header != null && header.getParagraphs() != null
                && !header.getParagraphs().isEmpty();
        boolean hasFooter = footer != null && footer.getParagraphs() != null
                && !footer.getParagraphs().isEmpty();
        if (!hasHeader && !hasFooter) {
            return null;
        }

        // Page dimensions / margins — mirror layout()'s resolution so footer
        // positions line up with the rest of the engine.
        double pageWidth;
        double pageHeight;
        MarginInfo margins;
        PageInfo pageInfo = page.getPageInfo();
        if (pageInfo != null) {
            pageWidth = pageInfo.getWidth();
            pageHeight = pageInfo.getHeight();
            margins = pageInfo.getMargin() != null
                    ? toMarginInfo(pageInfo.getMargin())
                    : new MarginInfo();
        } else {
            Rectangle mediaBox = page.getMediaBox();
            if (mediaBox != null) {
                pageWidth = mediaBox.getWidth();
                pageHeight = mediaBox.getHeight();
            } else {
                pageWidth = 595;
                pageHeight = 842;
            }
            margins = new MarginInfo(90, 72, 90, 72);
        }

        lastLineBaselineY = Double.NaN;
        lastLineRightX = Double.NaN;
        lastLineHeight = Double.NaN;
        inlineFirstLineX = Double.NaN;

        LayoutContext ctx = new LayoutContext(pageWidth, pageHeight, margins);
        ContentStreamBuilder builder = new ContentStreamBuilder();
        ResourceBuilder resources = new ResourceBuilder();

        if (hasHeader) {
            for (BaseParagraph para : header.getParagraphs()) {
                layoutParagraph(para, builder, resources, ctx);
            }
        }

        if (hasFooter) {
            // The footer occupies the bottom-margin band. Lay it out in a
            // context whose content floor is the page bottom (bottom margin 0)
            // and start the cursor at the original bottom-margin line, so a
            // multi-paragraph footer (e.g. image + text + page number) flows
            // downward into the band instead of being clipped by the main
            // content floor after the first paragraph (PDFNET-38279).
            MarginInfo footerMargins = new MarginInfo(
                    margins.getLeft(), 0, margins.getRight(), margins.getTop());
            LayoutContext footerCtx = new LayoutContext(pageWidth, pageHeight, footerMargins);
            footerCtx.setCursorY(margins.getBottom() > 0 ? margins.getBottom() : 72);
            for (BaseParagraph para : footer.getParagraphs()) {
                layoutParagraph(para, builder, resources, footerCtx);
            }
        }

        // Sync any fonts the builder registered into the resource builder
        // (mirrors layout() step 8) so the overlay's /Resources is complete.
        for (java.util.Map.Entry<String, String> entry : builder.getFontResources().entrySet()) {
            if (resources.getFontResourceName(entry.getKey()) == null) {
                resources.addFont(entry.getKey());
            }
        }

        PdfDictionary resourceDict = resources.buildResourcesDictionary();
        addBuilderGraphicsStates(builder, resourceDict);
        return new HeaderFooterOverlay(builder.toByteArray(), resourceDict);
    }

    /**
     * Lays out this page's main {@link Page#getParagraphs() paragraphs} (plus a
     * TOC title and any footnote/endnote blocks) into a standalone content
     * stream, WITHOUT touching the page's existing {@code /Contents} or
     * {@code /Resources}. Header and footer are intentionally excluded — those
     * are rendered separately by {@link #buildHeaderFooterOverlay(Page)}.
     * <p>
     * This is the loaded-document counterpart to {@link #layout(Page)} for the
     * body: {@code layout()} rebuilds and REPLACES the page content from the
     * paragraph list, which is correct only for a freshly authored page. When a
     * user adds paragraphs to a page of an existing PDF (or appends a brand-new
     * page to a loaded document), the paragraphs must be rendered as an overlay
     * and appended, so parsed content is preserved and the added text still
     * round-trips through extraction. Returns {@code null} when the page has no
     * paragraphs.
     * </p>
     *
     * @param page the page whose main paragraphs to render
     * @return the overlay content + resources, or {@code null} if there is
     *         nothing to render
     */
    public HeaderFooterOverlay buildParagraphOverlay(Page page) {
        if (page == null) {
            throw new IllegalArgumentException("Page must not be null");
        }
        Paragraphs paragraphs = page.getParagraphs();
        if (paragraphs == null || paragraphs.size() == 0) {
            return null;
        }

        // Page dimensions / margins — mirror layout()'s resolution so positions
        // line up with the rest of the engine.
        double pageWidth;
        double pageHeight;
        MarginInfo margins;
        PageInfo pageInfo = page.getPageInfo();
        if (pageInfo != null) {
            pageWidth = pageInfo.getWidth();
            pageHeight = pageInfo.getHeight();
            margins = pageInfo.getMargin() != null
                    ? toMarginInfo(pageInfo.getMargin())
                    : new MarginInfo();
        } else {
            Rectangle mediaBox = page.getMediaBox();
            if (mediaBox != null) {
                pageWidth = mediaBox.getWidth();
                pageHeight = mediaBox.getHeight();
            } else {
                pageWidth = 595;
                pageHeight = 842;
            }
            margins = new MarginInfo(90, 72, 90, 72);
        }

        lastLineBaselineY = Double.NaN;
        lastLineRightX = Double.NaN;
        lastLineHeight = Double.NaN;
        inlineFirstLineX = Double.NaN;

        LayoutContext ctx = new LayoutContext(pageWidth, pageHeight, margins);
        ContentStreamBuilder builder = new ContentStreamBuilder();
        ResourceBuilder resources = new ResourceBuilder();

        // TOC title (if any), matching layout() step 4.
        TocInfo tocInfo = page.getTocInfo();
        if (tocInfo != null && tocInfo.getTitle() != null) {
            layoutTextFragment(tocInfo.getTitle(), builder, resources, ctx);
            ctx.advanceCursor(10);
        }

        // Main paragraphs.
        for (BaseParagraph para : paragraphs) {
            layoutParagraph(para, builder, resources, ctx);
        }

        // Footnote / endnote blocks (mirrors layout() step 5b).
        layoutFootnoteBlockIfAny(builder, resources, ctx);
        layoutEndnoteBlockIfLastPage(builder, resources, ctx);

        // Sync any fonts the builder registered into the resource builder so the
        // overlay's /Resources is complete (mirrors layout() step 8).
        for (java.util.Map.Entry<String, String> entry : builder.getFontResources().entrySet()) {
            if (resources.getFontResourceName(entry.getKey()) == null) {
                resources.addFont(entry.getKey());
            }
        }

        PdfDictionary resourceDict = resources.buildResourcesDictionary();
        addBuilderGraphicsStates(builder, resourceDict);
        return new HeaderFooterOverlay(builder.toByteArray(), resourceDict);
    }

    private static void addBuilderGraphicsStates(ContentStreamBuilder builder, PdfDictionary resources) {
        if (builder.getExtGStateDicts().isEmpty()) return;
        PdfDictionary states = resources.getDictionary("ExtGState");
        if (states == null) {
            states = new PdfDictionary();
            resources.set("ExtGState", states);
        }
        for (java.util.Map.Entry<String, PdfDictionary> entry : builder.getExtGStateDicts().entrySet()) {
            states.set(entry.getKey(), entry.getValue());
        }
    }

    /**
     * Dispatches a paragraph to the appropriate type-specific renderer.
     *
     * @param para      the paragraph to lay out
     * @param builder   the content stream builder
     * @param resources the resource builder
     * @param ctx       the layout context
     * @return the height consumed by the paragraph
     */
    public double layoutParagraph(BaseParagraph para, ContentStreamBuilder builder,
                                   ResourceBuilder resources, LayoutContext ctx) {
        if (para == null) {
            return 0;
        }

        MarginInfo paraMargin = para.getMargin();
        // FloatingBox coordinates are already resolved in the page content
        // area. Its Margin is not an additional paragraph inset; applying it
        // here doubles page margins for otherwise unpositioned boxes.
        if (para instanceof FloatingBox) paraMargin = null;
        // When the caller marked this paragraph as inline, snap the cursor
        // back up to the previous paragraph's last baseline so the new
        // content shares a row, and remember the X to resume rendering at.
        // Top/bottom margins are skipped for inline paragraphs — they would
        // otherwise push the resumed line away from the previous one.
        boolean inline = para.isInLineParagraph()
                && !Double.isNaN(lastLineBaselineY)
                && !Double.isNaN(lastLineRightX);
        if (inline) {
            // Restore cursor to where the previous line's baseline started
            // (one line height above its baseline), so the first line of
            // this paragraph renders on the same baseline.
            ctx.setCursorY(lastLineBaselineY + lastLineHeight);
            inlineFirstLineX = lastLineRightX + 1.0;   // tiny gap
            paraMargin = null;                          // suppress margins
        } else if (paraMargin != null && paraMargin.getTop() > 0) {
            ctx.advanceCursor(paraMargin.getTop());
        }

        // Honour a block's own left/right margin as a horizontal inset for the
        // duration of its layout: the content area narrows and the text wraps and
        // aligns inside it. Gated on a positive left/right margin, so FOSS-native
        // paragraphs (which carry none) see the unchanged content area.
        boolean blockIndented = !inline && paraMargin != null
                && (paraMargin.getLeft() > 0 || paraMargin.getRight() > 0);
        if (blockIndented) {
            ctx.setBlockIndent(paraMargin.getLeft(), paraMargin.getRight());
            ctx.resetCursorX();
        }

        double height = 0;

        if (para instanceof Heading) {
            height = layoutHeading((Heading) para, builder, resources, ctx);
        } else if (para instanceof TextFragment) {
            height = layoutTextFragment((TextFragment) para, builder, resources, ctx);
        } else if (para instanceof Table) {
            height = layoutTable((Table) para, builder, resources, ctx);
        } else if (para instanceof HtmlFragment) {
            height = layoutHtmlFragment((HtmlFragment) para, builder, resources, ctx);
        } else if (para instanceof FloatingBox) {
            height = layoutFloatingBox((FloatingBox) para, builder, resources, ctx);
        } else if (para instanceof org.aspose.pdf.drawing.Graph) {
            height = layoutGraph((org.aspose.pdf.drawing.Graph) para, builder, resources, ctx);
        } else if (para instanceof Image) {
            // Image layout is a placeholder for now
            height = layoutImage((Image) para, builder, resources, ctx);
        } else {
            LOG.fine(() -> "Unsupported paragraph type: " + para.getClass().getSimpleName());
        }

        // Drop the transient block indent before the bottom margin / next block.
        if (blockIndented) {
            ctx.clearBlockIndent();
            ctx.resetCursorX();
        }

        // Apply paragraph margin (bottom)
        if (paraMargin != null && paraMargin.getBottom() > 0) {
            ctx.advanceCursor(paraMargin.getBottom());
        }

        return height;
    }

    private double layoutGraph(org.aspose.pdf.drawing.Graph graph, ContentStreamBuilder builder,
                               ResourceBuilder resources, LayoutContext ctx) {
        double originX = ctx.getCursorX() + graph.getLeft();
        double originY = ctx.getCursorY() - graph.getHeight() - graph.getTop();
        if (graph.getBorder() != null) {
            drawCellBorder(builder, graph.getBorder(), originX, originY + graph.getHeight(),
                    graph.getWidth(), graph.getHeight());
        }
        for (org.aspose.pdf.drawing.Shape shape : graph.getShapes()) {
            if (shape == null) continue;
            if (!(shape instanceof org.aspose.pdf.drawing.Rectangle)
                    && !(shape instanceof org.aspose.pdf.drawing.Line)) {
                LOG.fine(() -> "Unsupported graph shape: " + shape.getClass().getSimpleName());
                continue;
            }
            // ISO 32000-1, 8.4 and 8.5: each shape has its own graphics state,
            // path construction, and path-painting operation.
            builder.saveState();
            org.aspose.pdf.drawing.GraphInfo info = shape.getGraphInfo();
            if (info != null) {
                builder.setLineWidth(info.getLineWidth());
                Color stroke = info.getColor();
                if (stroke != null) builder.setRGBStrokeColor(stroke.getR(), stroke.getG(), stroke.getB());
                Color fill = info.getFillColor();
                if (fill != null) builder.setRGBFillColor(fill.getR(), fill.getG(), fill.getB());
                double fillAlpha = fill == null ? 1 : fill.getAlpha();
                double strokeAlpha = stroke == null ? 1 : stroke.getAlpha();
                if (fillAlpha < 1 || strokeAlpha < 1) {
                    // ISO 32000-1, 11.6.4.4: /ca and /CA control nonstroking and stroking alpha independently.
                    builder.setExtGState(builder.registerAlphaGState(fillAlpha, strokeAlpha));
                }
                float[] dash = info.getDashArray();
                if (dash != null) {
                    double[] pattern = new double[dash.length];
                    for (int i = 0; i < dash.length; i++) pattern[i] = dash[i];
                    builder.setLineDash(pattern, info.getDashPhase());
                }
            }
            if (shape instanceof org.aspose.pdf.drawing.Rectangle) {
                org.aspose.pdf.drawing.Rectangle rect = (org.aspose.pdf.drawing.Rectangle) shape;
                double x = originX + rect.getLeft();
                double y = originY + rect.getBottom();
                double w = rect.getWidth();
                double h = rect.getHeight();
                double radius = Math.max(0, Math.min(rect.getRoundedCornerRadius(), Math.min(w, h) / 2));
                if (radius == 0) builder.rectangle(x, y, w, h);
                else roundedRectangle(builder, x, y, w, h, radius);
            } else {
                float[] points = ((org.aspose.pdf.drawing.Line) shape).getPositionArray();
                if (points == null || points.length < 4 || points.length % 2 != 0) {
                    builder.restoreState();
                    continue;
                }
                builder.moveTo(originX + points[0], originY + points[1]);
                for (int i = 2; i < points.length; i += 2) {
                    builder.lineTo(originX + points[i], originY + points[i + 1]);
                }
            }
            if (info != null && info.getFillColor() != null) builder.fillStroke();
            else builder.stroke();
            builder.restoreState();
        }
        double titleHeight = 0;
        double savedY = ctx.getCursorY();
        if (graph.isChangePosition()) ctx.advanceCursor(graph.getHeight());
        if (graph.getTitle() != null) {
            double savedX = ctx.getCursorX();
            ctx.setCursorY(originY);
            ctx.setCursorX(originX);
            titleHeight = layoutTextFragment(graph.getTitle(), builder, resources, ctx);
            ctx.setCursorX(savedX);
            if (!graph.isChangePosition()) ctx.setCursorY(savedY);
        }
        return graph.getHeight() + titleHeight;
    }

    // ISO 32000-1, 8.5.2: quarter circles are approximated with cubic Bezier curves.
    private static void roundedRectangle(ContentStreamBuilder b, double x, double y,
                                         double w, double h, double r) {
        double k = r * 0.5522847498307936;
        b.moveTo(x + r, y);
        b.lineTo(x + w - r, y);
        b.curveTo(x + w - r + k, y, x + w, y + r - k, x + w, y + r);
        b.lineTo(x + w, y + h - r);
        b.curveTo(x + w, y + h - r + k, x + w - r + k, y + h, x + w - r, y + h);
        b.lineTo(x + r, y + h);
        b.curveTo(x + r - k, y + h, x, y + h - r + k, x, y + h - r);
        b.lineTo(x, y + r);
        b.curveTo(x, y + r - k, x + r - k, y, x + r, y);
        b.closePath();
    }

    /**
     * Lays out a TextFragment with word wrapping, font selection, and color.
     *
     * @param tf        the text fragment
     * @param builder   the content stream builder
     * @param resources the resource builder
     * @param ctx       the layout context
     * @return the total height consumed
     */
    public double layoutTextFragment(TextFragment tf, ContentStreamBuilder builder,
                                      ResourceBuilder resources, LayoutContext ctx) {
        String text = tf.getText();
        // When a fragment is built segment-by-segment (no setText), the
        // top-level getText() is null but the segments carry the content.
        // Concatenate so rendering covers both construction styles.
        if ((text == null || text.isEmpty()) && tf.getSegments() != null && !tf.getSegments().isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (TextSegment seg : tf.getSegments()) {
                if (seg.getText() != null) sb.append(seg.getText());
            }
            text = sb.toString();
        }
        if (text == null || text.isEmpty()) {
            return 0;
        }

        // Rich multi-segment fragment: when the segments carry heterogeneous
        // styles (differing font style or color), render each as its own
        // styled run on a shared baseline so per-segment bold/italic/color
        // survives the save→reload round trip (PDFNEWNET_48777). Uniform and
        // single-segment fragments fall through to the word-wrapping path.
        if (hasHeterogeneousSegments(tf)) {
            return layoutRichSegments(tf, builder, resources, ctx);
        }

        // Substitute page number variables ($p = current page, $P = total pages)
        if (text.contains("$p") || text.contains("$P")) {
            text = text.replace("$P", String.valueOf(totalPageCount));
            text = text.replace("$p", String.valueOf(currentPageNumber));
        }

        // Normalize line breaks: PDF text rendering treats CR as a regular
        // character (not in WinAnsi), so leftover \r from a \r\n sequence
        // would otherwise render as a literal '?'. Wrap splits only on \n.
        if (text.indexOf('\r') >= 0) {
            text = text.replace("\r\n", "\n").replace('\r', '\n');
        }

        // Get font info from TextState. Mirror Heading: when segments carry
        // their own font/size, use the first segment's TextState — the
        // fragment-level state is often a barebones placeholder.
        TextState ts = tf.getTextState();
        for (TextSegment segment : tf.getSegments()) {
            if (segment.getText() == null || segment.getText().isEmpty()) continue;
            TextState segTs = segment.getTextState();
            if (segTs != null && (segment != tf.getSegments().get(0)
                    || segTs.getFontName() != null || segTs.getFontSize() > 0
                    || segTs.getLineSpacing() > 0)) ts = segTs;
            break;
        }
        String fontName = (ts != null && ts.getFontName() != null) ? ts.getFontName() : DEFAULT_FONT;
        // Apply bold/italic style synthesis for this uniform (single-style) fragment,
        // mirroring the per-segment rich path. Only for non-embedded fonts: an embedded
        // face already carries its style in the program bytes, so appending a style
        // marker to its name would desync the name from the bytes.
        int uniformStyle = ts != null ? ts.getFontStyle() : 0;
        boolean uniformEmbedded = ts != null && ts.getFont() != null && ts.getFont().isEmbedded();
        if (uniformStyle != 0 && !uniformEmbedded) {
            fontName = applyFontStyle(fontName, uniformStyle);
        }
        double fontSize = (ts != null && ts.getFontSize() > 0) ? ts.getFontSize() : DEFAULT_FONT_SIZE;

        // SimSun (the standard CJK face) has no Extension B glyphs. When a
        // fragment uses CJK Ext B characters (U+20000+), transparently swap
        // the embedded SimSun bytes for SimSun-ExtB (simsunb.ttf), which
        // covers exactly that block plus the ASCII range we need to keep
        // surrounding Latin words readable.
        org.aspose.pdf.text.Font fontOverride = computeExtBOverride(ts, text);

        // Register font. Prefer the Type0 embedded path when the caller has
        // marked the font as embedded AND we have raw TTF bytes — otherwise
        // fall back to the standard Type1/WinAnsi path.
        String fontResource = registerFontResource(ts, fontName, resources, builder, fontOverride);

        // Word wrap. When this is the inline-continuation paragraph, the
        // first line shares the row with the previous paragraph and has
        // only `firstLineWidth` worth of space; subsequent lines wrap as
        // usual at the content margin.
        double availWidth = ctx.getAvailableWidth();
        double inlineX = inlineFirstLineX;
        inlineFirstLineX = Double.NaN;   // consume — set only for the next paragraph
        // First-line indent (TextFormattingOptions.FirstLineIndent): the first
        // line starts inset by this amount and therefore wraps in a narrower box.
        double firstLineIndent = 0;
        org.aspose.pdf.text.TextFormattingOptions fmt =
                tf.getTextState() != null ? tf.getTextState().getFormattingOptions() : null;
        if (fmt != null) {
            firstLineIndent = fmt.getFirstLineIndent();
        }
        boolean noWrap = fmt != null && fmt.getWrapMode()
                == org.aspose.pdf.text.TextFormattingOptions.WordWrapMode.NoWrap;
        List<String> lines;
        if (noWrap) {
            // Explicit line breaks still advance the paragraph; only automatic
            // width-based wrapping is disabled.
            if (!Double.isNaN(inlineX) && inlineX >= ctx.getContentRight()) {
                inlineX = Double.NaN;
            }
            lines = java.util.Arrays.asList(text.split("\n", -1));
        } else if (!Double.isNaN(inlineX) && inlineX < ctx.getContentRight()) {
            double firstWidth = Math.max(1, ctx.getContentRight() - inlineX);
            lines = wrapAsymmetric(text, fontName, fontSize, firstWidth, availWidth);
        } else if (firstLineIndent > 0) {
            inlineX = Double.NaN;
            lines = wrapAsymmetric(text, fontName, fontSize,
                    Math.max(1, availWidth - firstLineIndent), availWidth);
        } else {
            inlineX = Double.NaN;
            lines = TextLayoutHelper.wrapText(text, fontName, fontSize, availWidth);
        }
        // Inline paragraphs add explicit spacing to their font size. Preserve the
        // established leading for standalone paragraphs and the default when unset.
        double lineHeight;
        if (ts != null && ts.getLineSpacing() > 0) {
            lineHeight = tf.isInLineParagraph() ? fontSize + ts.getLineSpacing()
                    : Math.max(fontSize, ts.getLineSpacing());
        } else {
            lineHeight = fontSize;
        }

        // Handle foreground color
        Color fgColor = (ts != null) ? ts.getForegroundColor() : null;
        Color bgColor = (ts != null) ? ts.getBackgroundColor() : null;
        boolean fragmentBackground = bgColor == null
                && tf.getInitialTextState().getBackgroundColor() != null;
        if (fragmentBackground) bgColor = tf.getInitialTextState().getBackgroundColor();
        boolean blockBackground = fragmentBackground && lines.size() > 1
                && text.indexOf('\n') < 0 && text.indexOf('\r') < 0;

        // Handle horizontal alignment
        HorizontalAlignment align = tf.getHorizontalAlignment();

        double totalHeight = 0;
        // Track the rightmost end of the last rendered line for two reasons:
        // (1) superscript marker for an attached footnote/endnote, and
        // (2) inline-continuation of the next paragraph.
        double localLastBaselineY = Double.NaN;
        double localLastLineRightX = Double.NaN;
        int lineIndex = 0;

        for (String line : lines) {
            if (!ctx.hasSpace(lineHeight)) {
                LOG.fine("Not enough space for text line; stopping layout");
                break;
            }

            double lineX;
            double lineWidth = TextLayoutHelper.measureTextWidth(line, fontName, fontSize);
            boolean inlineFirst = lineIndex == 0 && !Double.isNaN(inlineX);

            if (inlineFirst) {
                // First line of an inline-continuation paragraph anchors to
                // the X just past where the previous paragraph ended; do not
                // apply alignment to this line (alignment refers to the full
                // content width, which doesn't apply here).
                lineX = inlineX;
            } else {
                lineX = ctx.getContentLeft();
                if (lineIndex == 0 && firstLineIndent > 0) {
                    lineX += firstLineIndent;   // indent the first line (left/default align)
                }
                if (align == HorizontalAlignment.Center) {
                    lineX = ctx.getContentLeft() + (availWidth - lineWidth) / 2.0;
                } else if (align == HorizontalAlignment.Right) {
                    lineX = ctx.getContentRight() - lineWidth;
                }
            }

            double baselineY = ctx.getCursorY() - lineHeight;

            if (bgColor != null && bgColor.getAlpha() > 0) {
                // Automatically wrapped fragment backgrounds cover the block;
                // explicit line breaks retain separate glyph-sized backgrounds.
                double top = baselineY + fontSize * 0.8;
                double bottom = !blockBackground || lineIndex == lines.size() - 1
                        ? baselineY - fontSize * 0.2 : top - lineHeight;
                double backgroundX = blockBackground && !inlineFirst ? ctx.getContentLeft() : lineX;
                double backgroundWidth = blockBackground
                        ? Math.max(0, ctx.getContentRight() - backgroundX) : lineWidth;
                builder.saveState();
                emitColor(bgColor, builder, true);
                builder.rectangle(backgroundX, bottom,
                        backgroundWidth, top - bottom);
                builder.fill();
                builder.restoreState();
            }

            if (noWrap) {
                // Restrict long lines to the paragraph's content area.  The
                // graphics-state pair scopes the clipping path to this line
                // (ISO 32000-1:2008, sections 8.4 and 8.5.4).
                builder.saveState();
                builder.rectangle(ctx.getContentLeft(), ctx.getContentBottom(),
                        Math.max(0, availWidth), ctx.getContentTop() - ctx.getContentBottom());
                builder.clip();
            }
            int renderingMode = ts != null && ts.isInvisible() ? 3 : ts != null ? ts.getRenderingMode() : 0;
            if (renderingMode != 0) builder.saveState();
            builder.beginText();
            if (renderingMode != 0) builder.setTextRenderingMode(renderingMode);
            builder.setFont(fontResource, fontSize);
            if (fgColor != null) {
                emitColor(fgColor, builder, true);
            }
            builder.moveText(lineX, baselineY);
            if (fontOverride == null && ts != null && ts.getFont() != null
                    && !ts.getFont().isEmbedded() && !ts.getFont().hasExplicitEmbeddingChoice()) {
                showTextWithUnicodeFallback(line, ts.getFont(), fontResource, fontSize, resources, builder);
            } else {
                builder.showText(line);
            }
            if (renderingMode != 0) builder.setTextRenderingMode(0);
            builder.endText();
            if (renderingMode != 0) builder.restoreState();
            if (ts != null && ts.isUnderline() && renderingMode != 3 && lineWidth > 0) {
                // Underlines are paths, not text operators (ISO 32000-1, 9.4.1).
                builder.saveState();
                if (fgColor != null) emitColor(fgColor, builder, true);
                double thickness = Math.max(0.5, fontSize * 0.05);
                builder.rectangle(lineX, baselineY - fontSize * 0.1, lineWidth, thickness);
                builder.fill();
                builder.restoreState();
            }
            if (noWrap) {
                builder.restoreState();
            }

            localLastBaselineY = baselineY;
            localLastLineRightX = lineX + lineWidth;

            ctx.advanceCursor(lineHeight);
            totalHeight += lineHeight;
            lineIndex++;
        }

        // Publish for the next paragraph in case it is inline.
        if (!Double.isNaN(localLastBaselineY)) {
            lastLineBaselineY = localLastBaselineY;
            lastLineRightX = localLastLineRightX;
            lastLineHeight = lineHeight;
        }

        // Append a superscript marker for an attached footnote or endnote
        // and queue the note body for later block rendering. Both are
        // possible on the same fragment in principle; Aspose treats endnote
        // as taking precedence when both are set, matching estimateNoteReserve.
        Note footNote = tf.getFootNote();
        Note endNote = tf.getEndNote();
        if (!Double.isNaN(localLastBaselineY) && (footNote != null || endNote != null)) {
            boolean isEndnote = endNote != null;
            Note attached = isEndnote ? endNote : footNote;
            String marker = resolveNoteMarker(attached, isEndnote);
            drawSuperscriptMarker(builder, fontResource, fontSize,
                    localLastLineRightX, localLastBaselineY, marker);
            String body = extractNoteBody(attached);
            (isEndnote ? pendingEndnotes : pendingFootnotes)
                    .add(new PendingNote(marker, body));
        }

        return totalHeight;
    }

    /**
     * Returns {@code true} when the fragment has at least two non-empty
     * segments whose styles differ in font style or foreground color. Such
     * fragments must be rendered run-by-run (see {@link #layoutRichSegments});
     * uniform or single-segment fragments render via the normal concatenated
     * path. The font name is deliberately NOT part of the test: many
     * fragments carry font/size only on the first segment as a placeholder,
     * and treating that as "heterogeneous" would needlessly divert them.
     */
    private boolean hasHeterogeneousSegments(TextFragment tf) {
        if (tf.getSegments() == null || tf.getSegments().size() < 2) {
            return false;
        }
        boolean first = true;
        int style0 = 0;
        int mode0 = 0;
        boolean underline0 = false;
        Color color0 = null;
        for (TextSegment seg : tf.getSegments()) {
            if (seg.getText() == null || seg.getText().isEmpty()) {
                continue;
            }
            TextState st = seg.getTextState();
            int style = st != null ? st.getFontStyle() : 0;
            int mode = st != null && st.isInvisible() ? 3 : st != null ? st.getRenderingMode() : 0;
            boolean underline = st != null && st.isUnderline();
            Color color = st != null ? st.getForegroundColor() : null;
            if (first) {
                style0 = style;
                mode0 = mode;
                underline0 = underline;
                color0 = color;
                first = false;
            } else {
                if (style != style0) return true;
                if (mode != mode0) return true;
                if (underline != underline0) return true;
                if (!java.util.Objects.equals(color, color0)) return true;
            }
        }
        return false;
    }

    /**
     * Renders a fragment whose segments carry heterogeneous styles as a
     * sequence of styled runs sharing one baseline. Each segment emits its
     * own fill color and font (including a synthesized bold/italic standard-14
     * variant via {@link #applyFontStyle}), so per-segment styling survives a
     * save→reload round trip. No intra-fragment word wrapping is performed —
     * styled rich runs are assumed short, matching the Aspose generator.
     */
    private double layoutRichSegments(TextFragment tf, ContentStreamBuilder builder,
                                      ResourceBuilder resources, LayoutContext ctx) {
        // Each segment is rendered with its OWN TextState. We deliberately do
        // NOT inherit from tf.getTextState(): in this API that getter aliases
        // segments.get(0), so treating it as a "fragment default" would leak
        // the first segment's style/color onto the others. Unset properties
        // fall back to the engine defaults instead.

        // First pass: size the line (largest segment font) and total width
        // (for center/right alignment).
        double maxSize = DEFAULT_FONT_SIZE;
        double totalWidth = 0;
        for (TextSegment seg : tf.getSegments()) {
            String segText = seg.getText();
            if (segText == null || segText.isEmpty()) continue;
            TextState st = seg.getTextState();
            double size = (st != null && st.getFontSize() > 0) ? st.getFontSize() : DEFAULT_FONT_SIZE;
            int style = st != null ? st.getFontStyle() : 0;
            String base = (st != null && st.getFontName() != null) ? st.getFontName() : DEFAULT_FONT;
            String styled = applyFontStyle(base, style);
            maxSize = Math.max(maxSize, size);
            totalWidth += TextLayoutHelper.measureTextWidth(segText, styled, size);
        }

        double lineHeight = TextLayoutHelper.getLineHeight(DEFAULT_FONT, maxSize);
        if (!ctx.hasSpace(lineHeight)) {
            return 0;
        }
        double baselineY = ctx.getCursorY() - lineHeight;

        double availWidth = ctx.getAvailableWidth();
        double x = ctx.getContentLeft();
        HorizontalAlignment align = tf.getHorizontalAlignment();
        if (align == HorizontalAlignment.Center) {
            x = ctx.getContentLeft() + (availWidth - totalWidth) / 2.0;
        } else if (align == HorizontalAlignment.Right) {
            x = ctx.getContentRight() - totalWidth;
        }

        // Second pass: emit one styled run per segment.
        String markerFontResource = null;
        double markerFontSize = DEFAULT_FONT_SIZE;
        for (TextSegment seg : tf.getSegments()) {
            String segText = seg.getText();
            if (segText == null || segText.isEmpty()) continue;
            TextState st = seg.getTextState();
            double size = (st != null && st.getFontSize() > 0) ? st.getFontSize() : DEFAULT_FONT_SIZE;
            int style = st != null ? st.getFontStyle() : 0;
            String base = (st != null && st.getFontName() != null) ? st.getFontName() : DEFAULT_FONT;
            Color color = st != null ? st.getForegroundColor() : null;
            String styled = applyFontStyle(base, style);
            String fontResource = registerFontResource(st, styled, resources, builder);
            markerFontResource = fontResource;
            markerFontSize = size;

            int renderingMode = st != null && st.isInvisible() ? 3 : st != null ? st.getRenderingMode() : 0;
            if (renderingMode != 0) builder.saveState();
            builder.beginText();
            if (renderingMode != 0) builder.setTextRenderingMode(renderingMode);
            builder.setFont(fontResource, size);
            if (color != null) {
                emitColor(color, builder, true);
            }
            builder.moveText(x, baselineY);
            builder.showText(segText);
            if (renderingMode != 0) builder.setTextRenderingMode(0);
            builder.endText();
            if (renderingMode != 0) builder.restoreState();
            double width = TextLayoutHelper.measureTextWidth(segText, styled, size);
            if (st != null && st.isUnderline() && renderingMode != 3 && width > 0) {
                builder.saveState();
                if (color != null) emitColor(color, builder, true);
                builder.rectangle(x, baselineY - size * 0.1, width, Math.max(0.5, size * 0.05));
                builder.fill();
                builder.restoreState();
            }
            x += width;
        }

        ctx.advanceCursor(lineHeight);
        // Publish baseline so a following inline-continuation paragraph aligns.
        lastLineBaselineY = baselineY;
        lastLineRightX = x;
        lastLineHeight = lineHeight;
        Note endNote = tf.getEndNote();
        Note footNote = tf.getFootNote();
        if (markerFontResource != null && (endNote != null || footNote != null)) {
            boolean isEndnote = endNote != null;
            Note attached = isEndnote ? endNote : footNote;
            String marker = resolveNoteMarker(attached, isEndnote);
            drawSuperscriptMarker(builder, markerFontResource, markerFontSize, x, baselineY, marker);
            (isEndnote ? pendingEndnotes : pendingFootnotes)
                    .add(new PendingNote(marker, extractNoteBody(attached)));
        }
        return lineHeight;
    }

    /**
     * Maps a base font name + {@link org.aspose.pdf.text.FontStyles} bitmask
     * to a styled BaseFont name. Standard-14 families map to their canonical
     * variant ("Helvetica" + Bold → "Helvetica-Bold"); other families get a
     * "<name>,Bold" suffix so the weight is still encoded in the name and
     * recoverable on reload even when the exact face is substituted.
     */
    private String applyFontStyle(String base, int style) {
        boolean bold = (style & org.aspose.pdf.text.FontStyles.Bold) != 0;
        boolean italic = (style & org.aspose.pdf.text.FontStyles.Italic) != 0;
        if ((!bold && !italic) || base == null) {
            return base;
        }
        String lower = base.toLowerCase();
        if (lower.contains("bold") || lower.contains("italic") || lower.contains("oblique")) {
            return base;   // already carries a style marker
        }
        String family = standard14Family(lower);
        if (family != null) {
            return styledStandard14(family, bold, italic);
        }
        String suffix = (bold && italic) ? "BoldItalic" : (bold ? "Bold" : "Italic");
        return base + "," + suffix;
    }

    /** Canonical standard-14 family for a (lower-cased) base name, or null. */
    private String standard14Family(String lowerName) {
        if (lowerName.startsWith("helvetica") || lowerName.startsWith("arial")) return "Helvetica";
        if (lowerName.startsWith("times")) return "Times";
        if (lowerName.startsWith("courier")) return "Courier";
        return null;
    }

    /** Standard-14 styled variant name for a family + bold/italic flags. */
    private String styledStandard14(String family, boolean bold, boolean italic) {
        switch (family) {
            case "Helvetica":
                if (bold && italic) return "Helvetica-BoldOblique";
                if (bold) return "Helvetica-Bold";
                return "Helvetica-Oblique";
            case "Courier":
                if (bold && italic) return "Courier-BoldOblique";
                if (bold) return "Courier-Bold";
                return "Courier-Oblique";
            case "Times":
                if (bold && italic) return "Times-BoldItalic";
                if (bold) return "Times-Bold";
                return "Times-Italic";
            default:
                return family;
        }
    }

    /**
     * Returns the marker to print for a note. A user-supplied override
     * ({@link Note#setText} with non-empty value) wins; otherwise the next
     * auto-number from the appropriate counter is used.
     */
    private String resolveNoteMarker(Note note, boolean isEndnote) {
        String override = note.getText();
        if (override != null && !override.isEmpty()) {
            return override;
        }
        return String.valueOf(isEndnote ? nextEndnoteNumber++ : nextFootnoteNumber++);
    }

    /**
     * Flattens a note's body paragraphs into a single string. Only
     * {@link TextFragment} paragraphs are supported — richer paragraphs
     * (tables, floating boxes inside a note body) would need separate
     * handling but the tests in scope don't exercise that.
     */
    private String extractNoteBody(Note note) {
        StringBuilder sb = new StringBuilder();
        if (note == null) return "";
        for (org.aspose.pdf.BaseParagraph p : note.getParagraphs()) {
            if (p instanceof TextFragment) {
                TextFragment fragment = (TextFragment) p;
                String t = fragment.getText();
                // A fragment assembled from segments can have no top-level text.
                // Preserve those segments in the note body as in ordinary flow.
                if ((t == null || t.isEmpty()) && !fragment.getSegments().isEmpty()) {
                    StringBuilder segmentText = new StringBuilder();
                    for (TextSegment segment : fragment.getSegments()) {
                        if (segment.getText() != null) segmentText.append(segment.getText());
                    }
                    t = segmentText.toString();
                }
                if (t == null || t.isEmpty()) continue;
                if (sb.length() > 0) sb.append('\n');
                sb.append(t);
            }
        }
        return sb.toString();
    }

    /**
     * Draws {@code marker} as superscript: smaller font, baseline raised by
     * a fraction of the body font size. Position is the end of the last
     * line + a small gap so the marker does not collide with the body text.
     */
    private void drawSuperscriptMarker(ContentStreamBuilder builder,
                                       String fontResource,
                                       double bodyFontSize,
                                       double atX,
                                       double bodyBaselineY,
                                       String marker) {
        if (marker == null || marker.isEmpty()) return;
        double size = Math.max(4.0, bodyFontSize * SUPERSCRIPT_FONT_RATIO);
        double y = bodyBaselineY + bodyFontSize * SUPERSCRIPT_RAISE_RATIO;
        // Aspose puts the marker flush against the body text (no gap), so
        // a 1pt gap shifts the superscript right and accumulates pHash bit
        // flips. Match Aspose by sitting on the exact end-of-line X.
        builder.beginText();
        builder.setFont(fontResource, size);
        builder.moveText(atX, y);
        builder.showText(marker);
        builder.endText();
    }

    /**
     * Renders the per-page footnote block: a thin horizontal separator
     * followed by each queued footnote as "marker body" on its own (possibly
     * wrapped) line, anchored at the bottom of the content area. Clears
     * {@link #pendingFootnotes} afterwards.
     */
    private void layoutFootnoteBlockIfAny(ContentStreamBuilder builder,
                                          ResourceBuilder resources,
                                          LayoutContext ctx) {
        if (pendingFootnotes.isEmpty()) return;
        drawNoteBlock(pendingFootnotes, builder, resources, ctx);
        pendingFootnotes.clear();
    }

    /**
     * Renders the document-level endnote block on the last page. Drains
     * {@link #pendingEndnotes}.
     */
    private void layoutEndnoteBlockIfLastPage(ContentStreamBuilder builder,
                                              ResourceBuilder resources,
                                              LayoutContext ctx) {
        if (pendingEndnotes.isEmpty()) return;
        if (currentPageNumber < totalPageCount) return;
        drawNoteBlock(pendingEndnotes, builder, resources, ctx);
        pendingEndnotes.clear();
    }

    /**
     * Shared note-block renderer. Anchors the block at the bottom of the
     * content area: short separator above, then each pending note as a
     * superscript marker followed by the body text on its own (possibly
     * wrapped) line. Notes that overflow the available bottom space are
     * silently dropped.
     */
    private void drawNoteBlock(List<PendingNote> notes,
                               ContentStreamBuilder builder,
                               ResourceBuilder resources,
                               LayoutContext ctx) {
        double bodyFontSize = DEFAULT_FONT_SIZE;
        String fontName = DEFAULT_FONT;
        String fontResource = resources.addFont(fontName);
        builder.registerFont(fontName);
        double noteSize = bodyFontSize * NOTE_FONT_RATIO;
        double noteLineHeight = TextLayoutHelper.getLineHeight(fontName, noteSize);
        double availWidth = ctx.getAvailableWidth();

        // Pre-wrap each note's body lines. The marker sits as superscript at
        // the start of the FIRST wrapped line of each note; continuation
        // lines hang under the body text (no marker).
        List<RenderedNoteLine> lines = new ArrayList<>();
        for (PendingNote pn : notes) {
            // Width consumed by the superscript marker so the body wraps
            // around it on the first line.
            String marker = pn.marker == null ? "" : pn.marker;
            double markerWidth = TextLayoutHelper.measureTextWidth(
                    marker, fontName, noteSize * SUPERSCRIPT_FONT_RATIO);
            double firstLineWidth = Math.max(1, availWidth - markerWidth);
            List<String> wrappedFirst = TextLayoutHelper.wrapText(
                    pn.body, fontName, noteSize, firstLineWidth);
            boolean firstSeen = false;
            if (wrappedFirst.isEmpty()) {
                lines.add(new RenderedNoteLine(marker, "", markerWidth));
                continue;
            }
            for (String w : wrappedFirst) {
                if (!firstSeen) {
                    lines.add(new RenderedNoteLine(marker, w, markerWidth));
                    firstSeen = true;
                } else {
                    lines.add(new RenderedNoteLine("", w, markerWidth));
                }
            }
        }
        if (lines.isEmpty()) return;

        double separatorGap = 4.0;
        double blockHeight = separatorGap + lines.size() * noteLineHeight + 2.0;
        double blockTop = ctx.getContentBottom() + blockHeight;
        double available = ctx.getCursorY() - ctx.getContentBottom();
        if (blockHeight > available) {
            blockTop = ctx.getCursorY();
        }

        // Short hairline separator above the block (filled rectangle —
        // ContentStreamBuilder exposes no moveTo/lineTo).
        double sepY = blockTop - 1.0;
        builder.rectangle(ctx.getContentLeft(), sepY, NOTE_SEPARATOR_WIDTH, 0.5);
        builder.fill();

        double y = blockTop - separatorGap - noteLineHeight;
        double leftX = ctx.getContentLeft();
        for (RenderedNoteLine rnl : lines) {
            if (y < ctx.getContentBottom()) break;
            // Superscript marker (only on the first line of each note).
            if (!rnl.marker.isEmpty()) {
                double supSize = Math.max(4.0, noteSize * SUPERSCRIPT_FONT_RATIO);
                double supY = y + noteSize * SUPERSCRIPT_RAISE_RATIO;
                builder.beginText();
                builder.setFont(fontResource, supSize);
                builder.moveText(leftX, supY);
                builder.showText(rnl.marker);
                builder.endText();
            }
            // Body — first line shifts right by the marker width, continuation
            // lines align with the first body character.
            if (!rnl.body.isEmpty()) {
                double bodyX = leftX + rnl.indent;
                builder.beginText();
                builder.setFont(fontResource, noteSize);
                builder.moveText(bodyX, y);
                builder.showText(rnl.body);
                builder.endText();
            }
            y -= noteLineHeight;
        }
    }

    /** One rendered line of the footnote/endnote block. */
    private static final class RenderedNoteLine {
        final String marker;   // empty for continuation lines
        final String body;
        final double indent;   // left padding for the body (= marker width)
        RenderedNoteLine(String marker, String body, double indent) {
            this.marker = marker;
            this.body = body;
            this.indent = indent;
        }
    }

    /**
     * Resets per-document note counters and queues. Called from
     * {@link org.aspose.pdf.Document#save} before laying out the first
     * page so consecutive saves of the same Document start from {@code 1}.
     */
    /**
     * Picks the right font resource for the current text run. When the
     * caller's {@link TextState} carries an embedded {@link org.aspose.pdf.text.Font}
     * with raw TTF bytes, the resource is registered as a Type0 composite
     * font and the {@link ContentStreamBuilder} is told to encode subsequent
     * {@code showText} calls as 2-byte CIDs. Otherwise registration falls
     * back to the standard Type1/WinAnsi path keyed on font name.
     */
    private String registerFontResource(TextState ts, String fontName,
                                        ResourceBuilder resources,
                                        ContentStreamBuilder builder) {
        return registerFontResource(ts, fontName, resources, builder, null);
    }

    /**
     * Variant of {@link #registerFontResource(TextState, String, ResourceBuilder, ContentStreamBuilder)}
     * that takes an explicit {@code fontOverride}, used by per-fragment
     * font substitution (e.g. SimSun → SimSun-ExtB). When non-null the
     * override is registered as the embedded font; otherwise the resolver
     * falls back to {@code ts.getFont()} exactly as before.
     */
    private String registerFontResource(TextState ts, String fontName,
                                        ResourceBuilder resources,
                                        ContentStreamBuilder builder,
                                        org.aspose.pdf.text.Font fontOverride) {
        org.aspose.pdf.text.Font font = fontOverride != null
                ? fontOverride
                : (ts != null ? ts.getFont() : null);
        if (font != null && font.isEmbedded()
                && font.getFontData() != null && font.getFontData().length > 0) {
            String embeddedRes = resources.addEmbeddedFont(font);
            if (embeddedRes != null) {
                builder.registerFont(font.getName());   // for stable Tf naming
                builder.markFontAsType0(embeddedRes, resources.getType0Reader(embeddedRes));
                return embeddedRes;
            }
        }
        String fontResource = resources.addFont(fontName);
        builder.registerFont(fontName);
        return fontResource;
    }

    /**
     * Preserve WinAnsi runs and encode other characters as glyph IDs in an
     * available composite font (ISO 32000-1, 9.7). A single requested font may
     * not cover every script, so fallback is chosen per code point.
     */
    private void showTextWithUnicodeFallback(String text, org.aspose.pdf.text.Font requested,
                                             String baseResource, double size,
                                             ResourceBuilder resources, ContentStreamBuilder builder) {
        boolean needsUnicode = false;
        for (int i = 0; i < text.length(); i++) {
            if (ContentStreamBuilder.unicodeToWinAnsi(text.charAt(i)) < 0) {
                needsUnicode = true;
                break;
            }
        }
        if (!needsUnicode) {
            builder.showText(text);
            return;
        }
        String current = baseResource;
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            String target = baseResource;
            {
                org.aspose.pdf.text.Font font = unicodeFontFor(requested, cp);
                if (font != null) {
                    String resource = resources.addUnicodeFont(font);
                    if (resource != null) {
                        builder.markFontAsType0(resource, resources.getType0Reader(resource));
                        target = resource;
                    }
                }
            }
            if (!target.equals(current)) {
                if (run.length() > 0) builder.showText(run.toString());
                run.setLength(0);
                builder.setFont(target, size);
                current = target;
            }
            run.appendCodePoint(cp);
            i += Character.charCount(cp);
        }
        if (run.length() > 0) builder.showText(run.toString());
    }

    private org.aspose.pdf.text.Font unicodeFontFor(org.aspose.pdf.text.Font requested, int cp) {
        String key = "requested:" + requested.getName() + ":" + System.identityHashCode(requested);
        org.aspose.pdf.engine.font.ttf.TrueTypeReader reader = unicodeReader(key, requested.getFontData());
        if (reader != null && reader.getGlyphId(cp) != 0) return requested;
        // Use the same system-font approach as TextBuilder, extended with faces
        // for scripts absent from Arial and Tahoma. Missing OS fonts are skipped.
        String[] candidates = {"tahoma", "arialuni", "simsun", "malgun", "nirmala",
                "msyh", "segoeui", "DejaVuSans", "NotoSans", "NotoSans-Regular",
                "NotoSansCJK-Regular", "NotoSansArabic-Regular", "NotoSansDevanagari-Regular"};
        for (String candidate : candidates) {
            byte[] data = org.aspose.pdf.engine.font.ttf.FontDiskLookup.loadByExactBasename(candidate);
            if (data == null) {
                data = org.aspose.pdf.engine.font.ttf.FontDiskLookup.loadByExactBasenameRecursive(candidate);
            }
            reader = unicodeReader(candidate, data);
            if (reader != null && reader.getGlyphId(cp) != 0) {
                org.aspose.pdf.text.Font font = unicodeFallbackFonts.get(candidate);
                if (font == null) {
                    font = new org.aspose.pdf.text.Font(candidate);
                    font.setFontData(data);
                    unicodeFallbackFonts.put(candidate, font);
                }
                return font;
            }
        }
        return null;
    }

    private org.aspose.pdf.engine.font.ttf.TrueTypeReader unicodeReader(String key, byte[] bytes) {
        if (unavailableUnicodeFonts.contains(key)) return null;
        org.aspose.pdf.engine.font.ttf.TrueTypeReader reader = unicodeFallbackReaders.get(key);
        if (reader != null) return reader;
        if (bytes != null) {
            try {
                reader = new org.aspose.pdf.engine.font.ttf.TrueTypeReader(bytes);
                unicodeFallbackReaders.put(key, reader);
                return reader;
            } catch (java.io.IOException ex) {
                LOG.fine("Cannot read Unicode font " + key + ": " + ex.getMessage());
            }
        }
        unavailableUnicodeFonts.add(key);
        return null;
    }

    /**
     * SimSun-ExtB substitution. When the fragment's text contains
     * supplementary-plane characters (≥ U+10000) and the embedded font is
     * SimSun, return a fresh {@code SimSun-ExtB} Font wrapping the bytes of
     * {@code simsunb.ttf}; otherwise return {@code null} (meaning: keep the
     * caller's Font as-is). The original {@link TextState} is never mutated.
     */
    private org.aspose.pdf.text.Font computeExtBOverride(TextState ts, String text) {
        if (ts == null || text == null || text.isEmpty()) return null;
        org.aspose.pdf.text.Font origFont = ts.getFont();
        if (origFont == null || !origFont.isEmbedded()) return null;
        if (origFont.getFontData() == null || origFont.getFontData().length == 0) return null;
        String name = origFont.getName();
        if (name == null || !name.equalsIgnoreCase("SimSun")) return null;
        if (!hasSupplementaryChar(text)) return null;

        byte[] extBBytes = simsunExtBBytes();
        if (extBBytes == null) return null;

        org.aspose.pdf.text.Font extB = new org.aspose.pdf.text.Font("SimSun-ExtB");
        extB.setFontData(extBBytes);
        extB.setEmbedded(true);
        return extB;
    }

    /** {@code true} when any UTF-16 high-surrogate appears in {@code s}. */
    private static boolean hasSupplementaryChar(String s) {
        for (int i = 0, n = s.length(); i < n; i++) {
            if (Character.isHighSurrogate(s.charAt(i))) return true;
        }
        return false;
    }

    /** Lazy single-load cache for simsunb.ttf. {@code null} if not on disk. */
    private static volatile byte[] CACHED_SIMSUN_EXTB;
    private static volatile boolean SIMSUN_EXTB_PROBED;

    private static byte[] simsunExtBBytes() {
        if (SIMSUN_EXTB_PROBED) return CACHED_SIMSUN_EXTB;
        synchronized (LayoutEngine.class) {
            if (!SIMSUN_EXTB_PROBED) {
                CACHED_SIMSUN_EXTB = org.aspose.pdf.engine.font.ttf
                        .FontDiskLookup.loadByExactBasename("simsunb");
                SIMSUN_EXTB_PROBED = true;
            }
        }
        return CACHED_SIMSUN_EXTB;
    }

    public void resetNoteState() {
        nextFootnoteNumber = 1;
        nextEndnoteNumber = 1;
        pendingFootnotes.clear();
        pendingEndnotes.clear();
        java.util.Arrays.fill(headingCounters, 0);
        lastLineBaselineY = Double.NaN;
        lastLineRightX = Double.NaN;
        lastLineHeight = Double.NaN;
        inlineFirstLineX = Double.NaN;
    }

    /**
     * Wraps {@code text} so that the first output line fits within
     * {@code firstWidth} (typically the slack on the previous paragraph's
     * last line) and subsequent lines fit within {@code restWidth} (the
     * regular content width). Pure-greedy: words go on the current line
     * as long as they fit, then overflow to the next.
     */
    private static List<String> wrapAsymmetric(String text, String fontName, double fontSize,
                                               double firstWidth, double restWidth) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isEmpty()) return result;
        String[] words = text.split(" ", -1);
        double spaceW = TextLayoutHelper.measureTextWidth(" ", fontName, fontSize);
        StringBuilder cur = new StringBuilder();
        double curWidth = 0;
        double maxWidth = firstWidth;
        for (String word : words) {
            double w = TextLayoutHelper.measureTextWidth(word, fontName, fontSize);
            double add = cur.length() == 0 ? w : spaceW + w;
            if (cur.length() == 0 || curWidth + add <= maxWidth) {
                if (cur.length() > 0) cur.append(' ');
                cur.append(word);
                curWidth += add;
            } else {
                result.add(cur.toString());
                cur.setLength(0);
                cur.append(word);
                curWidth = w;
                maxWidth = restWidth;   // subsequent lines use the full width
            }
        }
        if (cur.length() > 0) result.add(cur.toString());
        return result;
    }

    /**
     * Bumps the auto-sequence counter for {@code level} and returns the
     * dotted marker ("1", "1.1", "1.2.1", …) joined from levels 1..L.
     * Counters at depths greater than {@code level} are reset, matching the
     * outline behaviour used in Word/Aspose where a new H2 inside H1 #2
     * starts at "2.1" not "2.6".
     */
    private String advanceHeadingMarker(int level) {
        if (level < 1) level = 1;
        if (level > MAX_HEADING_LEVELS) level = MAX_HEADING_LEVELS;
        headingCounters[level - 1]++;
        for (int i = level; i < MAX_HEADING_LEVELS; i++) headingCounters[i] = 0;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < level; i++) {
            if (sb.length() > 0) sb.append('.');
            sb.append(headingCounters[i]);
        }
        return sb.toString();
    }

    /**
     * Lays out a Heading paragraph, rendering it as a TOC entry with optional
     * dot leader line and page number.
     * <p>
     * The heading text is indented based on its level (level * 20pt).
     * When the heading has a TOC page set, a dot leader and page number
     * are rendered at the right margin.
     * </p>
     *
     * @param heading   the heading to lay out
     * @param builder   the content stream builder
     * @param resources the resource builder
     * @param ctx       the layout context
     * @return the total height consumed
     */
    public double layoutHeading(Heading heading, ContentStreamBuilder builder,
                                 ResourceBuilder resources, LayoutContext ctx) {
        // Determine the display text from segments or text property
        String displayText = buildHeadingText(heading);
        if (displayText == null || displayText.isEmpty()) {
            return 0;
        }

        // Auto-numbered headings get a hierarchical prefix ("1", "1.1", "1.1.1", …)
        // joined with three spaces — matches the Aspose render template
        // (`1   Primary Level Heading`, `1.1   Secondary…`).
        if (heading.isAutoSequence()) {
            String marker = advanceHeadingMarker(heading.getLevel());
            displayText = marker + "   " + displayText;
        }

        // Get font info from heading's TextState or segments
        TextState ts = heading.getTextState();
        String fontName = DEFAULT_FONT;
        double fontSize = DEFAULT_FONT_SIZE;
        Color fgColor = null;

        // If segments have TextState, use the first segment's style
        if (!heading.getSegments().isEmpty()) {
            TextSegment firstSeg = heading.getSegments().get(0);
            if (firstSeg.getTextState() != null) {
                ts = firstSeg.getTextState();
            }
        }

        if (ts != null) {
            if (ts.getFontName() != null) {
                fontName = ts.getFontName();
            }
            if (ts.getFontSize() > 0) {
                fontSize = ts.getFontSize();
            }
            fgColor = ts.getForegroundColor();
        }

        // Register font (Type0 embedded path when applicable, Type1 otherwise).
        String fontResource = registerFontResource(ts, fontName, resources, builder);

        // The default heading leading is its font size.
        double lineHeight = fontSize;

        if (!ctx.hasSpace(lineHeight)) {
            LOG.fine("Not enough space for heading; stopping layout");
            return 0;
        }

        // Heading indent: only the TOC mode applies the per-level shift, so
        // normal headings (`tocPage == null`) line up with the body text.
        boolean isTocEntry = heading.getTocPage() != null;
        double indent = isTocEntry ? (heading.getLevel() - 1) * 20.0 : 0.0;
        double lineX = ctx.getContentLeft() + indent;
        double availWidth = ctx.getAvailableWidth() - indent;
        String pageNumberStr = "";
        double pageNumberWidth = 0;
        double dotWidth = TextLayoutHelper.measureTextWidth(".", fontName, fontSize);

        if (isTocEntry && heading.getDestinationPage() != null) {
            int destPageNum = heading.getDestinationPage().getNumber();
            pageNumberStr = String.valueOf(destPageNum);
            pageNumberWidth = TextLayoutHelper.measureTextWidth(pageNumberStr, fontName, fontSize);
        }

        // Measure text width
        double textWidth = TextLayoutHelper.measureTextWidth(displayText, fontName, fontSize);

        // A normal heading follows the same content width as body text. TOC
        // entries retain their separate leader and destination-number layout.
        if (!isTocEntry && textWidth > availWidth) {
            double consumed = 0;
            for (String line : TextLayoutHelper.wrapText(displayText, fontName, fontSize, availWidth)) {
                if (!ctx.hasSpace(lineHeight)) break;
                builder.beginText();
                if (fgColor != null) emitColor(fgColor, builder, true);
                builder.setFont(fontResource, fontSize);
                builder.moveText(lineX, ctx.getCursorY() - lineHeight);
                builder.showText(line);
                builder.endText();
                ctx.advanceCursor(lineHeight);
                consumed += lineHeight;
            }
            return consumed;
        }

        // Render heading text
        builder.beginText();
        if (fgColor != null) {
            emitColor(fgColor, builder, true);
        }
        builder.setFont(fontResource, fontSize);
        builder.moveText(lineX, ctx.getCursorY() - lineHeight);
        builder.showText(displayText);
        builder.endText();

        // Render dot leader and page number if in TOC mode
        if (isTocEntry && !pageNumberStr.isEmpty()) {
            double dotsStartX = lineX + textWidth + dotWidth;
            double pageNumX = ctx.getContentRight() - pageNumberWidth;
            double dotsEndX = pageNumX - dotWidth;

            // Build dot leader string
            if (dotsEndX > dotsStartX && dotWidth > 0) {
                int dotCount = (int) ((dotsEndX - dotsStartX) / dotWidth);
                StringBuilder dots = new StringBuilder();
                for (int i = 0; i < dotCount; i++) {
                    dots.append('.');
                }
                if (dots.length() > 0) {
                    builder.beginText();
                    if (fgColor != null) {
                        emitColor(fgColor, builder, true);
                    }
                    builder.setFont(fontResource, fontSize);
                    builder.moveText(dotsStartX, ctx.getCursorY() - lineHeight);
                    builder.showText(dots.toString());
                    builder.endText();
                }
            }

            // Render page number at right margin
            builder.beginText();
            if (fgColor != null) {
                emitColor(fgColor, builder, true);
            }
            builder.setFont(fontResource, fontSize);
            builder.moveText(pageNumX, ctx.getCursorY() - lineHeight);
            builder.showText(pageNumberStr);
            builder.endText();
        }

        ctx.advanceCursor(lineHeight);
        return lineHeight;
    }

    /**
     * Builds the display text for a heading from its segments or text property.
     *
     * @param heading the heading
     * @return the display text, or empty string
     */
    private String buildHeadingText(Heading heading) {
        if (!heading.getSegments().isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (TextSegment seg : heading.getSegments()) {
                if (seg.getText() != null) {
                    sb.append(seg.getText());
                }
            }
            return sb.toString();
        }
        return heading.getText() != null ? heading.getText() : "";
    }

    /**
     * Lays out a Table with borders, backgrounds, and cell content.
     *
     * @param table     the table
     * @param builder   the content stream builder
     * @param resources the resource builder
     * @param ctx       the layout context
     * @return the total height consumed
     */
    public double layoutTable(Table table, ContentStreamBuilder builder,
                               ResourceBuilder resources, LayoutContext ctx) {
        double tableStartY = ctx.getCursorY();
        double tableX = ctx.getContentLeft();

        // Parse column widths. If none are specified, Aspose auto-sizes the table:
        // the number of columns is derived from the widest row (counting colspans)
        // and the available content width is distributed evenly across them.
        double[] colWidths = parseColumnWidths(table.getColumnWidths(), ctx.getContentRight() - tableX);
        if (colWidths.length == 0) {
            int columnCount = countColumns(table);
            if (columnCount == 0) {
                LOG.fine("Table has no rows/cells; nothing to lay out");
                return 0;
            }
            double available = ctx.getContentRight() - tableX;
            if (available <= 0) {
                available = columnCount * DEFAULT_AUTO_COLUMN_WIDTH;
            }
            double each = available / columnCount;
            colWidths = new double[columnCount];
            for (int i = 0; i < columnCount; i++) {
                colWidths[i] = each;
            }
        }
        double totalTableWidth = 0;
        for (double w : colWidths) {
            totalTableWidth += w;
        }

        // Default cell padding
        MarginInfo defaultPadding = table.getDefaultCellPadding();
        double padTop = defaultPadding != null ? defaultPadding.getTop() : DEFAULT_CELL_PADDING;
        double padBottom = defaultPadding != null ? defaultPadding.getBottom() : DEFAULT_CELL_PADDING;
        double padLeft = defaultPadding != null ? defaultPadding.getLeft() : DEFAULT_CELL_PADDING;
        double padRight = defaultPadding != null ? defaultPadding.getRight() : DEFAULT_CELL_PADDING;

        double totalHeight = 0;

        // Pre-compute each row's natural height so a row-spanning cell can be drawn
        // across the sum of the rows it covers (rowSpan needs the heights of the
        // rows BELOW the current one, which the single-pass loop would not know yet).
        Rows rowList = table.getRows();
        int rowCount = rowList.size();
        double[] rowHeights = new double[rowCount];
        for (int ri = 0; ri < rowCount; ri++) {
            Row row = rowList.get(ri);
            double rh = calculateRowHeight(row, colWidths, resources, padTop, padBottom,
                    padLeft, padRight, table);
            if (row.getFixedRowHeight() > 0) {
                rh = row.getFixedRowHeight();
            }
            if (row.getMinRowHeight() > 0 && rh < row.getMinRowHeight()) {
                rh = row.getMinRowHeight();
            }
            rowHeights[ri] = rh;
        }

        // Carry grid: how many more rows each column is occupied by a rowSpan cell
        // anchored above. A column with carry>0 is skipped in the current row.
        int[] carry = new int[colWidths.length];

        for (int ri = 0; ri < rowCount; ri++) {
            Row row = rowList.get(ri);
            double rowHeight = rowHeights[ri];

            if (!ctx.hasSpace(rowHeight)) {
                LOG.fine("Not enough space for table row; stopping table layout");
                break;
            }

            double cellY = ctx.getCursorY();
            double cellX = tableX;
            int col = 0;
            int ci = 0;
            Cells cells = row.getCells();

            while (col < colWidths.length) {
                if (carry[col] > 0) {
                    // Occupied by a rowSpan cell anchored above — skip this column.
                    carry[col]--;
                    cellX += colWidths[col];
                    col++;
                    continue;
                }
                if (ci >= cells.size()) {
                    break;
                }
                Cell cell = cells.get(ci++);

                int span = Math.max(1, cell.getColSpan());
                int endCol = Math.min(col + span, colWidths.length);
                double cellWidth = 0;
                for (int i = col; i < endCol; i++) {
                    cellWidth += colWidths[i];
                }

                // Height across the spanned rows (rowSpan).
                int rowSpan = Math.max(1, cell.getRowSpan());
                int endRow = Math.min(ri + rowSpan, rowCount);
                double cellHeight = 0;
                for (int rr = ri; rr < endRow; rr++) {
                    cellHeight += rowHeights[rr];
                }

                // Draw cell background
                Color cellBg = cell.getBackgroundColor();
                if (cellBg == null) {
                    cellBg = row.getBackgroundColor();
                }
                if (cellBg == null) {
                    cellBg = table.getBackgroundColor();
                }
                if (cellBg != null) {
                    builder.saveState();
                    emitColor(cellBg, builder, true);
                    builder.rectangle(cellX, cellY - cellHeight, cellWidth, cellHeight);
                    builder.fill();
                    builder.restoreState();
                }

                // Draw cell border
                BorderInfo cellBorder = cell.getBorder();
                if (cellBorder == null) {
                    cellBorder = table.getDefaultCellBorder();
                }
                if (cellBorder != null) {
                    drawCellBorder(builder, cellBorder, cellX, cellY, cellWidth, cellHeight);
                }

                // Layout cell content
                MarginInfo cellPadding = cell.getMargin();
                double cpTop = cellPadding != null ? cellPadding.getTop() : padTop;
                double cpLeft = cellPadding != null ? cellPadding.getLeft() : padLeft;
                double cpRight = cellPadding != null ? cellPadding.getRight() : padRight;

                // Create a temporary sub-context for cell content
                double innerX = cellX + cpLeft;
                double innerY = cellY - cpTop;
                double innerWidth = cellWidth - cpLeft - cpRight;

                layoutCellContent(cell, builder, resources, innerX, innerY, innerWidth);

                // Reserve the spanned columns for the rows below.
                if (rowSpan > 1) {
                    for (int i = col; i < endCol; i++) {
                        carry[i] = rowSpan - 1;
                    }
                }

                cellX += cellWidth;
                col = endCol;
            }

            ctx.advanceCursor(rowHeight);
            totalHeight += rowHeight;
        }

        // Draw table border
        BorderInfo tableBorder = table.getBorder();
        if (tableBorder != null) {
            drawCellBorder(builder, tableBorder, tableX, tableStartY,
                    totalTableWidth, totalHeight);
        }

        return totalHeight;
    }

    /**
     * Applies stamp overlays (TextStamp, ImageStamp, PageNumberStamp) to the page.
     * <p>
     * Stamps are rendered at their specified positions independent of the normal
     * layout flow. Text stamps use the specified font and color.
     * </p>
     *
     * @param page      the page
     * @param builder   the content stream builder
     * @param resources the resource builder
     */
    public void layoutStamps(Page page, ContentStreamBuilder builder, ResourceBuilder resources) {
        // Stamps would be applied via page.addStamp() mechanism
        // For now this is a placeholder that can be called externally
        LOG.fine("layoutStamps called (placeholder)");
    }

    /**
     * Lays out a TextStamp at its specified position.
     *
     * @param stamp     the text stamp
     * @param builder   the content stream builder
     * @param resources the resource builder
     * @param pageWidth the page width for alignment
     */
    public void layoutTextStamp(TextStamp stamp, ContentStreamBuilder builder,
                                 ResourceBuilder resources, double pageWidth) {
        if (stamp == null || stamp.getValue() == null || stamp.getValue().isEmpty()) {
            return;
        }

        // Substitute page number variables in stamp text
        String stampText = stamp.getValue();
        if (stampText.contains("$p") || stampText.contains("$P")) {
            stampText = stampText.replace("$P", String.valueOf(totalPageCount));
            stampText = stampText.replace("$p", String.valueOf(currentPageNumber));
        }

        TextState ts = stamp.getTextState();
        String fontName = (ts != null && ts.getFontName() != null) ? ts.getFontName() : DEFAULT_FONT;
        double fontSize = (ts != null && ts.getFontSize() > 0) ? ts.getFontSize() : DEFAULT_FONT_SIZE;

        String fontResource = resources.addFont(fontName);
        builder.registerFont(fontName);

        double x = stamp.getXIndent();
        double y = stamp.getYIndent();

        // Handle horizontal alignment
        if (stamp.getHorizontalAlignment() == HorizontalAlignment.Center) {
            double textWidth = TextLayoutHelper.measureTextWidth(stampText, fontName, fontSize);
            x = (pageWidth - textWidth) / 2.0;
        } else if (stamp.getHorizontalAlignment() == HorizontalAlignment.Right) {
            double textWidth = TextLayoutHelper.measureTextWidth(stampText, fontName, fontSize);
            x = pageWidth - textWidth - stamp.getXIndent();
        }

        builder.saveState();
        Color fgColor = (ts != null) ? ts.getForegroundColor() : null;
        if (fgColor != null) {
            emitColor(fgColor, builder, true);
        }
        builder.beginText();
        builder.setFont(fontResource, fontSize);
        builder.moveText(x, y);
        builder.showText(stampText);
        builder.endText();
        builder.restoreState();
    }

    // ---- Private helpers ----

    /**
     * Lays out an HtmlFragment by stripping HTML tags and rendering as plain text.
     */
    private double layoutHtmlFragment(HtmlFragment html, ContentStreamBuilder builder,
                                       ResourceBuilder resources, LayoutContext ctx) {
        String htmlText = html.getHtmlText();
        if (htmlText == null || htmlText.isEmpty()) {
            return 0;
        }
        // Simple tag stripping to get plain text
        String plainText = stripHtmlTags(htmlText);
        if (plainText.isEmpty()) {
            return 0;
        }
        return layoutTextFragment(htmlAsPlainText(html, plainText), builder, resources, ctx);
    }

    // Keep the text fallback identical in normal flow and table cells.
    private TextFragment htmlAsPlainText(HtmlFragment html, String plainText) {
        TextFragment tf = new TextFragment(plainText);
        tf.setHorizontalAlignment(html.getHorizontalAlignment());
        if (html.getTextState() != null) tf.setTextState(html.getTextState());
        return tf;
    }

    /**
     * Strips HTML tags from a string, converting br/p tags to newlines.
     */
    private String stripHtmlTags(String html) {
        String text = html;
        text = BR_TAG.matcher(text).replaceAll("\n");
        text = P_OPEN_TAG.matcher(text).replaceAll("\n");
        text = P_CLOSE_TAG.matcher(text).replaceAll("");
        text = ANY_TAG.matcher(text).replaceAll("");
        // Entities are literal substitutions — no regex needed.
        text = text.replace("&amp;", "&");
        text = text.replace("&lt;", "<");
        text = text.replace("&gt;", ">");
        text = text.replace("&nbsp;", " ");
        text = text.replace("&quot;", "\"");
        return text.trim();
    }

    /**
     * Lays out a FloatingBox by rendering its contained paragraphs at the box's position.
     */
    private double layoutFloatingBox(FloatingBox box, ContentStreamBuilder builder,
                                      ResourceBuilder resources, LayoutContext ctx) {
        double savedX = ctx.getCursorX();
        double savedY = ctx.getCursorY();

        // If the box has explicit position, use it
        if (box.getLeft() > 0 || box.getTop() > 0) {
            ctx.setCursorX(ctx.getContentLeft() + box.getLeft());
            if (box.getTop() > 0) {
                ctx.setCursorY(ctx.getContentTop() - box.getTop());
            }
        }

        // Draw background
        if (box.getBackgroundColor() != null && box.getWidth() > 0 && box.getHeight() > 0) {
            builder.saveState();
            emitColor(box.getBackgroundColor(), builder, true);
            builder.rectangle(ctx.getCursorX(), ctx.getCursorY() - box.getHeight(),
                    box.getWidth(), box.getHeight());
            builder.fill();
            builder.restoreState();
        }

        double totalHeight = 0;
        Paragraphs paras = box.getParagraphs();
        if (paras != null) {
            for (BaseParagraph para : paras) {
                totalHeight += layoutParagraph(para, builder, resources, ctx);
            }
        }

        // If box has explicit height, use that instead
        if (box.getHeight() > 0) {
            totalHeight = box.getHeight();
        }

        // Restore cursor if this was a positioned box
        if (box.getLeft() > 0 || box.getTop() > 0) {
            ctx.setCursorX(savedX);
            ctx.setCursorY(savedY);
            // Floating boxes don't consume space in the normal flow
            return 0;
        }

        return totalHeight;
    }

    /**
     * Lays out an {@link Image} paragraph by decoding the source file (or
     * stream), packaging it as an Image XObject in the page's resources, and
     * emitting a {@code cm}+{@code Do} pair in the content stream at the
     * current cursor position. Honours {@link Image#getFixWidth()} /
     * {@link Image#getFixHeight()} when set; otherwise falls back to the
     * decoded source dimensions (in points = pixels at 72 DPI).
     *
     * <p>JPEG inputs go through verbatim with {@code /Filter /DCTDecode}
     * (lossless reuse of the source bytes). Other formats (GIF, PNG, BMP)
     * are decoded into a {@link java.awt.image.BufferedImage}, repacked as
     * 8-bit DeviceRGB, and {@code /FlateDecode}-compressed.</p>
     *
     * <p>When {@link Image#isInLineParagraph()} is true, the image renders
     * to the right of the previous paragraph's last text line (sharing the
     * baseline), and {@link #lastLineRightX} is updated so a subsequent
     * inline text fragment continues on the same row.</p>
     */
    private double layoutImage(Image image, ContentStreamBuilder builder,
                                ResourceBuilder resources, LayoutContext ctx) {
        byte[] rawBytes = readImageBytes(image);
        if (rawBytes == null || rawBytes.length == 0) {
            // No file/stream — fall back to the old placeholder behaviour so
            // layouts that mention an Image but don't supply data still
            // reserve vertical space and don't crash.
            return reserveImagePlaceholder(image, ctx);
        }
        DecodedImage decoded = image.getSelectedFrame() >= 0
                ? decodeImageFrame(rawBytes, image.getSelectedFrame())
                : decodeImageBytes(rawBytes);
        if (decoded == null) {
            LOG.warning(() -> "Could not decode image; falling back to placeholder");
            return reserveImagePlaceholder(image, ctx);
        }

        // Default to a 1-pixel = 1-point mapping (matches the implicit Aspose
        // default of treating a `new Image()` as native-size at 72 DPI when no
        // FixWidth/FixHeight is supplied).
        double w = image.getFixWidth() > 0 ? image.getFixWidth() : decoded.width;
        double h = image.getFixHeight() > 0 ? image.getFixHeight() : decoded.height;
        w *= image.getImageScale();
        h *= image.getImageScale();

        // Determine origin. Inline images sit to the right of the prior
        // paragraph's last baseline (sharing the row); normal-flow images
        // anchor at the content margin.
        boolean inline = !Double.isNaN(inlineFirstLineX);
        double imgX;
        double imgY;
        if (inline) {
            imgX = inlineFirstLineX;
            // Use previous line's height as a rough proxy for the image
            // baseline so the box sits next to the surrounding glyphs.
            double base = !Double.isNaN(lastLineBaselineY) ? lastLineBaselineY : ctx.getCursorY() - h;
            imgY = base;
            inlineFirstLineX = Double.NaN;   // consume
        } else {
            imgX = ctx.getContentLeft();
            imgY = ctx.getCursorY() - h;
        }

        String resName = resources.addImage(image.toString() + "@" + System.identityHashCode(image),
                buildImageXObject(decoded));
        builder.saveState();
        builder.concatMatrix(w, 0, 0, h, imgX, imgY);
        builder.drawXObject(resName);
        builder.restoreState();

        if (inline) {
            // Publish updated inline state so a trailing inline text fragment
            // (e.g. PDFNEWNET_37521) continues on the same row to the right
            // of the image.
            lastLineRightX = imgX + w;
            lastLineBaselineY = imgY;
            lastLineHeight = Math.max(lastLineHeight, h);
            return 0;   // do not advance the cursor for an inline image
        }
        ctx.advanceCursor(h);
        return h;
    }

    /** Falls back to reserving placeholder space when image data is unavailable. */
    private double reserveImagePlaceholder(Image image, LayoutContext ctx) {
        double w = image.getFixWidth() > 0 ? image.getFixWidth() : 100;
        double h = image.getFixHeight() > 0 ? image.getFixHeight() : 100;
        h *= image.getImageScale();
        ctx.advanceCursor(h);
        return h;
    }

    /** Reads image bytes from the configured file path or input stream. */
    private byte[] readImageBytes(Image image) {
        try {
            if (image.getFile() != null) {
                return java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(image.getFile()));
            }
            if (image.getImageStream() != null) {
                java.io.InputStream in = image.getImageStream();
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                // The layout reads an image twice (row-height measure, then draw);
                // a one-shot stream would be empty on the second read. Rewind it so
                // the draw pass gets the bytes too (ByteArrayInputStream et al.).
                try {
                    in.reset();
                } catch (java.io.IOException ignore) {
                    // non-resettable stream — nothing more we can do
                }
                return out.toByteArray();
            }
        } catch (java.io.IOException e) {
            LOG.warning(() -> "Failed to read image bytes: " + e.getMessage());
        }
        return null;
    }

    /** Decoded image data ready to be wrapped as a PDF Image XObject. */
    private static final class DecodedImage {
        final int width;
        final int height;
        final String filter;        // "DCTDecode" for verbatim JPEG, "FlateDecode" otherwise
        final String colorSpace;    // "DeviceRGB" or "DeviceGray"
        final byte[] encodedBytes;
        DecodedImage(int w, int h, String filter, String cs, byte[] bytes) {
            this.width = w; this.height = h;
            this.filter = filter; this.colorSpace = cs;
            this.encodedBytes = bytes;
        }
    }

    private DecodedImage decodeImageBytes(byte[] raw) {
        // JPEG fast path: forward the source bytes through /DCTDecode so PDF
        // viewers decode them natively (lossless reuse).
        if (raw.length >= 4 && (raw[0] & 0xFF) == 0xFF && (raw[1] & 0xFF) == 0xD8) {
            int[] dims = readJpegDimensions(raw);
            if (dims != null) {
                String cs = dims[2] == 1 ? "DeviceGray"
                        : dims[2] == 4 ? "DeviceCMYK" : "DeviceRGB";
                return new DecodedImage(dims[0], dims[1], "DCTDecode", cs, raw);
            }
        }
        // General path: decode through ImageIO (covers GIF/PNG/BMP/TIFF/…).
        // Use an in-memory stream cache: the default disk cache spills every
        // decoded stream to a temp file (Files.createTempFile), needless I/O for
        // the in-memory byte arrays we always hand it.
        javax.imageio.ImageIO.setUseCache(false);
        try {
            java.awt.image.BufferedImage bi = javax.imageio.ImageIO.read(
                    new java.io.ByteArrayInputStream(raw));
            if (bi == null) return null;
            return packBufferedImage(bi);
        } catch (java.io.IOException e) {
            LOG.warning(() -> "ImageIO failed to decode: " + e.getMessage());
            return null;
        }
    }

    /**
     * Decodes one specific frame of a multi-frame image source (multi-page
     * TIFF, animated GIF) through the ImageIO reader plugin.
     *
     * @param raw   the raw source bytes
     * @param frame the 0-based frame index
     * @return the decoded frame, or {@code null} if the frame cannot be read
     */
    private DecodedImage decodeImageFrame(byte[] raw, int frame) {
        javax.imageio.ImageIO.setUseCache(false); // in-memory stream cache; no temp file
        try (javax.imageio.stream.ImageInputStream iis =
                     javax.imageio.ImageIO.createImageInputStream(new java.io.ByteArrayInputStream(raw))) {
            java.util.Iterator<javax.imageio.ImageReader> readers = javax.imageio.ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) return null;
            javax.imageio.ImageReader reader = readers.next();
            try {
                reader.setInput(iis, false, true);
                java.awt.image.BufferedImage bi = reader.read(frame);
                return bi == null ? null : packBufferedImage(bi);
            } finally {
                reader.dispose();
            }
        } catch (Exception e) {
            LOG.warning(() -> "Failed to decode image frame " + frame + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * Packs a decoded {@link java.awt.image.BufferedImage} as 8-bit DeviceRGB
     * with {@code /FlateDecode} compression, compositing any alpha channel
     * against white so transparent backgrounds match the page paper.
     */
    private static DecodedImage packBufferedImage(java.awt.image.BufferedImage bi) {
        int w = bi.getWidth();
        int h = bi.getHeight();
        byte[] rgb = new byte[w * h * 3];
        int idx = 0;
        // Fast path: an opaque sRGB image (the common JPEG/PNG case, decoded to
        // TYPE_3BYTE_BGR) has no alpha to composite and its raster samples already
        // ARE the 0-255 R,G,B values. Reading them a row at a time skips the
        // per-pixel colour-model conversion getRGB(x, y) performs (the hot path for
        // ComponentColorModel images). Byte-identical to the getRGB path for this
        // case (verified); anything with alpha or a non-sRGB space falls through to
        // the general getRGB loop below.
        if (!bi.getColorModel().hasAlpha()
                && bi.getColorModel().getColorSpace().isCS_sRGB()
                && bi.getRaster().getNumBands() >= 3) {
            java.awt.image.Raster raster = bi.getRaster();
            int bands = raster.getNumBands();
            int[] rowSamples = new int[w * bands];
            for (int y = 0; y < h; y++) {
                raster.getPixels(0, y, w, 1, rowSamples);
                for (int x = 0; x < w; x++) {
                    int base = x * bands;
                    rgb[idx++] = (byte) rowSamples[base];
                    rgb[idx++] = (byte) rowSamples[base + 1];
                    rgb[idx++] = (byte) rowSamples[base + 2];
                }
            }
            byte[] fast = flateCompress(rgb);
            return new DecodedImage(w, h, "FlateDecode", "DeviceRGB", fast);
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = bi.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = argb & 0xFF;
                if (a < 255) {
                    r = (r * a + 255 * (255 - a)) / 255;
                    g = (g * a + 255 * (255 - a)) / 255;
                    b = (b * a + 255 * (255 - a)) / 255;
                }
                rgb[idx++] = (byte) r;
                rgb[idx++] = (byte) g;
                rgb[idx++] = (byte) b;
            }
        }
        byte[] compressed = flateCompress(rgb);
        return new DecodedImage(w, h, "FlateDecode", "DeviceRGB", compressed);
    }

    /**
     * Returns the 0-based indices of the frames of a multi-frame image that
     * actually decode. A single-frame (or non-TIFF, non-animated) source
     * returns a one-element array; a source ImageIO cannot read at all
     * returns an empty array. Broken frames inside an otherwise valid
     * multi-page TIFF are skipped — Aspose paginates only decodable frames
     * (PDFNET-38363: a 21-frame TIFF with one corrupt frame yields 20 pages).
     *
     * @param raw the raw source bytes
     * @return the decodable frame indices, in order
     */
    public static int[] getDecodableImageFrames(byte[] raw) {
        if (raw == null || raw.length == 0) return new int[0];
        // JPEG sources take the verbatim /DCTDecode path and are single-frame.
        if (raw.length >= 2 && (raw[0] & 0xFF) == 0xFF && (raw[1] & 0xFF) == 0xD8) {
            return new int[]{0};
        }
        try (javax.imageio.stream.ImageInputStream iis =
                     javax.imageio.ImageIO.createImageInputStream(new java.io.ByteArrayInputStream(raw))) {
            java.util.Iterator<javax.imageio.ImageReader> readers = javax.imageio.ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) return new int[0];
            javax.imageio.ImageReader reader = readers.next();
            try {
                reader.setInput(iis, false, true);
                int count;
                try {
                    count = reader.getNumImages(true);
                } catch (Exception e) {
                    count = 1;
                }
                if (count <= 1) return new int[]{0};
                java.util.List<Integer> ok = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    try {
                        if (reader.read(i) != null) ok.add(i);
                    } catch (Exception e) {
                        LOG.fine("Skipping undecodable frame " + i + ": " + e.getMessage());
                    }
                }
                int[] result = new int[ok.size()];
                for (int i = 0; i < result.length; i++) result[i] = ok.get(i);
                return result;
            } finally {
                reader.dispose();
            }
        } catch (Exception e) {
            return new int[0];
        }
    }

    /**
     * Wraps a {@link DecodedImage} into a PDF Image XObject PdfStream ready
     * for registration through {@link ResourceBuilder#addImage}.
     */
    private org.aspose.pdf.engine.pdfobjects.PdfStream buildImageXObject(DecodedImage di) {
        org.aspose.pdf.engine.pdfobjects.PdfStream s = new org.aspose.pdf.engine.pdfobjects.PdfStream();
        s.set(PdfName.of("Type"), PdfName.of("XObject"));
        s.set(PdfName.of("Subtype"), PdfName.of("Image"));
        s.set(PdfName.of("Width"), org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(di.width));
        s.set(PdfName.of("Height"), org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(di.height));
        s.set(PdfName.of("BitsPerComponent"), org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(8));
        s.set(PdfName.of("ColorSpace"), PdfName.of(di.colorSpace));
        s.set(PdfName.of("Filter"), PdfName.of(di.filter));
        s.setEncodedData(di.encodedBytes);
        return s;
    }

    /** Deflate-compress raw bytes for embedding as a /FlateDecode stream. */
    private static byte[] flateCompress(byte[] raw) {
        java.util.zip.Deflater def = new java.util.zip.Deflater();
        def.setInput(raw);
        def.finish();
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(raw.length / 2);
        byte[] buf = new byte[8192];
        while (!def.finished()) {
            int n = def.deflate(buf);
            out.write(buf, 0, n);
        }
        def.end();
        return out.toByteArray();
    }

    /** Parses JPEG SOFn marker for width/height/components. Mirrors PdfFileMend. */
    private static int[] readJpegDimensions(byte[] data) {
        int i = 2;
        while (i + 3 < data.length) {
            if ((data[i] & 0xFF) != 0xFF) return null;
            int marker = data[i + 1] & 0xFF;
            if (marker >= 0xD0 && marker <= 0xD9) { i += 2; continue; }
            if (marker == 0x01) { i += 2; continue; }
            int segLen = ((data[i + 2] & 0xFF) << 8) | (data[i + 3] & 0xFF);
            if (marker >= 0xC0 && marker <= 0xCF
                    && marker != 0xC4 && marker != 0xC8 && marker != 0xCC) {
                int h = ((data[i + 5] & 0xFF) << 8) | (data[i + 6] & 0xFF);
                int w = ((data[i + 7] & 0xFF) << 8) | (data[i + 8] & 0xFF);
                int comps = data[i + 9] & 0xFF;
                if (w > 0 && h > 0) return new int[]{w, h, comps};
            }
            i += 2 + segLen;
        }
        return null;
    }

    /**
     * Calculates the height needed for a table row based on its cell content.
     */
    private double calculateRowHeight(Row row, double[] colWidths, ResourceBuilder resources,
                                       double padTop, double padBottom,
                                       double padLeft, double padRight, Table table) {
        double maxHeight = TextLayoutHelper.getLineHeight(DEFAULT_FONT, DEFAULT_FONT_SIZE)
                + padTop + padBottom;
        int cellIndex = 0;

        for (Cell cell : row.getCells()) {
            if (cellIndex >= colWidths.length) {
                break;
            }

            double cellWidth = 0;
            for (int i = cellIndex; i < Math.min(cellIndex + cell.getColSpan(), colWidths.length); i++) {
                cellWidth += colWidths[i];
            }

            MarginInfo cellPadding = cell.getMargin();
            double cpTop = cellPadding != null ? cellPadding.getTop() : padTop;
            double cpBottom = cellPadding != null ? cellPadding.getBottom() : padBottom;
            double cpLeft = cellPadding != null ? cellPadding.getLeft() : padLeft;
            double cpRight = cellPadding != null ? cellPadding.getRight() : padRight;

            double innerWidth = cellWidth - cpLeft - cpRight;
            double cellContentHeight = measureCellContent(cell, innerWidth);
            double totalCellHeight = cellContentHeight + cpTop + cpBottom;

            if (totalCellHeight > maxHeight) {
                maxHeight = totalCellHeight;
            }

            cellIndex += cell.getColSpan();
        }
        return maxHeight;
    }

    /**
     * Measures the content height of a cell (without padding).
     */
    private double measureCellContent(Cell cell, double innerWidth) {
        double totalHeight = 0;
        Paragraphs paras = cell.getParagraphs();
        if (paras == null || paras.size() == 0) {
            return 0;
        }

        for (BaseParagraph para : paras) {
            if (para instanceof HtmlFragment) {
                HtmlFragment html = (HtmlFragment) para;
                para = htmlAsPlainText(html, stripHtmlTags(html.getHtmlText()));
            }
            if (para instanceof TextFragment) {
                TextFragment tf = (TextFragment) para;
                TextState ts = tf.getTextState();
                String fontName = (ts != null && ts.getFontName() != null) ? ts.getFontName() : DEFAULT_FONT;
                double fontSize = (ts != null && ts.getFontSize() > 0) ? ts.getFontSize() : DEFAULT_FONT_SIZE;

                String text = tf.getText();
                if (text != null && !text.isEmpty()) {
                    List<String> lines = TextLayoutHelper.wrapText(text, fontName, fontSize, innerWidth);
                    // Honour an explicitly-set line spacing (as the flowing-text path
                    // does) so a caller asking for iText-style 1.5x leading gets a row
                    // tall enough; unset (0) keeps the typographic default (~1.2x).
                    double lineHeight = (ts != null && ts.getLineSpacing() > 0)
                            ? Math.max(fontSize, ts.getLineSpacing())
                            : TextLayoutHelper.getLineHeight(fontName, fontSize);
                    totalHeight += lines.size() * lineHeight;
                }
            } else if (para instanceof Image) {
                totalHeight += measureCellImageHeight((Image) para, innerWidth) + 2;
            } else {
                // Default: assume one line height for unknown content
                totalHeight += TextLayoutHelper.getLineHeight(DEFAULT_FONT, DEFAULT_FONT_SIZE);
            }
        }
        return totalHeight;
    }

    /**
     * Layouts the content inside a cell at the given position.
     */
    private void layoutCellContent(Cell cell, ContentStreamBuilder builder,
                                    ResourceBuilder resources,
                                    double x, double y, double width) {
        Paragraphs paras = cell.getParagraphs();
        if (paras == null || paras.size() == 0) {
            return;
        }

        double currentY = y;

        for (BaseParagraph para : paras) {
            if (para instanceof HtmlFragment) {
                HtmlFragment html = (HtmlFragment) para;
                para = htmlAsPlainText(html, stripHtmlTags(html.getHtmlText()));
            }
            if (para instanceof TextFragment) {
                TextFragment tf = (TextFragment) para;

                // When a fragment is built segment-by-segment (no setText), the
                // top-level getText() is empty but the segments carry the content.
                // Mirror layoutTextFragment so both construction styles render.
                String text = tf.getText();
                if ((text == null || text.isEmpty())
                        && tf.getSegments() != null && !tf.getSegments().isEmpty()) {
                    StringBuilder sb = new StringBuilder();
                    for (TextSegment seg : tf.getSegments()) {
                        if (seg.getText() != null) sb.append(seg.getText());
                    }
                    text = sb.toString();
                }
                if (text == null || text.isEmpty()) {
                    continue;
                }

                // Prefer the first segment's TextState when it carries font info;
                // the fragment-level state is often a barebones placeholder.
                TextState ts = tf.getTextState();
                if (!tf.getSegments().isEmpty() && tf.getSegments().get(0).getTextState() != null) {
                    TextState segTs = tf.getSegments().get(0).getTextState();
                    if (segTs.getFontName() != null || segTs.getFontSize() > 0
                            || segTs.getLineSpacing() > 0) {
                        ts = segTs;
                    }
                }
                String fontName = (ts != null && ts.getFontName() != null) ? ts.getFontName() : DEFAULT_FONT;
                // Bold/italic synthesis for non-embedded cell fonts (mirrors the flowing path).
                int cellStyle = ts != null ? ts.getFontStyle() : 0;
                boolean cellEmbedded = ts != null && ts.getFont() != null && ts.getFont().isEmbedded();
                if (cellStyle != 0 && !cellEmbedded) {
                    fontName = applyFontStyle(fontName, cellStyle);
                }
                double fontSize = (ts != null && ts.getFontSize() > 0) ? ts.getFontSize() : DEFAULT_FONT_SIZE;

                String fontResource = resources.addFont(fontName);
                builder.registerFont(fontName);

                // Normalize line breaks: a leftover \r would render as '?' in WinAnsi.
                if (text.indexOf('\r') >= 0) {
                    text = text.replace("\r\n", "\n").replace('\r', '\n');
                }

                List<String> lines = TextLayoutHelper.wrapText(text, fontName, fontSize, width);
                // Match the measured leading (see measureCellContent): honour an
                // explicit line spacing, else the typographic default.
                double lineHeight = (ts != null && ts.getLineSpacing() > 0)
                        ? Math.max(fontSize, ts.getLineSpacing())
                        : TextLayoutHelper.getLineHeight(fontName, fontSize);

                Color fgColor = (ts != null) ? ts.getForegroundColor() : null;

                for (String line : lines) {
                    double lineX = x;

                    // Handle cell alignment
                    HorizontalAlignment align = cell.getAlignment();
                    if (align == HorizontalAlignment.None) {
                        align = tf.getHorizontalAlignment();
                    }
                    if (align == HorizontalAlignment.Center) {
                        double lineWidth = TextLayoutHelper.measureTextWidth(line, fontName, fontSize);
                        lineX = x + (width - lineWidth) / 2.0;
                    } else if (align == HorizontalAlignment.Right) {
                        double lineWidth = TextLayoutHelper.measureTextWidth(line, fontName, fontSize);
                        lineX = x + width - lineWidth;
                    }

                    builder.beginText();
                    if (fgColor != null) {
                        emitColor(fgColor, builder, true);
                    }
                    builder.setFont(fontResource, fontSize);
                    builder.moveText(lineX, currentY - lineHeight);
                    builder.showText(line);
                    builder.endText();

                    currentY -= lineHeight;
                }
            } else if (para instanceof Image) {
                currentY -= drawCellImage((Image) para, builder, resources, x, currentY, width);
            }
        }
    }

    /**
     * Draws an image inside a table cell at the current cell cursor, scaled to fit
     * the cell width. Returns the vertical space consumed (image height + a small
     * gap) so the cell cursor advances past it.
     */
    /** The on-page height an image will occupy in a cell of the given inner width. */
    private double measureCellImageHeight(Image image, double maxWidth) {
        byte[] raw = readImageBytes(image);
        if (raw == null || raw.length == 0) {
            return TextLayoutHelper.getLineHeight(DEFAULT_FONT, DEFAULT_FONT_SIZE);
        }
        DecodedImage decoded = image.getSelectedFrame() >= 0
                ? decodeImageFrame(raw, image.getSelectedFrame())
                : decodeImageBytes(raw);
        if (decoded == null) {
            return TextLayoutHelper.getLineHeight(DEFAULT_FONT, DEFAULT_FONT_SIZE);
        }
        double w = image.getFixWidth() > 0 ? image.getFixWidth() : decoded.width;
        double h = image.getFixHeight() > 0 ? image.getFixHeight() : decoded.height;
        w *= image.getImageScale();
        h *= image.getImageScale();
        if (w > maxWidth && w > 0) {
            h *= maxWidth / w;
        }
        return h;
    }

    private double drawCellImage(Image image, ContentStreamBuilder builder,
                                 ResourceBuilder resources, double x, double topY, double maxWidth) {
        byte[] raw = readImageBytes(image);
        if (raw == null || raw.length == 0) {
            return 0;
        }
        DecodedImage decoded = image.getSelectedFrame() >= 0
                ? decodeImageFrame(raw, image.getSelectedFrame())
                : decodeImageBytes(raw);
        if (decoded == null) {
            return 0;
        }
        double w = image.getFixWidth() > 0 ? image.getFixWidth() : decoded.width;
        double h = image.getFixHeight() > 0 ? image.getFixHeight() : decoded.height;
        w *= image.getImageScale();
        h *= image.getImageScale();
        if (w > maxWidth && w > 0) {
            h *= maxWidth / w;
            w = maxWidth;
        }
        String resName = resources.addImage(image.toString() + "@" + System.identityHashCode(image),
                buildImageXObject(decoded));
        builder.saveState();
        builder.concatMatrix(w, 0, 0, h, x, topY - h);
        builder.drawXObject(resName);
        builder.restoreState();
        return h + 2;
    }

    /**
     * Draws a border around a cell rectangle. Each side is drawn individually
     * based on the BorderInfo's per-side GraphInfo settings.
     */
    private void drawCellBorder(ContentStreamBuilder builder, BorderInfo border,
                                 double x, double y, double width, double height) {
        builder.saveState();

        // Draw top border
        if (border.getTop() != null) {
            BorderInfo.GraphInfo gi = border.getTop();
            if (gi.getColor() != null) {
                emitColor(gi.getColor(), builder, false);
            }
            builder.setLineWidth(gi.getLineWidth());
            builder.rectangle(x, y - gi.getLineWidth() / 2, width, 0);
            builder.stroke();
        }

        // Draw bottom border
        if (border.getBottom() != null) {
            BorderInfo.GraphInfo gi = border.getBottom();
            if (gi.getColor() != null) {
                emitColor(gi.getColor(), builder, false);
            }
            builder.setLineWidth(gi.getLineWidth());
            builder.rectangle(x, y - height + gi.getLineWidth() / 2, width, 0);
            builder.stroke();
        }

        // Draw left border
        if (border.getLeft() != null) {
            BorderInfo.GraphInfo gi = border.getLeft();
            if (gi.getColor() != null) {
                emitColor(gi.getColor(), builder, false);
            }
            builder.setLineWidth(gi.getLineWidth());
            builder.rectangle(x + gi.getLineWidth() / 2, y - height, 0, height);
            builder.stroke();
        }

        // Draw right border
        if (border.getRight() != null) {
            BorderInfo.GraphInfo gi = border.getRight();
            if (gi.getColor() != null) {
                emitColor(gi.getColor(), builder, false);
            }
            builder.setLineWidth(gi.getLineWidth());
            builder.rectangle(x + width - gi.getLineWidth() / 2, y - height, 0, height);
            builder.stroke();
        }

        builder.restoreState();
    }

    /**
     * Emits a color setting operator to the content stream.
     *
     * @param color  the color
     * @param builder the content stream builder
     * @param isFill  true for fill color, false for stroke color
     */
    private void emitColor(Color color, ContentStreamBuilder builder, boolean isFill) {
        if (color == null) {
            return;
        }
        switch (color.getColorSpace()) {
            case RGB:
                if (isFill) {
                    builder.setRGBFillColor(color.getR(), color.getG(), color.getB());
                } else {
                    builder.setRGBStrokeColor(color.getR(), color.getG(), color.getB());
                }
                break;
            case GRAY:
                double[] comp = color.getComponents();
                if (isFill) {
                    builder.setGrayFillColor(comp[0]);
                } else {
                    builder.setGrayStrokeColor(comp[0]);
                }
                break;
            case CMYK:
                // Convert CMYK to RGB for simplicity in content stream
                if (isFill) {
                    builder.setRGBFillColor(color.getR(), color.getG(), color.getB());
                } else {
                    builder.setRGBStrokeColor(color.getR(), color.getG(), color.getB());
                }
                break;
            default:
                break;
        }
    }

    /**
     * Converts a PageInfo.MarginInfo to a MarginInfo.
     */
    private MarginInfo toMarginInfo(PageInfo.MarginInfo piMargin) {
        return new MarginInfo(
                piMargin.getLeft(),
                piMargin.getBottom(),
                piMargin.getRight(),
                piMargin.getTop()
        );
    }

    /**
     * Parses a space-separated column widths string into an array of doubles.
     *
     * @param columnWidths the column widths string (e.g. "100 200 150")
     * @return the parsed widths array, or empty array if null/empty
     */
    /**
     * Determines the number of columns of a table that has no explicit
     * ColumnWidths, by taking the widest row (summing each cell's colspan).
     *
     * @param table the table
     * @return the column count, or 0 if the table has no cells
     */
    private int countColumns(Table table) {
        int max = 0;
        for (Row row : table.getRows()) {
            int count = 0;
            for (Cell cell : row.getCells()) {
                count += Math.max(1, cell.getColSpan());
            }
            if (count > max) {
                max = count;
            }
        }
        return max;
    }

    private double[] parseColumnWidths(String columnWidths, double availableWidth) {
        if (columnWidths == null || columnWidths.trim().isEmpty()) {
            return new double[0];
        }
        String[] parts = columnWidths.trim().split("\\s+");
        double[] widths = new double[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                String part = parts[i];
                widths[i] = part.endsWith("%")
                        ? availableWidth * Double.parseDouble(part.substring(0, part.length() - 1)) / 100.0
                        : Double.parseDouble(part);
            } catch (NumberFormatException e) {
                LOG.warning("Invalid column width value: " + parts[i] + "; using 50");
                widths[i] = 50;
            }
        }
        return widths;
    }
}
