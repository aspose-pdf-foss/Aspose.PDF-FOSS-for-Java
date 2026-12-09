package org.aspose.pdf;

import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfFloat;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.engine.pdfobjects.PdfString;
import org.aspose.pdf.engine.pdfobjects.PdfObjectCloner;
import org.aspose.pdf.engine.layout.ContentStreamBuilder;
import org.aspose.pdf.engine.parser.ContentStreamParser;
import org.aspose.pdf.engine.parser.PDFParser;

import org.aspose.pdf.operators.BDC;
import org.aspose.pdf.operators.BMC;
import org.aspose.pdf.operators.EMC;
import org.aspose.pdf.annotations.Annotation;
import org.aspose.pdf.annotations.AnnotationCollection;
import org.aspose.pdf.text.TextAbsorber;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.aspose.pdf.text.TextFragmentCollection;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Logger;

/**
 * Represents a single PDF page (ISO 32000-1:2008, §7.7.3.3).
 * <p>
 * Wraps a page dictionary and provides access to page properties such as
 * media box, crop box, rotation, resources, and content streams.
 * Inheritable properties (/MediaBox, /CropBox, /Resources, /Rotate) are
 * resolved by walking up the /Parent chain as specified in §7.7.3.4.
 * </p>
 */
public class Page {

    private static final Logger LOG = Logger.getLogger(Page.class.getName());

    private final PdfDictionary pageDict;
    private final PDFParser parser;
    private Document owningDocument;
    private int number;
    private Paragraphs paragraphs;
    // Positioned text overlays laid out together with the flowing paragraphs during
    // new-document generation (see LayoutEngine.layout). Unlike addStamp(), which
    // writes the page content immediately and would be overwritten when the layout
    // engine rebuilds /Contents from the paragraphs, these are emitted inside that
    // same content build so positioned text (e.g. showTextAligned) survives.
    private java.util.List<TextStamp> layoutStamps;
    private PageInfo pageInfo;
    private HeaderFooter header;
    private HeaderFooter footer;
    private boolean headerFooterOverlayApplied;
    private boolean paragraphOverlayApplied;
    private TocInfo tocInfo;
    private java.util.List<Layer> _layers;
    private ArtifactCollection artifactsCache;
    private final List<TextFragment> syntheticTextFragments = new ArrayList<>();
    private final List<Runnable> syntheticTextRefreshers = new ArrayList<>();

    // Cached, mutable operator view of /Contents. Populated lazily on the first
    // call to getContents(); reused across subsequent calls so that mutations
    // (e.g. TextFragment.setText) persist without a re-parse. Set dirty when
    // the cache has been mutated and needs to be re-serialised into /Contents
    // before the next save.
    private OperatorCollection contentsCache;
    private boolean contentsDirty;
    // Set when getContents() had to degrade — i.e. a content stream (or one
    // segment of a /Contents array) could not be decoded/parsed and was
    // dropped so extraction can continue best-effort. A degraded cache does NOT
    // faithfully represent /Contents, so it must never be serialised back over
    // the original bytes (see flushContentsIfDirty / setDecodedData guards).
    private boolean contentsDegraded;
    private static final PdfName OPENPDF_STAMP_INFO = PdfName.of("OpenPdfStampInfo");
    private static final String OPENPDF_STAMP_BEGIN = "%OPENPDF_STAMP_BEGIN:";
    private static final String OPENPDF_STAMP_END = "%OPENPDF_STAMP_END:";

    /**
     * Creates a Page wrapper around the given page dictionary.
     *
     * @param pageDict the page dictionary (must have /Type /Page)
     * @param parser   the PDF parser for resolving indirect references, may be null
     * @throws IllegalArgumentException if pageDict is null
     */
    public Page(PdfDictionary pageDict, PDFParser parser) {
        if (pageDict == null) {
            throw new IllegalArgumentException("Page dictionary must not be null");
        }
        this.pageDict = pageDict;
        this.parser = parser;
        LOG.fine(() -> "Page created");
    }

    /** Returns the document that owns this page, or null if not attached. */
    public Document getOwningDocument() {
        return owningDocument;
    }

    /**
     * Returns the parser this page resolves indirect references through, or
     * null for a detached page. Engine use (e.g. the renderer reaching the
     * catalog's /OCProperties); not part of the public Aspose surface.
     *
     * @return the parser, or null
     */
    public PDFParser getParser() {
        return parser;
    }

    /** Sets the owning document. Called by {@link PageCollection} during add/insert. */
    void setOwningDocument(Document owningDocument) {
        this.owningDocument = owningDocument;
    }

    /**
     * Returns the media box for this page (ISO 32000, §7.7.3.3, Table 30).
     * This is a required inheritable property.
     *
     * @return the media box rectangle, or null if not found in the page tree
     */
    public Rectangle getMediaBox() {
        PdfBase value = getInheritable(PdfName.MEDIABOX);
        return toRectangle(value);
    }

    /**
     * Returns the crop box for this page. Defaults to the media box if absent (§14.11.2).
     *
     * @return the crop box rectangle
     */
    public Rectangle getCropBox() {
        PdfBase value = getInheritable(PdfName.CROPBOX);
        if (value != null) {
            Rectangle r = toRectangle(value);
            if (r != null) return r;
        }
        return getMediaBox();
    }

    /**
     * Returns the art box. Defaults to the crop box if absent.
     *
     * @return the art box rectangle
     */
    public Rectangle getArtBox() {
        PdfBase value = resolveRef(pageDict.get(PdfName.ARTBOX));
        if (value instanceof PdfArray) {
            return Rectangle.fromPdfArray((PdfArray) value);
        }
        return getCropBox();
    }

    /**
     * Returns the bleed box. Defaults to the crop box if absent.
     *
     * @return the bleed box rectangle
     */
    public Rectangle getBleedBox() {
        PdfBase value = resolveRef(pageDict.get(PdfName.BLEEDBOX));
        if (value instanceof PdfArray) {
            return Rectangle.fromPdfArray((PdfArray) value);
        }
        return getCropBox();
    }

    /**
     * Returns the trim box. Defaults to the crop box if absent.
     *
     * @return the trim box rectangle
     */
    public Rectangle getTrimBox() {
        PdfBase value = resolveRef(pageDict.get(PdfName.TRIMBOX));
        if (value instanceof PdfArray) {
            return Rectangle.fromPdfArray((PdfArray) value);
        }
        return getCropBox();
    }

    /**
     * Returns the effective rectangle for this page (same as getCropBox).
     *
     * @return the page rectangle
     */
    public Rectangle getRect() {
        return getCropBox();
    }

    /**
     * Returns the minimal bounding box of inked content on this page in user
     * space, scanning the content stream for path operators ({@code re},
     * {@code m}, {@code l}, {@code c}), text-positioning operators
     * ({@code Tm}, {@code Td}, {@code T*}) and XObject invocations ({@code Do}).
     * The bbox is built by transforming each emitted point through the current
     * CTM (tracked across {@code q}/{@code Q}/{@code cm}) and the current text
     * matrix (for text-show operators).
     *
     * <p>This is a heuristic — it counts the start of each text run and the
     * placement origin of each XObject (rather than computing exact glyph
     * extents or recursively expanding XForm contents) — but it is sufficient
     * for cropping/fitting decisions where a tight-on-the-strokes bbox is not
     * required. When the content stream contains no drawing operators (or
     * cannot be parsed) the method falls back to the {@linkplain #getCropBox()
     * crop box}.</p>
     *
     * @return the content bounding box; never null
     */
    public Rectangle calculateContentBBox() {
        Rectangle fallback = getCropBox();
        try {
            OperatorCollection ops = getContents();
            if (ops == null || ops.size() == 0) return fallback;
            ContentBBoxCalculator calc = new ContentBBoxCalculator();
            for (int i = 1; i <= ops.size(); i++) {
                calc.visit(ops.get(i));
            }
            Rectangle computed = calc.toRectangle();
            if (computed != null) return computed;
        } catch (IOException e) {
            LOG.fine(() -> "calculateContentBBox: content stream parse failed: " + e.getMessage());
        }
        return fallback;
    }

    /**
     * Stateful walker that maintains the CTM/text-matrix stacks and accumulates
     * a bbox in user space. Package-private so unit tests can reach it.
     */
    static final class ContentBBoxCalculator {
        // CTM stack — pushed on q, popped on Q. Top is the active CTM.
        private final java.util.ArrayDeque<Matrix> ctmStack = new java.util.ArrayDeque<>();
        // Text matrix; only valid between BT and ET. Reset on BT.
        private Matrix textMatrix = Matrix.IDENTITY;
        private boolean inText = false;
        // Current path origin (from m/Re); subpath start tracked for closepath.
        private double curX = 0, curY = 0;
        // Accumulated bbox in user space.
        private double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY;
        private double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        private boolean hasContent = false;

        ContentBBoxCalculator() {
            ctmStack.push(Matrix.IDENTITY);
        }

        void visit(Operator op) {
            if (op instanceof org.aspose.pdf.operators.GSave) {
                ctmStack.push(ctmStack.peek());
            } else if (op instanceof org.aspose.pdf.operators.GRestore) {
                if (ctmStack.size() > 1) ctmStack.pop();
            } else if (op instanceof org.aspose.pdf.operators.ConcatenateMatrix) {
                Matrix m = ((org.aspose.pdf.operators.ConcatenateMatrix) op).getMatrix();
                ctmStack.push(m.multiply(ctmStack.pop()));
            } else if (op instanceof org.aspose.pdf.operators.Re) {
                org.aspose.pdf.operators.Re re = (org.aspose.pdf.operators.Re) op;
                includeUserPoint(re.getX(), re.getY());
                includeUserPoint(re.getX() + re.getWidth(), re.getY() + re.getHeight());
                curX = re.getX();
                curY = re.getY();
            } else if (op instanceof org.aspose.pdf.operators.MoveTo) {
                org.aspose.pdf.operators.MoveTo m = (org.aspose.pdf.operators.MoveTo) op;
                curX = m.getX();
                curY = m.getY();
                includeUserPoint(curX, curY);
            } else if (op instanceof org.aspose.pdf.operators.LineTo) {
                org.aspose.pdf.operators.LineTo l = (org.aspose.pdf.operators.LineTo) op;
                curX = l.getX();
                curY = l.getY();
                includeUserPoint(curX, curY);
            } else if (op instanceof org.aspose.pdf.operators.CurveTo) {
                org.aspose.pdf.operators.CurveTo c = (org.aspose.pdf.operators.CurveTo) op;
                // Include all three control points (loose-but-safe envelope)
                includeUserPoint(c.getX1(), c.getY1());
                includeUserPoint(c.getX2(), c.getY2());
                includeUserPoint(c.getX3(), c.getY3());
                curX = c.getX3();
                curY = c.getY3();
            } else if (op instanceof org.aspose.pdf.operators.BT) {
                inText = true;
                textMatrix = Matrix.IDENTITY;
            } else if (op instanceof org.aspose.pdf.operators.ET) {
                inText = false;
            } else if (op instanceof org.aspose.pdf.operators.SetTextMatrix) {
                textMatrix = ((org.aspose.pdf.operators.SetTextMatrix) op).getMatrix();
                emitTextOriginPoint();
            } else if (op instanceof org.aspose.pdf.operators.MoveTextPosition) {
                org.aspose.pdf.operators.MoveTextPosition m =
                        (org.aspose.pdf.operators.MoveTextPosition) op;
                textMatrix = new Matrix(1, 0, 0, 1, m.getX(), m.getY()).multiply(textMatrix);
                emitTextOriginPoint();
            } else if ("Tj".equals(op.getName())
                    || "TJ".equals(op.getName())
                    || "'".equals(op.getName())
                    || "\"".equals(op.getName())) {
                emitTextOriginPoint();
            } else if (op instanceof org.aspose.pdf.operators.Do) {
                // Place the XObject's origin point (loose: assumes Do at current CTM origin)
                includeUserPoint(0, 0);
            }
        }

        private void emitTextOriginPoint() {
            if (!inText) return;
            // Text shows at user-space point (textMatrix.transform(0,0)) then CTM.
            double[] tp = textMatrix.transformPoint(0, 0);
            includeUserPoint(tp[0], tp[1]);
        }

        private void includeUserPoint(double xUser, double yUser) {
            double[] dev = ctmStack.peek().transformPoint(xUser, yUser);
            if (dev[0] < minX) minX = dev[0];
            if (dev[1] < minY) minY = dev[1];
            if (dev[0] > maxX) maxX = dev[0];
            if (dev[1] > maxY) maxY = dev[1];
            hasContent = true;
        }

        Rectangle toRectangle() {
            if (!hasContent) return null;
            return new Rectangle(minX, minY, maxX, maxY);
        }
    }

    /**
     * Returns the page rectangle, optionally considering rotation.
     *
     * @param considerRotation if {@code true}, the returned rectangle accounts for page rotation
     * @return the page rectangle
     */
    public Rectangle getPageRect(boolean considerRotation) {
        Rectangle rect = getCropBox();
        if (rect == null) {
            rect = getMediaBox();
        }
        if (considerRotation && rect != null) {
            int rotation = ((getRotate() % 360) + 360) % 360;
            if (rotation == 90 || rotation == 270) {
                return new Rectangle(rect.getLLX(), rect.getLLY(), rect.getLLX() + rect.getHeight(), rect.getLLY() + rect.getWidth());
            }
        }
        return rect;
    }

    /**
     * Returns the page rotation in degrees (0, 90, 180, or 270).
     * This is an inheritable property, defaulting to 0.
     *
     * @return the rotation angle
     */
    public int getRotate() {
        PdfBase value = getInheritable(PdfName.ROTATE);
        if (value instanceof org.aspose.pdf.engine.pdfobjects.PdfInteger) {
            return ((org.aspose.pdf.engine.pdfobjects.PdfInteger) value).intValue();
        }
        return 0;
    }

    /**
     * Returns the page rotation matrix.
     * <p>
     * The matrix maps default page coordinates into the rotated page space.
     * It is primarily used by legacy text/annotation workflows that need to
     * convert fragment rectangles back to page-related coordinates.
     * </p>
     *
     * @return the rotation matrix
     */
    public Matrix getRotationMatrix() {
        Rectangle rect = getRect();
        double width = rect != null ? rect.getWidth() : 0;
        double height = rect != null ? rect.getHeight() : 0;
        int rotation = ((getRotate() % 360) + 360) % 360;
        switch (rotation) {
            case 90:
                return new Matrix(0, 1, -1, 0, height, 0);
            case 180:
                return new Matrix(-1, 0, 0, -1, width, height);
            case 270:
                return new Matrix(0, -1, 1, 0, 0, width);
            default:
                return Matrix.IDENTITY;
        }
    }

    /**
     * Returns the page resources. This is an inheritable property.
     *
     * @return the Resources object, or null if not found
     */
    public Resources getResources() {
        PdfBase value = getInheritable(PdfName.RESOURCES);
        if (value instanceof PdfDictionary) {
            return new Resources((PdfDictionary) value);
        }
        // Lazy-create resources dictionary for new pages
        PdfDictionary resDict = new PdfDictionary();
        pageDict.set(PdfName.RESOURCES, resDict);
        return new Resources(resDict);
    }

    /**
     * Returns the raw page content stream PDF object, or null if absent.
     * <p>
     * If the cached operator collection has been mutated since the last flush,
     * serialises it back into {@code /Contents} first so the returned COS
     * reflects the current in-memory state.
     * </p>
     *
     * @return the raw content stream (PdfStream or PdfArray), or null
     */
    public PdfBase getRawContents() {
        if (contentsDirty) {
            try {
                flushContentsIfDirty();
            } catch (IOException e) {
                LOG.warning(() -> "Failed to flush cached contents: " + e.getMessage());
            }
        }
        return resolveRef(pageDict.get(PdfName.CONTENTS));
    }

    /**
     * Returns the parsed content stream operators (like Aspose's page.Contents).
     * <p>
     * The first call parses {@code /Contents} and caches the resulting
     * {@link OperatorCollection}. Subsequent calls return the same cached
     * instance so callers observe each other's mutations, and so changes made
     * via {@link TextFragment#setText(String)} (or any direct mutation through
     * the returned collection) persist until the cache is flushed by a save.
     * </p>
     *
     * @return the OperatorCollection, empty if no content stream
     * @throws IOException if parsing the content stream fails
     */
    public OperatorCollection getContents() throws IOException {
        if (contentsCache != null) {
            return contentsCache;
        }
        PdfBase raw = resolveRef(pageDict.get(PdfName.CONTENTS));
        OperatorCollection parsed;
        contentsDegraded = false;
        if (raw instanceof PdfStream) {
            // Guarded degradation (Sprint 63 B.6): a stream whose filter chain
            // cannot be decoded (corrupt FlateDecode/ASCII85 data) must not
            // abort the whole page — extraction continues with empty content.
            try {
                parsed = ContentStreamParser.parseToCollection((PdfStream) raw);
            } catch (IOException e) {
                LOG.warning(() -> "getContents: undecodable content stream, "
                        + "degrading to empty: " + e.getMessage());
                contentsDegraded = true;
                parsed = new OperatorCollection();
            }
        } else if (raw instanceof PdfArray) {
            PdfArray arr = (PdfArray) raw;
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            for (int i = 0; i < arr.size(); i++) {
                PdfBase item = resolveRef(arr.get(i));
                if (item instanceof PdfStream) {
                    // Skip individual undecodable segments rather than failing
                    // the entire page; the surviving segments still parse.
                    try {
                        byte[] data = ((PdfStream) item).getDecodedData();
                        baos.write(data);
                        baos.write('\n');
                    } catch (IOException e) {
                        final int idx = i;
                        LOG.warning(() -> "getContents: skipping undecodable "
                                + "/Contents segment " + idx + ": " + e.getMessage());
                        contentsDegraded = true;
                    }
                }
            }
            parsed = ContentStreamParser.parseToCollection(baos.toByteArray());
        } else {
            parsed = new OperatorCollection();
        }
        contentsCache = parsed;
        contentsDirty = false;
        // Wire public 1-based edits (add/insert/delete/set) made through the
        // returned collection back to the page's dirty flag, so programmatic
        // content-stream edits are flushed to /Contents on Document.save().
        // Engine-side 0-based helpers (setAt/removeAt/addAt) deliberately do NOT
        // fire this, so internal serialization/normalization can't spuriously
        // re-dirty a page mid-save (which would corrupt signature ByteRange).
        parsed.setMutationListener(this::markContentsDirty);
        return contentsCache;
    }

    /**
     * Marks the cached operator collection as dirty, so that the next
     * {@link #flushContentsIfDirty()} (invoked by {@code Document.save}) will
     * serialise the current cache back into {@code /Contents}.
     */
    public void markContentsDirty() {
        this.contentsDirty = true;
    }

    /** @return whether this page's cached content operators have unsaved edits. */
    public boolean isContentsDirty() {
        return contentsDirty && contentsCache != null;
    }

    /**
     * If the cache is dirty, serialises it into the page's {@code /Contents}
     * stream. Preserves the indirect reference of any existing content stream
     * so incremental save can detect the change via object identity.
     *
     * @throws IOException if serialisation fails
     */
    /**
     * Propagates the page-level {@link PageInfo} dimensions back to the
     * page's {@code /MediaBox} if the user has changed them through
     * {@link #getPageInfo()}{@code .setWidth(...)} / {@code setHeight(...)} /
     * {@code setIsLandscape(...)}.
     * <p>
     * Without this sync the in-memory PageInfo object is updated but the saved
     * page MediaBox keeps the original dimensions — so callers that build a
     * page with {@code page.getPageInfo().setWidth(600)} would see no effect
     * after save+reload (PDFNEWNET-37215, PDFNEWNET-37323).
     * </p>
     */
    public void flushPageInfoIfNeeded() {
        if (pageInfo == null) {
            return;
        }
        double w = pageInfo.getWidth();
        double h = pageInfo.getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        Rectangle current = getMediaBox();
        if (current == null) {
            setMediaBox(new Rectangle(0, 0, w, h));
            return;
        }
        // Propagate the PageInfo dimensions only when they genuinely differ, and
        // PRESERVE the existing MediaBox origin (LLX/LLY). Forcing the origin to 0
        // here corrupted every page that legitimately carries a non-zero-origin
        // MediaBox (PDFNET-52441).
        if (Math.abs(current.getWidth() - w) > 0.001
                || Math.abs(current.getHeight() - h) > 0.001) {
            double llx = current.getLLX();
            double lly = current.getLLY();
            setMediaBox(new Rectangle(llx, lly, llx + w, lly + h));
        }
    }

    public void flushContentsIfDirty() throws IOException {
        if (!contentsDirty || contentsCache == null) return;
        // Safety net (Sprint 63 B.6): never serialise a degraded cache back over
        // the original /Contents — the cache dropped undecodable streams and
        // would silently destroy the raw bytes. Leave /Contents untouched.
        if (contentsDegraded) {
            LOG.warning("flushContentsIfDirty: refusing to overwrite /Contents "
                    + "with a degraded operator cache; original bytes preserved");
            contentsDirty = false;
            return;
        }
        // Byte-level serialization (Sprint 30): op.toString() routes operands through
        // US-ASCII and would corrupt any PdfString carrying bytes >= 0x80 (CID/Identity-H
        // glyph codes, non-Latin literals). writeTo preserves the exact bytes.
        java.io.ByteArrayOutputStream contentBytes = new java.io.ByteArrayOutputStream();
        for (Operator op : contentsCache) {
            op.writeTo(contentBytes);
            contentBytes.write('\n');
        }
        byte[] data = contentBytes.toByteArray();

        PdfBase raw = resolveRef(pageDict.get(PdfName.CONTENTS));
        if (raw instanceof PdfStream) {
            // Mutate the existing stream in place so its indirect reference is
            // preserved — incremental save tracks modifications via object key
            // and would otherwise miss a wholesale replacement.
            //
            // setDecodedData() invalidates the cached encoded bytes; the writer's
            // prepareEncodedData() will re-encode through the existing /Filter
            // chain (typically FlateDecode). Stripping the filter would emit
            // the modified content stream uncompressed, inflating the saved
            // PDF by ≈25% on text-heavy fixtures (BUG-046).
            PdfStream existing = (PdfStream) raw;
            existing.setDecodedData(data);
        } else if (raw instanceof PdfArray) {
            // /Contents was a sequence of streams. Collapse the rewritten
            // operator-collection bytes into the first stream and clear the
            // remaining ones so re-parsing returns the same operator order.
            PdfArray arr = (PdfArray) raw;
            PdfStream first = null;
            for (int i = 0; i < arr.size(); i++) {
                PdfBase item = resolveRef(arr.get(i));
                if (item instanceof PdfStream) {
                    if (first == null) {
                        first = (PdfStream) item;
                        first.setDecodedData(data);
                    } else {
                        // Empty out tail streams; their /Filter (if any) re-encodes
                        // an empty payload to a few bytes — far cheaper than
                        // duplicating the rewritten content N times.
                        ((PdfStream) item).setDecodedData(new byte[0]);
                    }
                }
            }
            if (first == null) {
                PdfStream stream = new PdfStream();
                stream.setDecodedData(data);
                pageDict.set(PdfName.CONTENTS, stream);
            }
        } else {
            PdfStream stream = new PdfStream();
            stream.setDecodedData(data);
            pageDict.set(PdfName.CONTENTS, stream);
        }
        contentsDirty = false;
    }

    /**
     * Clears the cached operator collection, forcing the next
     * {@link #getContents()} call to re-parse from {@code /Contents}.
     * Intended for {@link Document#close()} to release memory.
     */
    public void clearContentsCache() {
        this.contentsCache = null;
        this.contentsDirty = false;
        this.contentsDegraded = false;
    }

    /** Releases parsed page content after preserving pending operator changes.
     * @throws IllegalStateException if pending edits cannot safely be preserved
     * @throws java.io.UncheckedIOException if flushing pending content fails
     */
    public void freeMemory() {
        if (contentsCache != null && contentsCache.hasSuppressedChanges()) {
            throw new IllegalStateException("Resume pending operator updates before releasing page content");
        }
        if (contentsDirty && contentsDegraded) {
            throw new IllegalStateException("Cannot release a modified page with an incompletely decoded content stream");
        }
        try {
            flushContentsIfDirty();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException("Cannot preserve page content before releasing it", e);
        }
        clearContentsCache();
        LOG.fine("Released parsed page content");
    }

    /**
     * Registers synthetic in-memory text fragments associated with this page.
     * These fragments are visible to extractors on the current page instance
     * without requiring a reparse of persisted page content.
     *
     * @param fragments the fragments to add
     */
    public void addSyntheticTextFragments(List<TextFragment> fragments) {
        if (fragments == null || fragments.isEmpty()) {
            return;
        }
        syntheticTextFragments.addAll(fragments);
    }

    /**
     * Returns synthetic in-memory text fragments associated with this page.
     *
     * @return an immutable view of synthetic text fragments
     */
    public List<TextFragment> getSyntheticTextFragments() {
        return Collections.unmodifiableList(syntheticTextFragments);
    }

    /**
     * Registers a final layout update for pending synthetic text.
     *
     * @param refresh update to run before pending text is written
     */
    public void addSyntheticTextRefresher(Runnable refresh) {
        if (refresh != null) {
            syntheticTextRefreshers.add(refresh);
        }
    }

    /**
     * Replaces a pending group of synthetic lines while preserving their order.
     *
     * @param previous lines previously registered on this page
     * @param replacement newly laid out lines
     */
    public void replaceSyntheticTextFragments(List<TextFragment> previous, List<TextFragment> replacement) {
        int index = previous.isEmpty() ? -1 : syntheticTextFragments.indexOf(previous.get(0));
        if (index < 0) {
            return;
        }
        syntheticTextFragments.removeAll(previous);
        syntheticTextFragments.addAll(index, replacement);
    }

    /** Writes pending replacement lines once before the page is saved. */
    boolean flushSyntheticTextFragments() {
        if (syntheticTextFragments.isEmpty()) return false;
        for (Runnable refresh : syntheticTextRefreshers) {
            refresh.run();
        }
        syntheticTextRefreshers.clear();
        org.aspose.pdf.text.TextBuilder builder = new org.aspose.pdf.text.TextBuilder(this);
        while (!syntheticTextFragments.isEmpty()) {
            TextFragment fragment = syntheticTextFragments.get(0);
            // Replacement layout positions are lower edges; the synthetic
            // unembedded/Type0 fonts use the extraction fallback descent of
            // 0.2 em. Place the PDF text baseline accordingly (§9.4.4).
            org.aspose.pdf.text.Position p = fragment.getPosition();
            org.aspose.pdf.text.TextState state = fragment.getTextState();
            double size = state != null && state.getFontSize() > 0 ? state.getFontSize() : 12;
            double rise = state != null ? state.getTextRise() : 0;
            if (p != null) fragment.setPosition(new org.aspose.pdf.text.Position(
                    p.getXIndent(), p.getYIndent() + size * 0.2 - rise));
            builder.appendTextAtBaseline(fragment);
            syntheticTextFragments.remove(0);
        }
        return true;
    }

    /**
     * Returns the typed annotation collection for this page.
     * Creates an empty collection if no /Annots array exists.
     *
     * @return the annotation collection
     */
    public AnnotationCollection getAnnotations() {
        PdfBase value = resolveRef(pageDict.get(PdfName.ANNOTS));
        PdfArray annotsArray;
        if (value instanceof PdfArray) {
            annotsArray = (PdfArray) value;
        } else {
            annotsArray = new PdfArray();
            pageDict.set(PdfName.ANNOTS, annotsArray);
        }
        return new AnnotationCollection(annotsArray, this, parser);
    }

    /**
     * Returns the underlying PDF dictionary for this page.
     *
     * @return the raw page dictionary
     */
    public PdfDictionary getPdfDictionary() {
        return pageDict;
    }

    /**
     * Returns the page background colour as set by {@link #setBackground(Color)},
     * or {@code null} if no explicit background has been applied.
     */
    public Color getBackground() {
        return this.backgroundColor;
    }

    /**
     * Sets a solid background colour for this page. The implementation
     * prepends a marked-content section ({@code /Background BMC q rg <bbox> re f Q EMC})
     * to the page's content stream so PDF viewers paint the rectangle behind
     * all other content. Setting the background to {@link Color#WHITE} (or
     * {@code null}) removes any previously-set background.
     * Mirrors C# {@code Page.Background}.
     *
     * @param color the background colour, or null/white to remove
     */
    public void setBackground(Color color) {
        try {
            removeBackgroundContent();
            if (color == null || colorIsWhite(color)) {
                this.backgroundColor = null;
                return;
            }
            this.backgroundColor = color;
            prependBackgroundContent(color);
        } catch (java.io.IOException e) {
            // Defensive: log and continue — page contents stay as-is.
            java.util.logging.Logger.getLogger(Page.class.getName())
                    .warning("setBackground failed: " + e.getMessage());
        }
    }

    /** Stored background colour applied via {@link #setBackground(Color)}. */
    private Color backgroundColor;

    private static boolean colorIsWhite(Color c) {
        double[] d = c.getComponents();
        for (double v : d) if (v < 0.999) return false;
        return d.length > 0;
    }

    /**
     * Walks the page's existing content stream and removes any prior
     * marked-content {@code /Background BMC ... EMC} block this method
     * inserted previously. Idempotent.
     */
    private void removeBackgroundContent() throws java.io.IOException {
        org.aspose.pdf.engine.pdfobjects.PdfBase contents = pageDict.get("Contents");
        if (contents instanceof org.aspose.pdf.engine.pdfobjects.PdfObjectReference) {
            contents = ((org.aspose.pdf.engine.pdfobjects.PdfObjectReference) contents).dereference();
        }
        if (contents instanceof org.aspose.pdf.engine.pdfobjects.PdfStream) {
            stripBackgroundFromStream((org.aspose.pdf.engine.pdfobjects.PdfStream) contents);
        } else if (contents instanceof org.aspose.pdf.engine.pdfobjects.PdfArray) {
            org.aspose.pdf.engine.pdfobjects.PdfArray arr =
                    (org.aspose.pdf.engine.pdfobjects.PdfArray) contents;
            for (int i = 0; i < arr.size(); i++) {
                org.aspose.pdf.engine.pdfobjects.PdfBase item = arr.get(i);
                if (item instanceof org.aspose.pdf.engine.pdfobjects.PdfObjectReference) {
                    item = ((org.aspose.pdf.engine.pdfobjects.PdfObjectReference) item).dereference();
                }
                if (item instanceof org.aspose.pdf.engine.pdfobjects.PdfStream) {
                    stripBackgroundFromStream((org.aspose.pdf.engine.pdfobjects.PdfStream) item);
                }
            }
        }
    }

    private static void stripBackgroundFromStream(org.aspose.pdf.engine.pdfobjects.PdfStream stream)
            throws java.io.IOException {
        byte[] data = stream.getDecodedData();
        if (data == null || data.length == 0) return;
        String text = new String(data, java.nio.charset.StandardCharsets.ISO_8859_1);
        int start = text.indexOf("/Background BMC");
        if (start < 0) return;
        int end = text.indexOf("EMC", start);
        if (end < 0) return;
        end += 3; // include EMC
        // Trim trailing newline if present
        while (end < text.length() && (text.charAt(end) == '\n' || text.charAt(end) == '\r')) {
            end++;
        }
        String trimmed = text.substring(0, start) + text.substring(end);
        stream.setDecodedData(trimmed.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
    }

    /**
     * Inserts a marked-content background section at the START of the page's
     * content stream (so it paints behind every other content operator).
     */
    private void prependBackgroundContent(Color color) throws java.io.IOException {
        Rectangle box = getRect();
        if (box == null) return;
        double x = box.getLLX(), y = box.getLLY();
        double w = box.getURX() - box.getLLX();
        double h = box.getURY() - box.getLLY();
        double[] rgb = color.getComponents();
        double r = rgb.length > 0 ? rgb[0] : 0;
        double g = rgb.length > 1 ? rgb[1] : r;
        double b = rgb.length > 2 ? rgb[2] : r;

        StringBuilder sb = new StringBuilder(96);
        sb.append("/Background BMC\n");
        sb.append("q\n");
        sb.append(formatNumber(r)).append(' ').append(formatNumber(g)).append(' ')
                .append(formatNumber(b)).append(" rg\n");
        sb.append(formatNumber(x)).append(' ').append(formatNumber(y)).append(' ')
                .append(formatNumber(w)).append(' ').append(formatNumber(h)).append(" re\n");
        sb.append("f\n");
        sb.append("Q\n");
        sb.append("EMC\n");
        byte[] header = sb.toString().getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);

        // Prepend to the first content stream (creating one if /Contents was
        // absent or non-stream).
        org.aspose.pdf.engine.pdfobjects.PdfBase contents = pageDict.get("Contents");
        if (contents instanceof org.aspose.pdf.engine.pdfobjects.PdfObjectReference) {
            contents = ((org.aspose.pdf.engine.pdfobjects.PdfObjectReference) contents).dereference();
        }
        org.aspose.pdf.engine.pdfobjects.PdfStream firstStream = null;
        if (contents instanceof org.aspose.pdf.engine.pdfobjects.PdfStream) {
            firstStream = (org.aspose.pdf.engine.pdfobjects.PdfStream) contents;
        } else if (contents instanceof org.aspose.pdf.engine.pdfobjects.PdfArray) {
            org.aspose.pdf.engine.pdfobjects.PdfArray arr =
                    (org.aspose.pdf.engine.pdfobjects.PdfArray) contents;
            for (int i = 0; i < arr.size(); i++) {
                org.aspose.pdf.engine.pdfobjects.PdfBase item = arr.get(i);
                if (item instanceof org.aspose.pdf.engine.pdfobjects.PdfObjectReference) {
                    item = ((org.aspose.pdf.engine.pdfobjects.PdfObjectReference) item).dereference();
                }
                if (item instanceof org.aspose.pdf.engine.pdfobjects.PdfStream) {
                    firstStream = (org.aspose.pdf.engine.pdfobjects.PdfStream) item;
                    break;
                }
            }
        }
        if (firstStream == null) {
            firstStream = new org.aspose.pdf.engine.pdfobjects.PdfStream();
            pageDict.set(PdfName.of("Contents"), firstStream);
        }
        byte[] existing = firstStream.getDecodedData();
        byte[] combined = new byte[header.length + existing.length];
        System.arraycopy(header, 0, combined, 0, header.length);
        System.arraycopy(existing, 0, combined, header.length, existing.length);
        firstStream.setDecodedData(combined);
        // Invalidate any cached operator list so a follow-up getContents()
        // re-parses including the new background.
        clearContentsCache();
    }

    private static String formatNumber(double v) {
        if (v == (long) v) return Long.toString((long) v);
        String s = String.format(java.util.Locale.ROOT, "%.4f", v);
        if (s.contains(".")) {
            s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return s;
    }

    /**
     * Returns the 1-based page number (set by PageCollection).
     *
     * @return the page number
     */
    public int getNumber() {
        // Page index is recorded by PageCollection during ensureFlattened();
        // mutations like insert/delete/clear invalidate that cache without
        // updating the per-Page field. Re-trigger the flatten lookup so that
        // Page.getNumber() always reflects the current document order — this
        // is what callers expect when they do `pages.insert(p.getNumber() + 1)`
        // (PDFNEWNET-47713).
        if (owningDocument != null) {
            try {
                owningDocument.getPages().refreshNumber(this);
            } catch (Exception ignored) {
                // Fall back to the stored number on any failure.
            }
        }
        return number;
    }

    /**
     * Sets the 1-based page number. Called by PageCollection during flattening.
     *
     * @param number the page number (1-based)
     */
    public void setNumber(int number) {
        this.number = number;
    }

    /**
     * Sets the media box for this page (ISO 32000, §7.7.3.3, Table 30).
     *
     * @param rect the media box rectangle
     * @throws IllegalArgumentException if rect is null
     */
    public void setMediaBox(Rectangle rect) {
        if (rect == null) {
            throw new IllegalArgumentException("Rectangle must not be null");
        }
        pageDict.set(PdfName.MEDIABOX, rect.toPdfArray());
        // Keep a materialised PageInfo in sync so a later flushPageInfoIfNeeded()
        // (triggered by save/insert/flatten) does not overwrite this explicitly
        // set box with stale PageInfo dimensions (PDFNET-52441).
        if (pageInfo != null) {
            pageInfo.setWidth(rect.getWidth());
            pageInfo.setHeight(rect.getHeight());
        }
    }

    /**
     * Sets the crop box for this page (ISO 32000, §14.11.2).
     *
     * @param rect the crop box rectangle
     * @throws IllegalArgumentException if rect is null
     */
    public void setCropBox(Rectangle rect) {
        if (rect == null) {
            throw new IllegalArgumentException("Rectangle must not be null");
        }
        pageDict.set(PdfName.CROPBOX, rect.toPdfArray());
    }

    /**
     * Sets the art box for this page.
     *
     * @param rect the art box rectangle
     * @throws IllegalArgumentException if rect is null
     */
    public void setArtBox(Rectangle rect) {
        if (rect == null) {
            throw new IllegalArgumentException("Rectangle must not be null");
        }
        pageDict.set(PdfName.ARTBOX, rect.toPdfArray());
    }

    /**
     * Sets the bleed box for this page.
     *
     * @param rect the bleed box rectangle
     * @throws IllegalArgumentException if rect is null
     */
    public void setBleedBox(Rectangle rect) {
        if (rect == null) {
            throw new IllegalArgumentException("Rectangle must not be null");
        }
        pageDict.set(PdfName.BLEEDBOX, rect.toPdfArray());
    }

    /**
     * Sets the trim box for this page.
     *
     * @param rect the trim box rectangle
     * @throws IllegalArgumentException if rect is null
     */
    public void setTrimBox(Rectangle rect) {
        if (rect == null) {
            throw new IllegalArgumentException("Rectangle must not be null");
        }
        pageDict.set(PdfName.TRIMBOX, rect.toPdfArray());
    }

    /**
     * Sets the page rotation in degrees.
     * Must be a multiple of 90 (ISO 32000-1:2008, §7.7.3.3, Table 30).
     *
     * @param degrees the rotation angle (0, 90, 180, or 270)
     * @throws IllegalArgumentException if degrees is not 0, 90, 180, or 270
     */
    public void setRotation(int degrees) {
        if (degrees != 0 && degrees != 90 && degrees != 180 && degrees != 270) {
            throw new IllegalArgumentException("Rotation must be 0, 90, 180, or 270, got: " + degrees);
        }
        pageDict.set(PdfName.ROTATE, org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(degrees));
    }

    /**
     * Sets the page rotation using the {@link Rotation} enum.
     * Updates the /Rotate entry in the page dictionary (ISO 32000-1:2008, §7.7.3.3, Table 30).
     *
     * @param rotation the rotation enum value; {@code null} is treated as {@link Rotation#None}
     */
    public void setRotate(Rotation rotation) {
        if (rotation == null) rotation = Rotation.None;
        setRotation(rotation.getDegrees());
    }

    /**
     * Accepts a text absorber to extract text from this page.
     * <p>
     * Works with both {@link TextAbsorber} and its subclass
     * {@link org.aspose.pdf.text.TextFragmentAbsorber} via polymorphism.
     * </p>
     *
     * @param absorber the text absorber
     * @throws IOException if text extraction fails
     */
    public void accept(TextAbsorber absorber) throws IOException {
        if (absorber == null) {
            throw new IllegalArgumentException("Absorber must not be null");
        }
        absorber.visit(this);
    }

    /** Visits the page annotations with a type selector.
     * @param selector the annotation selector
     */
    public void accept(AnnotationSelector selector) {
        if (selector == null) throw new IllegalArgumentException("Selector must not be null");
        for (org.aspose.pdf.annotations.Annotation annotation : getAnnotations()) {
            selector.visit(annotation);
        }
    }

    /**
     * Accepts an image placement absorber to find images on this page.
     *
     * @param absorber the image placement absorber
     * @throws IOException if content stream processing fails
     */
    public void accept(ImagePlacementAbsorber absorber) throws IOException {
        if (absorber == null) {
            throw new IllegalArgumentException("Absorber must not be null");
        }
        absorber.visit(this);
    }

    /**
     * Returns the list of layers (Optional Content Groups) on this page
     * (ISO 32000-1:2008, §8.11).
     * <p>
     * On first access the layers are read from the page itself:
     * </p>
     * <ul>
     *   <li>every {@code /Resources /Properties} entry whose value is an
     *       {@code OCG} (or {@code OCMD}) dictionary becomes one layer whose
     *       id is the property name (e.g. {@code oc1}) and whose contents are
     *       the operators wrapped in the corresponding
     *       {@code /OC /name BDC … EMC} sequence of the content stream;</li>
     *   <li>every {@code /Resources /XObject} entry carrying an {@code /OC}
     *       membership becomes one layer per XObject (matching Aspose, which
     *       does not deduplicate XObjects sharing one OCG).</li>
     * </ul>
     * <p>The returned list is live: layers added to it are serialised into
     * the document on the next {@code Document.save(...)}.</p>
     *
     * @return the layers list (never {@code null}; may be empty)
     */
    public java.util.List<Layer> getLayers() {
        if (_layers == null) {
            _layers = readLayersFromPage();
        }
        return _layers;
    }

    /**
     * @return the cached layers list, or {@code null} if {@link #getLayers()}
     * has not been called (used by the save path to avoid forcing a read)
     */
    java.util.List<Layer> peekLayers() {
        return _layers;
    }

    /** Paragraphs queued by TextBuilder.appendParagraph, rendered at save time. */
    private java.util.List<org.aspose.pdf.text.TextParagraph> pendingParagraphs;

    /**
     * Queues a paragraph for rendering into the content stream at save time
     * (engine-internal — used by {@link org.aspose.pdf.text.TextBuilder}).
     * Deferring the layout to the save keeps the paragraph "live": properties
     * set after {@code appendParagraph} (rectangle, background color) still
     * take effect, matching the Aspose.PDF attached-paragraph semantics.
     *
     * @param paragraph the paragraph to render when the document is saved
     */
    public void queueParagraph(org.aspose.pdf.text.TextParagraph paragraph) {
        if (paragraph == null) return;
        if (pendingParagraphs == null) {
            pendingParagraphs = new java.util.ArrayList<>();
        }
        pendingParagraphs.add(paragraph);
    }

    /** Renders queued paragraphs into the content stream (save path). */
    void flushPendingParagraphs() {
        if (pendingParagraphs == null || pendingParagraphs.isEmpty()) return;
        java.util.List<org.aspose.pdf.text.TextParagraph> queued = pendingParagraphs;
        pendingParagraphs = null;
        org.aspose.pdf.text.TextBuilder builder = new org.aspose.pdf.text.TextBuilder(this);
        for (org.aspose.pdf.text.TextParagraph paragraph : queued) {
            builder.flushParagraph(paragraph);
        }
    }

    /** Reads the page's Optional Content Groups (see {@link #getLayers()}). */
    private java.util.List<Layer> readLayersFromPage() {
        java.util.List<Layer> result = new java.util.ArrayList<>();
        try {
            PdfBase resVal = resolveRef(pageDict.get("Resources"));
            if (!(resVal instanceof PdfDictionary)) {
                return result;
            }
            PdfDictionary res = (PdfDictionary) resVal;

            // 1) /Resources /Properties: named OCG/OCMD entries (used via
            //    "/OC /name BDC" marked content, ISO 32000-1 §8.11.3.2).
            PdfBase propsVal = resolveRef(res.get("Properties"));
            java.util.Map<String, Layer> byId = new java.util.LinkedHashMap<>();
            if (propsVal instanceof PdfDictionary) {
                PdfDictionary props = (PdfDictionary) propsVal;
                for (PdfName key : new java.util.ArrayList<>(props.keySet())) {
                    PdfBase v = resolveRef(props.get(key.getName()));
                    if (!(v instanceof PdfDictionary)) continue;
                    PdfDictionary d = (PdfDictionary) v;
                    String type = d.getType();
                    if ("OCG".equals(type)) {
                        Layer layer = new Layer(key.getName(), d);
                        byId.put(key.getName(), layer);
                        result.add(layer);
                    } else if ("OCMD".equals(type)) {
                        PdfDictionary g = firstOcgOfMembership(d);
                        Layer layer = new Layer(key.getName(), g != null ? g : d);
                        byId.put(key.getName(), layer);
                        result.add(layer);
                    }
                }
                if (!byId.isEmpty()) {
                    collectLayerContents(byId);
                }
            }

            // 2) /Resources /XObject entries with an /OC membership: one layer
            //    per XObject (Aspose does not deduplicate a shared OCG/OCMD).
            PdfBase xoVal = resolveRef(res.get("XObject"));
            if (xoVal instanceof PdfDictionary) {
                PdfDictionary xo = (PdfDictionary) xoVal;
                for (PdfName key : new java.util.ArrayList<>(xo.keySet())) {
                    PdfBase v = resolveRef(xo.get(key.getName()));
                    if (!(v instanceof PdfDictionary)) continue;
                    PdfBase ocVal = resolveRef(((PdfDictionary) v).get("OC"));
                    if (!(ocVal instanceof PdfDictionary)) continue;
                    PdfDictionary oc = (PdfDictionary) ocVal;
                    PdfDictionary g = "OCMD".equals(oc.getType()) ? firstOcgOfMembership(oc) : oc;
                    result.add(new Layer(key.getName(), g != null ? g : oc));
                }
            }
        } catch (RuntimeException e) {
            LOG.warning(() -> "Failed to read page layers: " + e.getMessage());
        }
        return result;
    }

    /**
     * Resolves the first OCG of an {@code /OCMD} membership dictionary
     * (ISO 32000-1:2008, §8.11.2.2): {@code /OCGs} may hold a single OCG
     * dictionary or an array of them.
     */
    private PdfDictionary firstOcgOfMembership(PdfDictionary ocmd) {
        PdfBase ocgs = resolveRef(ocmd.get("OCGs"));
        if (ocgs instanceof PdfDictionary) {
            return (PdfDictionary) ocgs;
        }
        if (ocgs instanceof PdfArray && ((PdfArray) ocgs).size() > 0) {
            PdfBase first = resolveRef(((PdfArray) ocgs).get(0));
            if (first instanceof PdfDictionary) {
                return (PdfDictionary) first;
            }
        }
        return null;
    }

    /**
     * Walks the page content stream and attaches to each layer the operators
     * wrapped in its {@code /OC /id BDC … EMC} block (BDC/EMC excluded,
     * nesting-aware). A layer referenced by several blocks accumulates all of
     * them in stream order.
     */
    private void collectLayerContents(java.util.Map<String, Layer> byId) {
        try {
            OperatorCollection ops = getContents();
            int size = ops.size();
            int i = 0;
            while (i < size) {
                Operator op = ops.getAt(i);
                Layer target = null;
                if (op instanceof BDC && "OC".equals(((BDC) op).getTag())) {
                    PdfBase props = ((BDC) op).getProperties();
                    if (props instanceof PdfName) {
                        target = byId.get(((PdfName) props).getName());
                    }
                }
                if (target == null) {
                    i++;
                    continue;
                }
                i++; // move past the BDC
                int depth = 1;
                while (i < size && depth > 0) {
                    Operator inner = ops.getAt(i);
                    if (inner instanceof EMC) {
                        depth--;
                        if (depth == 0) break;
                    } else if (inner instanceof BDC || inner instanceof BMC) {
                        depth++;
                    }
                    target.getContents().add(inner);
                    i++;
                }
                i++; // move past the closing EMC
            }
        } catch (IOException e) {
            LOG.warning(() -> "Failed to collect layer contents: " + e.getMessage());
        }
    }

    /**
     * Sets the layers for this page.
     *
     * @param layers the layers list
     */
    public void setLayers(java.util.List<Layer> layers) {
        this._layers = layers;
    }

    /**
     * Classifies the dominant colour content of this page —
     * {@link ColorType#Rgb} if the content has any chromatic colour,
     * {@link ColorType#Grayscale} if it uses only gray midtones,
     * {@link ColorType#BlackAndWhite} if every observed colour is solid
     * black or solid white, or {@link ColorType#Undefined} for an empty /
     * unreadable content stream.
     *
     * <p>Inspection walks every paint-style operator
     * ({@code rg/RG/g/G/k/K/sc/SC/scn/SCN}) plus the {@code /ColorSpace} of
     * each {@code Do} image XObject and tracks the worst-case colour family
     * seen. Vector and image content are weighted equally — a single RGB
     * image promotes the whole page to {@link ColorType#Rgb}.</p>
     *
     * @return the page colour classification
     */
    public ColorType getColorType() {
        return PageColorClassifier.classify(this);
    }

    /**
     * Returns the collection of artifacts found on this page.
     * <p>
     * Parses the page's content stream operators and identifies artifact sequences
     * marked by {@code BMC}/{@code BDC}...{@code EMC} operator pairs with the
     * {@code /Artifact} tag (ISO 32000-1:2008, §14.8.2.2).
     * </p>
     * <p>
     * For {@code BDC} operators, the properties dictionary is parsed to extract
     * the artifact type, subtype, and bounding box.
     * </p>
     *
     * @return the artifact collection (never {@code null}; may be empty)
     */
    public ArtifactCollection getArtifacts() {
        if (artifactsCache != null) {
            return artifactsCache;
        }
        ArtifactCollection collection = new ArtifactCollection() {
            @Override
            public void add(Artifact artifact) {
                if (artifact != null && artifact.getRectangle() == null) {
                    Rectangle pageRect = getRect();
                    if (pageRect != null) {
                        artifact.setRectangle(new Rectangle(
                                pageRect.getLLX(),
                                pageRect.getLLY(),
                                pageRect.getURX(),
                                pageRect.getURY()));
                    }
                }
                super.add(artifact);
                appendArtifactToContents(artifact);
            }
        };
        try {
            OperatorCollection ops = getContents();
            Resources resources = getResources();
            int size = ops.size();
            int i = 0;
            while (i < size) {
                Operator op = ops.getAt(i);
                boolean isBDCArtifact = (op instanceof BDC) && "Artifact".equals(((BDC) op).getTag());
                boolean isBMCArtifact = (op instanceof BMC) && "Artifact".equals(((BMC) op).getTag());

                if (isBDCArtifact || isBMCArtifact) {
                    // Create artifact from properties (BDC) or plain (BMC)
                    Artifact artifact;
                    if (isBDCArtifact) {
                        PdfDictionary props = resolveArtifactProperties(((BDC) op).getProperties(), resources);
                        artifact = createArtifact(props);
                    } else {
                        artifact = new Artifact();
                    }

                    // Collect operators between BMC/BDC and matching EMC
                    java.util.List<Operator> contentOps = new java.util.ArrayList<>();
                    i++; // move past the BDC/BMC
                    int depth = 1;
                    while (i < size && depth > 0) {
                        Operator inner = ops.getAt(i);
                        if (inner instanceof EMC) {
                            depth--;
                            if (depth == 0) {
                                break; // matched EMC found
                            }
                        } else if (inner instanceof BDC || inner instanceof BMC) {
                            depth++;
                        }
                        contentOps.add(inner);
                        i++;
                    }
                    artifact.setContents(contentOps);
                    enrichArtifactFromContent(artifact, resources);
                    collection.add(artifact);
                }
                i++;
            }
        } catch (IOException e) {
            LOG.warning(() -> "Failed to parse artifacts from content stream: " + e.getMessage());
        }
        artifactsCache = collection;
        return artifactsCache;
    }

    /**
     * Persists an artifact added via {@code page.getArtifacts().add(...)} by
     * appending a {@code /Artifact BMC ... EMC} marked-content sequence to the
     * page's content stream. Without this, the artifact would only exist in the
     * in-memory cache and the next save+reopen would not see it (PDFNEWNET-37126,
     * PDFNEWNET-41031).
     * <p>
     * The current implementation emits a minimal BMC/EMC pair — full appearance
     * generation (drawing the background image, watermark text, etc) belongs to
     * the renderer and is out of scope here. {@link #getArtifacts} re-discovers
     * the BMC on reopen via the {@code Artifact} tag, so size-based assertions
     * round-trip correctly.
     * </p>
     */
    private void appendArtifactToContents(Artifact artifact) {
        if (artifact == null) {
            return;
        }
        try {
            java.util.List<Operator> contentOps = artifact.getContents();
            boolean hasExplicitOps = contentOps != null && !contentOps.isEmpty();
            if (!hasExplicitOps) {
                // No parsed operators — give the subclass a chance to
                // synthesise a complete /Artifact BMC ... EMC sequence from
                // its high-level properties (background colour, watermark
                // text/font/opacity, ...). The synthesised bytes already
                // include the BMC/EMC wrapper, so we write them via the raw
                // content-stream path; this avoids re-creating every PDF
                // operator (cm, re, rg, BT, Tf, Tj, ...) in the typed
                // Operator hierarchy.
                byte[] synth = artifact.synthesizeContentBytes(this);
                if (synth != null && synth.length > 0) {
                    if (artifact.isBackground()) {
                        prependToContentStream(synth);
                    } else {
                        appendToContentStream(synth);
                    }
                    return;
                }
            }
            OperatorCollection ops = getContents();
            ops.add(new BMC("Artifact"));
            if (hasExplicitOps) {
                for (Operator op : contentOps) {
                    ops.add(op);
                }
            }
            ops.add(new EMC());
            markContentsDirty();
        } catch (IOException e) {
            LOG.warning(() -> "Failed to serialise artifact into /Contents: " + e.getMessage());
        }
    }

    private PdfDictionary resolveArtifactProperties(PdfBase properties, Resources resources) {
        PdfBase resolved = resolveRef(properties);
        if (resolved instanceof PdfDictionary) {
            return (PdfDictionary) resolved;
        }
        if (resolved instanceof PdfName && resources != null) {
            PdfDictionary propertiesDict = resources.getProperties();
            if (propertiesDict != null) {
                PdfBase named = resolveRef(propertiesDict.get((PdfName) resolved));
                if (named instanceof PdfDictionary) {
                    return (PdfDictionary) named;
                }
            }
        }
        return null;
    }

    /**
     * Derives the Aspose-visible artifact properties from the marked-content
     * operators between the artifact's BDC/BMC and EMC (PDFNEWNET-33603):
     * <ul>
     *   <li>rotation — from the first {@code cm} matrix ({@code atan2(b, a)}),
     *       reported relative to the page {@code /Rotate};</li>
     *   <li>opacity — the fill alpha {@code /ca} of an ExtGState installed via
     *       {@code gs} (ISO 32000-1:2008, §8.4.5);</li>
     *   <li>text — text-showing operators inside a referenced Form XObject
     *       (typical producer pattern: {@code BDC q cm /FmN Do Q EMC});</li>
     *   <li>image — an Image XObject drawn directly or inside the form; the
     *       artifact rectangle then reflects the {@code cm} placement.</li>
     * </ul>
     */
    private void enrichArtifactFromContent(Artifact artifact, Resources resources) {
        List<Operator> ops = artifact.getContents();
        if (ops == null || ops.isEmpty()) {
            return;
        }
        Matrix cm = null;
        for (Operator op : ops) {
            if (op instanceof org.aspose.pdf.operators.ConcatenateMatrix) {
                if (cm == null) {
                    cm = ((org.aspose.pdf.operators.ConcatenateMatrix) op).getMatrix();
                }
            } else if (op instanceof org.aspose.pdf.operators.GS) {
                Double alpha = resolveExtGStateFillAlpha(resources,
                        ((org.aspose.pdf.operators.GS) op).getDictName());
                if (alpha != null) {
                    artifact.setOpacity(alpha);
                }
            } else if (op instanceof org.aspose.pdf.operators.Do) {
                handleArtifactXObject(artifact, resources,
                        ((org.aspose.pdf.operators.Do) op).getXObjectName(), cm);
            }
        }
        double contentAngle = cm != null ? Math.toDegrees(Math.atan2(cm.getB(), cm.getA())) : 0;
        artifact.setRotation(normalizeDegrees(contentAngle - getRotate()));
    }

    /** Fill alpha /ca of the named ExtGState, or null when absent (§8.4.5, Table 58). */
    private Double resolveExtGStateFillAlpha(Resources resources, String gsName) {
        if (resources == null || gsName == null) {
            return null;
        }
        PdfDictionary resDict = resources.getPdfDictionary();
        if (resDict == null) {
            return null;
        }
        PdfDictionary extGStates = resDict.getDictionary("ExtGState");
        if (extGStates == null) {
            return null;
        }
        PdfDictionary gs = extGStates.getDictionary(gsName);
        if (gs == null || gs.get("ca") == null) {
            return null;
        }
        return (double) gs.getFloat("ca", 1f);
    }

    /**
     * Resolves the named XObject drawn inside an artifact: an Image XObject
     * marks the artifact as an image artifact; a Form XObject is scanned for
     * text-showing operators and nested images.
     */
    private void handleArtifactXObject(Artifact artifact, Resources resources,
                                       String name, Matrix cm) {
        PdfStream xobj = resolveNamedXObject(
                resources != null ? resources.getPdfDictionary() : null, name);
        if (xobj == null) {
            return;
        }
        String subtype = xobj.getNameAsString("Subtype");
        if ("Image".equals(subtype)) {
            markArtifactImage(artifact, cm);
            return;
        }
        if (!"Form".equals(subtype)) {
            return;
        }
        try {
            OperatorCollection formOps = ContentStreamParser.parseToCollection(xobj);
            StringBuilder text = new StringBuilder();
            PdfDictionary formRes = xobj.getDictionary("Resources");
            for (int i = 0; i < formOps.size(); i++) {
                Operator fop = formOps.getAt(i);
                String opName = fop.getName();
                if ("Tj".equals(opName) && !fop.getOperands().isEmpty()) {
                    PdfBase operand = fop.getOperands().get(0);
                    if (operand instanceof PdfString) {
                        text.append(((PdfString) operand).getString());
                    }
                } else if ("TJ".equals(opName) && !fop.getOperands().isEmpty()) {
                    PdfBase operand = fop.getOperands().get(0);
                    if (operand instanceof PdfArray) {
                        PdfArray arr = (PdfArray) operand;
                        for (int j = 0; j < arr.size(); j++) {
                            if (arr.get(j) instanceof PdfString) {
                                text.append(((PdfString) arr.get(j)).getString());
                            }
                        }
                    }
                } else if (fop instanceof org.aspose.pdf.operators.Do) {
                    PdfStream nested = resolveNamedXObject(formRes,
                            ((org.aspose.pdf.operators.Do) fop).getXObjectName());
                    if (nested != null && "Image".equals(nested.getNameAsString("Subtype"))) {
                        markArtifactImage(artifact, cm);
                    }
                }
            }
            if (text.length() > 0) {
                String existing = artifact.getText();
                if (existing == null || existing.isEmpty()) {
                    artifact.setText(text.toString());
                }
            }
        } catch (IOException e) {
            LOG.fine(() -> "Failed to scan artifact form XObject '" + name + "': " + e.getMessage());
        }
    }

    /** Looks up /XObject/<name> in a resources dictionary, resolving references. */
    private PdfStream resolveNamedXObject(PdfDictionary resDict, String name) {
        if (resDict == null || name == null) {
            return null;
        }
        PdfDictionary xobjects = resDict.getDictionary("XObject");
        if (xobjects == null) {
            return null;
        }
        PdfBase target = resolveRef(xobjects.get(name));
        return target instanceof PdfStream ? (PdfStream) target : null;
    }

    /** Marks the artifact as image-bearing and derives its rectangle from the cm placement. */
    private void markArtifactImage(Artifact artifact, Matrix cm) {
        if (artifact.getImage() == null) {
            artifact.setImage(new Image());
        }
        if (cm != null) {
            double[] p0 = cm.transformPoint(0, 0);
            double[] p1 = cm.transformPoint(1, 0);
            double[] p2 = cm.transformPoint(0, 1);
            double[] p3 = cm.transformPoint(1, 1);
            double llx = Math.min(Math.min(p0[0], p1[0]), Math.min(p2[0], p3[0]));
            double lly = Math.min(Math.min(p0[1], p1[1]), Math.min(p2[1], p3[1]));
            double urx = Math.max(Math.max(p0[0], p1[0]), Math.max(p2[0], p3[0]));
            double ury = Math.max(Math.max(p0[1], p1[1]), Math.max(p2[1], p3[1]));
            artifact.setRectangle(new Rectangle(llx, lly, urx, ury));
        }
    }

    /** Normalizes an angle in degrees to the range (-180, 180]. */
    private static double normalizeDegrees(double a) {
        while (a <= -180) a += 360;
        while (a > 180) a -= 360;
        return a;
    }

    private Artifact createArtifact(PdfDictionary properties) {
        Artifact parsed = properties != null ? new Artifact(properties) : new Artifact();
        Artifact result = parsed.getSubtype() == Artifact.ArtifactSubtype.Watermark
                ? new WatermarkArtifact()
                : parsed;
        if (result != parsed) {
            result.setType(parsed.getType());
            result.setSubtype(parsed.getSubtype());
            result.setRectangle(parsed.getRectangle());
            result.setBackground(parsed.isBackground());
            result.setImage(parsed.getImage());
            result.setOpacity(parsed.getOpacity());
            result.setRotation(parsed.getRotation());
            result.setText(parsed.getText());
        }
        return result;
    }

    /**
     * Convenience method to set the page size by setting the media box.
     * Creates a media box from (0, 0) to (width, height).
     *
     * @param width  the page width in points
     * @param height the page height in points
     * @throws IllegalArgumentException if width or height is not positive
     */
    public void setPageSize(double width, double height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Width and height must be positive");
        }
        setMediaBox(new Rectangle(0, 0, width, height));
    }

    /**
     * Returns the paragraph collection for this page. Creates an empty collection on first access.
     *
     * @return the paragraphs
     */
    public Paragraphs getParagraphs() {
        if (paragraphs == null) {
            paragraphs = new Paragraphs();
        }
        return paragraphs;
    }

    /**
     * Sets the paragraph collection for this page.
     *
     * @param paragraphs the paragraphs
     */
    public void setParagraphs(Paragraphs paragraphs) {
        this.paragraphs = paragraphs;
    }

    /**
     * Queues a positioned text overlay to be rendered with this page's flowing
     * content during new-document layout (ISO 32000-1 §9.4 text showing). The
     * stamp's {@code XIndent}/{@code YIndent} give the absolute position; the
     * layout engine emits it after the flowing paragraphs so it is not lost when
     * {@code /Contents} is rebuilt. Use this (not {@link #addStamp(TextStamp)})
     * for generated documents whose pages also carry paragraphs.
     *
     * @param stamp the positioned text overlay; ignored when {@code null}
     */
    public void addLayoutStamp(TextStamp stamp) {
        if (stamp == null) {
            return;
        }
        if (layoutStamps == null) {
            layoutStamps = new java.util.ArrayList<>();
        }
        layoutStamps.add(stamp);
    }

    /**
     * The positioned text overlays queued via {@link #addLayoutStamp(TextStamp)},
     * or an empty list. Consumed by the layout engine during generation.
     *
     * @return the queued layout stamps (never {@code null})
     */
    public java.util.List<TextStamp> getLayoutStamps() {
        return layoutStamps != null ? layoutStamps : java.util.Collections.emptyList();
    }

    /**
     * Returns the page info (dimensions and margins) for this page.
     *
     * @return the page info
     */
    public PageInfo getPageInfo() {
        if (pageInfo == null) {
            Rectangle mb = getMediaBox();
            if (mb != null) {
                pageInfo = new PageInfo(mb.getWidth(), mb.getHeight());
            } else {
                pageInfo = new PageInfo();
            }
        }
        return pageInfo;
    }

    /**
     * Sets the page info.
     *
     * @param pageInfo the page info
     */
    public void setPageInfo(PageInfo pageInfo) {
        this.pageInfo = pageInfo;
    }

    /**
     * Returns the header for this page, or null if none.
     *
     * @return the header, or null
     */
    public HeaderFooter getHeader() {
        return header;
    }

    /**
     * Sets the header for this page.
     *
     * @param header the header
     */
    public void setHeader(HeaderFooter header) {
        this.header = header;
        this.headerFooterOverlayApplied = false;
    }

    /**
     * Returns the footer for this page, or null if none.
     *
     * @return the footer, or null
     */
    public HeaderFooter getFooter() {
        return footer;
    }

    /**
     * Sets the footer for this page.
     *
     * @param footer the footer
     */
    public void setFooter(HeaderFooter footer) {
        this.footer = footer;
        this.headerFooterOverlayApplied = false;
    }

    /**
     * Renders this page's header and/or footer (set via {@link #setHeader}/
     * {@link #setFooter}) as a Form XObject overlay appended to the page's
     * existing content stream.
     * <p>
     * PDFNET-38279: when a header/footer is applied to the pages of a document
     * loaded from disk, the layout engine's full page-rebuild path does not run
     * (it would discard the original page content). This method instead renders
     * only the header/footer into a standalone Form XObject — which carries its
     * own {@code /Resources}, so there is no name collision with the page's
     * existing resources — and invokes it with a {@code Do} after the original
     * content. The overlay's text is therefore both visible and extractable
     * (text extraction recurses into Form XObjects).
     * </p>
     * <p>
     * No-op when the page has neither a header nor a footer, or when the overlay
     * was already applied (idempotent across repeated saves).
     * </p>
     *
     * @param pageNumber 1-based page number, for {@code $p}/{@code $P} substitution
     * @param totalPages total page count, for {@code $P} substitution
     * @throws IOException if content-stream generation fails
     */
    public void applyHeaderFooterOverlay(int pageNumber, int totalPages) throws java.io.IOException {
        if (headerFooterOverlayApplied || (header == null && footer == null)) {
            return;
        }
        org.aspose.pdf.engine.layout.LayoutEngine engine =
                new org.aspose.pdf.engine.layout.LayoutEngine();
        engine.setPageNumbering(pageNumber, totalPages);
        org.aspose.pdf.engine.layout.LayoutEngine.HeaderFooterOverlay overlay =
                engine.buildHeaderFooterOverlay(this);
        if (overlay == null || overlay.content.length == 0) {
            return;
        }

        Rectangle box = getMediaBox();
        if (box == null) box = new Rectangle(0, 0, 612, 792);

        // Wrap the rendered header/footer as a Form XObject. The overlay content
        // is authored in page user space, so no placement matrix is needed and
        // BBox is the full media box (clip only).
        org.aspose.pdf.engine.pdfobjects.PdfStream form = new org.aspose.pdf.engine.pdfobjects.PdfStream();
        form.set("Type", PdfName.of("XObject"));
        form.set("Subtype", PdfName.of("Form"));
        form.set("BBox", box.toPdfArray());
        form.set("Resources", overlay.resources);
        form.setDecodedData(overlay.content);

        // Register as an indirect object so the form stream serializes correctly
        // (streams must be indirect; this also routes save() through full rewrite).
        org.aspose.pdf.engine.pdfobjects.PdfObjectReference formRef = owningDocument != null
                ? owningDocument.registerImportedObject(form)
                : null;

        Resources resources = ensureResources();
        PdfDictionary xObjects = resources.getXObjects();
        if (xObjects == null) {
            xObjects = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("XObject"), xObjects);
        }
        String resName = createUniqueXObjectName(xObjects, "FmHF", 0);
        xObjects.set(PdfName.of(resName), formRef != null ? formRef : form);

        String ops = "\nq\n/" + resName + " Do\nQ\n";
        appendToContentStream(ops.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        clearContentsCache();
        headerFooterOverlayApplied = true;
    }

    /**
     * Renders this page's main {@link #getParagraphs() paragraphs} as a Form
     * XObject overlay appended to the page's existing content stream.
     * <p>
     * The layout engine's full page-rebuild path ({@code LayoutEngine.layout})
     * runs only when a brand-new document is serialised; it REPLACES the page
     * content and so cannot be used on a document loaded from disk. When a user
     * appends a page to a loaded document — or adds paragraphs to an existing
     * page — the added paragraphs would otherwise never reach the file. This
     * method renders them into a standalone Form XObject (carrying its own
     * {@code /Resources}) and appends a {@code Do} after any original content,
     * so the text is both visible and extractable (extraction recurses into
     * Form XObjects) without disturbing what was already on the page.
     * </p>
     * <p>
     * No-op when the page has no paragraphs, or when the overlay was already
     * applied (idempotent across repeated saves of the same document instance).
     * </p>
     *
     * @throws IOException if content-stream generation fails
     */
    public void applyParagraphOverlay() throws java.io.IOException {
        if (paragraphOverlayApplied || paragraphs == null || paragraphs.isEmpty()) {
            return;
        }
        org.aspose.pdf.engine.layout.LayoutEngine engine =
                new org.aspose.pdf.engine.layout.LayoutEngine();
        org.aspose.pdf.engine.layout.LayoutEngine.HeaderFooterOverlay overlay =
                engine.buildParagraphOverlay(this);
        if (overlay == null || overlay.content.length == 0) {
            paragraphOverlayApplied = true;
            return;
        }

        Rectangle box = getMediaBox();
        if (box == null) box = new Rectangle(0, 0, 612, 792);

        // Wrap the rendered paragraphs as a Form XObject. The content is authored
        // in page user space, so no placement matrix is needed and BBox is the
        // full media box (clip only).
        org.aspose.pdf.engine.pdfobjects.PdfStream form = new org.aspose.pdf.engine.pdfobjects.PdfStream();
        form.set("Type", PdfName.of("XObject"));
        form.set("Subtype", PdfName.of("Form"));
        form.set("BBox", box.toPdfArray());
        form.set("Resources", overlay.resources);
        form.setDecodedData(overlay.content);

        org.aspose.pdf.engine.pdfobjects.PdfObjectReference formRef = owningDocument != null
                ? owningDocument.registerImportedObject(form)
                : null;

        Resources resources = ensureResources();
        PdfDictionary xObjects = resources.getXObjects();
        if (xObjects == null) {
            xObjects = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("XObject"), xObjects);
        }
        String resName = createUniqueXObjectName(xObjects, "FmBody", 0);
        xObjects.set(PdfName.of(resName), formRef != null ? formRef : form);

        String ops = "\nq\n/" + resName + " Do\nQ\n";
        appendToContentStream(ops.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        clearContentsCache();
        paragraphOverlayApplied = true;
    }

    /** Returns the TOC info for this page, or null. */
    public TocInfo getTocInfo() {
        return tocInfo;
    }

    /** Sets the TOC info, making this page a table-of-contents page. */
    public void setTocInfo(TocInfo tocInfo) {
        this.tocInfo = tocInfo;
    }

    /**
     * Flattens all annotations on this page by baking their normal appearance
     * streams into the page content stream, then removing the /Annots entry
     * (ISO 32000-1:2008, §12.5.5).
     * <p>
     * For each annotation that is not hidden and has a normal appearance stream
     * (/AP /N), a CTM is computed to map the appearance's BBox to the annotation's
     * Rect. The appearance content is wrapped in a {@code q ... cm ... Q} block
     * and appended to the page content stream.
     * Annotations without a normal appearance are silently skipped.
     * </p>
     *
     * @throws IOException if reading appearance streams or appending content fails
     */
    public void flattenAnnotations() throws IOException {
        PdfBase annotsVal = resolveRef(pageDict.get(PdfName.ANNOTS));
        if (!(annotsVal instanceof PdfArray)) return;
        PdfArray annotsArray = (PdfArray) annotsVal;

        for (int i = 0; i < annotsArray.size(); i++) {
            PdfBase item = resolveRef(annotsArray.get(i));
            if (!(item instanceof PdfDictionary)) continue;
            PdfDictionary annotDict = (PdfDictionary) item;

            // Skip hidden annotations (bit 2 of /F)
            int flags = 0;
            PdfBase fVal = annotDict.get("F");
            if (fVal instanceof org.aspose.pdf.engine.pdfobjects.PdfInteger) {
                flags = ((org.aspose.pdf.engine.pdfobjects.PdfInteger) fVal).intValue();
            }
            if ((flags & 0x02) != 0) continue;

            // Get /AP/N appearance stream
            PdfBase ap = resolveRef(annotDict.get("AP"));
            if (!(ap instanceof PdfDictionary)) continue;
            PdfBase n = resolveRef(((PdfDictionary) ap).get("N"));
            if (!(n instanceof PdfStream)) continue;
            PdfStream apStream = (PdfStream) n;

            // Get annotation Rect
            PdfBase rectVal = resolveRef(annotDict.get("Rect"));
            if (!(rectVal instanceof PdfArray) || ((PdfArray) rectVal).size() != 4) continue;
            Rectangle annotRect = Rectangle.fromPdfArray((PdfArray) rectVal);
            if (annotRect == null) continue;

            // Get appearance BBox (defaults to Rect if absent)
            PdfBase bboxVal = resolveRef(apStream.get("BBox"));
            Rectangle bbox;
            if (bboxVal instanceof PdfArray && ((PdfArray) bboxVal).size() == 4) {
                bbox = Rectangle.fromPdfArray((PdfArray) bboxVal);
            } else {
                bbox = annotRect;
            }
            if (bbox == null) continue;

            // Compute CTM: scale from BBox to Rect, translate to Rect origin
            double bboxW = bbox.getWidth();
            double bboxH = bbox.getHeight();
            if (bboxW == 0 || bboxH == 0) continue;

            double sx = annotRect.getWidth() / bboxW;
            double sy = annotRect.getHeight() / bboxH;
            double tx = annotRect.getLLX() - bbox.getLLX() * sx;
            double ty = annotRect.getLLY() - bbox.getLLY() * sy;

            // Place the appearance as a Form XObject invocation rather than
            // inlining its content. This keeps the appearance's own internal
            // operators (including any nested `cm`) out of the page content
            // stream, so the only matrix the flatten step contributes is the
            // BBox->Rect placement CTM (ISO 32000-1:2008 §12.5.5, Aspose-compat).
            // BUG-F4 fix (Sprint 21): inlining previously leaked the appearance's
            // internal cm operators into the page content. Verified zero
            // regressions vs the inline path across flatten-using regression
            // classes (text extraction + rendering both recurse into Do forms).
            apStream.set("Type", PdfName.of("XObject"));
            apStream.set("Subtype", PdfName.of("Form"));
            PdfDictionary xObjects = getResources().getXObjects();
            if (xObjects == null) {
                xObjects = new PdfDictionary();
                getResources().getPdfDictionary().set(PdfName.of("XObject"), xObjects);
            }
            String resName = createUniqueXObjectName(xObjects, "FmFlat", 0);
            xObjects.set(PdfName.of(resName), apStream);

            StringBuilder sb = new StringBuilder();
            sb.append("\nq\n");
            sb.append(formatDouble(sx)).append(' ')
              .append("0 0 ")
              .append(formatDouble(sy)).append(' ')
              .append(formatDouble(tx)).append(' ')
              .append(formatDouble(ty)).append(" cm\n");
            sb.append('/').append(resName).append(" Do\n");
            sb.append("Q\n");

            appendToContentStream(sb.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        }

        // Remove /Annots from page dictionary
        pageDict.remove(PdfName.ANNOTS);
    }

    /**
     * Merges resources from an appearance stream into the page resources.
     * Ensures fonts, XObjects, etc. referenced by the appearance are available
     * in the page's resource dictionary.
     *
     * @param apStream the appearance stream whose resources should be merged
     */
    private void mergeAppearanceResources(PdfStream apStream) {
        PdfBase apResVal = resolveRef(apStream.get("Resources"));
        if (!(apResVal instanceof PdfDictionary)) return;
        PdfDictionary apRes = (PdfDictionary) apResVal;

        // Ensure page has a Resources dictionary
        PdfBase pageResVal = getInheritable(PdfName.RESOURCES);
        PdfDictionary pageRes;
        if (pageResVal instanceof PdfDictionary) {
            pageRes = (PdfDictionary) pageResVal;
        } else {
            pageRes = new PdfDictionary();
            pageDict.set(PdfName.RESOURCES, pageRes);
        }

        // Merge each sub-dictionary (Font, XObject, ExtGState, etc.)
        String[] categories = {"Font", "XObject", "ExtGState", "ColorSpace", "Pattern", "Shading"};
        for (String cat : categories) {
            PdfBase apCatVal = resolveRef(apRes.get(cat));
            if (!(apCatVal instanceof PdfDictionary)) continue;
            PdfDictionary apCat = (PdfDictionary) apCatVal;

            PdfBase pageCatVal = resolveRef(pageRes.get(cat));
            PdfDictionary pageCat;
            if (pageCatVal instanceof PdfDictionary) {
                pageCat = (PdfDictionary) pageCatVal;
            } else {
                pageCat = new PdfDictionary();
                pageRes.set(PdfName.of(cat), pageCat);
            }

            for (PdfName key : apCat.keySet()) {
                if (pageCat.get(key) == null) {
                    pageCat.set(key, apCat.get(key));
                }
            }
        }
    }

    /**
     * Formats a double value for use in PDF content streams,
     * outputting integers without a decimal point.
     */
    private static String formatDouble(double val) {
        if (val == (long) val) return String.valueOf((long) val);
        return String.valueOf(val);
    }

    // ======================== Stamp Support ========================

    /**
     * Adds a stamp to this page by delegating to the stamp's {@link Stamp#put(Page)} method.
     * <p>
     * This is the generic entry point for applying any stamp type. The stamp
     * determines how it renders itself onto the page.
     * </p>
     *
     * @param stamp the stamp to add; must not be {@code null}
     * @throws IOException if content stream generation or merging fails
     */
    public void addStamp(Stamp stamp) throws IOException {
        if (stamp == null) throw new IllegalArgumentException("Stamp must not be null");
        stamp.put(this);
    }

    /**
     * Adds a text stamp to this page by generating content stream operators.
     * <p>
     * The stamp text is rendered at the position determined by the stamp's
     * alignment and indent settings. If {@code isBackground()} is true, the
     * stamp is prepended before existing content; otherwise it is appended.
     * </p>
     *
     * @param stamp the text stamp to add
     * @throws IOException if content stream generation fails
     */
    public void addStamp(TextStamp stamp) throws IOException {
        if (stamp == null) throw new IllegalArgumentException("Stamp must not be null");
        Rectangle box = getMediaBox();
        if (box == null) box = new Rectangle(0, 0, 612, 792);

        // Apply margins to position calculation
        double xIndent = stamp.getXIndent() + stamp.getLeftMargin();
        double yIndent = stamp.getYIndent() + stamp.getBottomMargin();
        double recordedWidth = stamp.getWidth() > 0 ? stamp.getWidth() : estimateTextStampWidth(stamp);
        double recordedHeight = stamp.getHeight() > 0 ? stamp.getHeight() : estimateTextStampHeight(stamp);
        int pageRotation = ((getRotate() % 360) + 360) % 360;
        boolean alignedOnRotatedPage = (pageRotation == 90 || pageRotation == 180 || pageRotation == 270)
                && (stamp.getHorizontalAlignment() != null && stamp.getHorizontalAlignment() != HorizontalAlignment.None
                    || stamp.getVerticalAlignment() != null && stamp.getVerticalAlignment() != VerticalAlignment.None);
        double x;
        double y;
        if (alignedOnRotatedPage) {
            // Resolve alignment in the displayed CropBox, then map its anchor
            // back to default user space (ISO 32000-1, 7.7.3.3 and 8.3.2).
            Rectangle crop = getCropBox();
            if (crop == null) crop = box;
            boolean quarterTurn = pageRotation == 90 || pageRotation == 270;
            Rectangle display = new Rectangle(0, 0, quarterTurn ? crop.getHeight() : crop.getWidth(),
                    quarterTurn ? crop.getWidth() : crop.getHeight());
            double dx = resolveStampX(stamp.getHorizontalAlignment(), xIndent, recordedWidth, display);
            double dy = resolveStampY(stamp.getVerticalAlignment(), yIndent, recordedHeight, display);
            switch (pageRotation) {
                case 90: x = crop.getURX() - dy; y = crop.getLLY() + dx; break;
                case 180: x = crop.getURX() - dx; y = crop.getURY() - dy; break;
                case 270: x = crop.getLLX() + dy; y = crop.getURY() - dx; break;
                default: x = dx; y = dy;
            }
        } else {
            x = resolveStampX(stamp.getHorizontalAlignment(), xIndent, recordedWidth, box);
            y = resolveStampY(stamp.getVerticalAlignment(), yIndent, recordedHeight, box);
        }

        Document targetDocument = owningDocument;
        PdfObjectReference formRef = stamp.getCachedFormReference();
        if (formRef == null || stamp.getCachedTargetDocument() != targetDocument) {
            PdfStream formStream = createTextStampFormXObject(stamp, recordedWidth, recordedHeight);
            formRef = targetDocument.registerImportedObject(formStream);
            stamp.cacheFormReference(targetDocument, formRef);
        }

        Resources resources = ensureResources();
        PdfDictionary xObjects = resources.getXObjects();
        if (xObjects == null) {
            xObjects = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("XObject"), xObjects);
        }
        String resourceName = createUniqueXObjectName(xObjects, "Fm", stamp.getStampId());
        xObjects.set(PdfName.of(resourceName), formRef);

        ContentStreamBuilder builder = new ContentStreamBuilder();
        builder.saveState();
        // Opacity < 1: install an ExtGState with /ca and /CA and select it via gs,
        // so the stamp is drawn semi-transparent (§8.4.5). At full opacity no gs is
        // emitted (matches the default opaque render).
        double stampOpacity = stamp.getOpacity();
        if (stampOpacity < 1.0) {
            String gsName = installStampOpacityGState(resources, stampOpacity, stamp.getStampId());
            builder.setExtGState(gsName);
        }
        double rotation = stamp.getRotateAngle() + (alignedOnRotatedPage ? pageRotation : 0);
        // Zoom scales the placement matrix so the drawn XObject is magnified
        // (matrix a/d = cos*zoom, b/c = ±sin*zoom). Without this, setZoom was a
        // no-op (matrix stayed unit-scaled). See TextStamp.getZoom / setZoom.
        double zoom = stamp.getZoom();
        if (zoom <= 0) {
            zoom = 1;
        }
        double rad = Math.toRadians(rotation);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        builder.concatMatrix(cos * zoom, sin * zoom, -sin * zoom, cos * zoom, x, y);
        builder.drawXObject(resourceName);
        builder.restoreState();

        byte[] ops = wrapStampContent(builder.toByteArray(), stamp.getStampId(), "TextStamp", resourceName);
        if (stamp.isBackground()) {
            prependToContentStream(ops);
        } else {
            appendToContentStream(ops);
        }
        recordStampInfo("TextStamp", stamp.getStampId(), stamp.getValue(), x, y,
                recordedWidth, recordedHeight, resourceName);
    }

    /**
     * Adds an image stamp to this page by generating content stream operators.
     * <p>
     * The image is added as an XObject resource and rendered at the position
     * determined by the stamp's alignment and indent settings.
     * </p>
     *
     * @param stamp the image stamp to add
     * @throws IOException if image loading or content stream generation fails
     */
    public void addStamp(ImageStamp stamp) throws IOException {
        if (stamp == null) throw new IllegalArgumentException("Stamp must not be null");

        // Materialise the image bytes. ImageStamp may carry either a file path
        // or an InputStream; prefer the stream when set.
        byte[] imageBytes = readImageBytes(stamp);
        if (imageBytes == null || imageBytes.length == 0) {
            throw new IllegalArgumentException(
                    "ImageStamp must carry image data (set file or imageStream)");
        }

        // Build the Image XObject PdfStream up-front so we can register it
        // under a unique resource name before emitting the Do operator.
        PdfStream imageXObject = XImage.createImageStream(imageBytes);
        imageXObject.set("StampId", PdfInteger.valueOf(stamp.getStampId()));

        Resources resources = ensureResources();
        PdfDictionary xObjects = resources.getXObjects();
        if (xObjects == null) {
            xObjects = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("XObject"), xObjects);
        }
        String imageRes = createUniqueXObjectName(xObjects, "Im", stamp.getStampId());
        xObjects.set(PdfName.of(imageRes), imageXObject);

        Rectangle box = getMediaBox();
        if (box == null) box = new Rectangle(0, 0, 612, 792);

        double zoom = stamp.getZoom() > 0 ? stamp.getZoom() : 1;
        double zoomX = stamp.getZoomX() > 0 ? stamp.getZoomX() : zoom;
        double zoomY = stamp.getZoomY() > 0 ? stamp.getZoomY() : zoom;
        double w = (stamp.getWidth() > 0 ? stamp.getWidth() : imageXObject.getInt("Width", 100)) * zoomX;
        double h = (stamp.getHeight() > 0 ? stamp.getHeight() : imageXObject.getInt("Height", 100)) * zoomY;
        double rad = Math.toRadians(stamp.getRotateAngle());
        double cos = Math.cos(rad), sin = Math.sin(rad);
        // ISO 32000-1 §8.3.4: align the transformed image's bounding box,
        // then translate its original (rotated) origin back into page space.
        double minX = Math.min(0, w * cos) + Math.min(0, -h * sin);
        double minY = Math.min(0, w * sin) + Math.min(0, h * cos);
        double boundingWidth = Math.abs(w * cos) + Math.abs(h * sin);
        double boundingHeight = Math.abs(w * sin) + Math.abs(h * cos);
        double indentX = stamp.getXIndent() + stamp.getLeftMargin();
        double indentY = stamp.getYIndent() + stamp.getBottomMargin();
        double x = resolveStampX(stamp.getHorizontalAlignment(), indentX, boundingWidth, box);
        double y = resolveStampY(stamp.getVerticalAlignment(), indentY, boundingHeight, box);
        if (stamp.getHorizontalAlignment() != null && stamp.getHorizontalAlignment() != HorizontalAlignment.None) {
            x -= minX;
        }
        if (stamp.getVerticalAlignment() != null && stamp.getVerticalAlignment() != VerticalAlignment.None) {
            y -= minY;
        }

        ContentStreamBuilder builder = new ContentStreamBuilder();
        builder.saveState();
        if (stamp.getOpacity() < 1) {
            builder.setExtGState(installStampOpacityGState(resources, stamp.getOpacity(), stamp.getStampId()));
        }

        double rotation = stamp.getRotateAngle();
        if (rotation != 0) {
            builder.concatMatrix(cos, sin, -sin, cos, x, y);
            builder.concatMatrix(w, 0, 0, h, 0, 0);
        } else {
            builder.concatMatrix(w, 0, 0, h, x, y);
        }

        builder.drawXObject(imageRes);
        builder.restoreState();

        byte[] ops = wrapStampContent(builder.toByteArray(), stamp.getStampId(), "ImageStamp", imageRes);
        if (stamp.isBackground()) {
            prependToContentStream(ops);
        } else {
            appendToContentStream(ops);
        }
        recordStampInfo("ImageStamp", stamp.getStampId(), null,
                x + minX, y + minY, boundingWidth, boundingHeight, imageRes);
    }

    /**
     * Adds an image to this page, scaled to fill the supplied rectangle.
     *
     * <p>The image is embedded as an Image XObject in the page resources and
     * painted with a {@code q cm Do Q} sequence appended to the page content
     * stream (ISO 32000-1:2008, §8.8). The rectangle is expressed in default
     * user-space units.</p>
     *
     * @param imageFile path to the image file (JPEG, PNG, BMP, ...)
     * @param rectangle the target rectangle on the page
     * @throws IOException if the image cannot be read or embedded
     */
    public void addImage(String imageFile, Rectangle rectangle) throws IOException {
        if (imageFile == null || imageFile.isEmpty()) {
            throw new IllegalArgumentException("imageFile must not be null or empty");
        }
        byte[] imageBytes;
        try (InputStream fis = java.nio.file.Files.newInputStream(java.nio.file.Paths.get(imageFile))) {
            imageBytes = readAllBytes(fis);
        }
        addImageInternal(imageBytes, rectangle);
    }

    /**
     * Adds an image supplied as a stream, scaled to fill the supplied rectangle.
     *
     * @param imageStream the image data stream
     * @param rectangle   the target rectangle on the page
     * @throws IOException if the image cannot be read or embedded
     */
    public void addImage(InputStream imageStream, Rectangle rectangle) throws IOException {
        if (imageStream == null) {
            throw new IllegalArgumentException("imageStream must not be null");
        }
        addImageInternal(readAllBytes(imageStream), rectangle);
    }

    private void addImageInternal(byte[] imageBytes, Rectangle rectangle) throws IOException {
        if (imageBytes == null || imageBytes.length == 0) {
            throw new IllegalArgumentException("image data is empty");
        }
        if (rectangle == null) {
            throw new IllegalArgumentException("rectangle must not be null");
        }

        PdfStream imageXObject = XImage.createImageStream(imageBytes);
        Resources resources = ensureResources();
        PdfDictionary xObjects = resources.getXObjects();
        if (xObjects == null) {
            xObjects = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("XObject"), xObjects);
        }
        String imageRes = createUniqueXObjectName(xObjects, "Im", 0);
        xObjects.set(PdfName.of(imageRes), imageXObject);

        double x = rectangle.getLLX();
        double y = rectangle.getLLY();
        double w = rectangle.getWidth();
        double h = rectangle.getHeight();

        // Map the unit image square onto the rectangle: q [w 0 0 h x y] cm /Im Do Q.
        ContentStreamBuilder builder = new ContentStreamBuilder();
        builder.saveState();
        builder.concatMatrix(w, 0, 0, h, x, y);
        builder.drawXObject(imageRes);
        builder.restoreState();
        appendToContentStream(builder.toByteArray());
    }

    private static byte[] readImageBytes(ImageStamp stamp) throws IOException {
        // Reuse bytes read on a previous application so ONE stamp can be applied to
        // several pages — an InputStream is single-pass and would be exhausted by
        // the first page otherwise (PDFNET Verify_Zoom2 loops over all pages).
        byte[] cached = stamp.getCachedBytes();
        if (cached != null) {
            return cached;
        }
        byte[] bytes = null;
        InputStream is = stamp.getImageStream();
        if (is != null) {
            bytes = readAllBytes(is);
        } else {
            String file = stamp.getFile();
            if (file != null && !file.isEmpty()) {
                try (InputStream fis = java.nio.file.Files.newInputStream(java.nio.file.Paths.get(file))) {
                    bytes = readAllBytes(fis);
                }
            }
        }
        if (bytes != null && bytes.length > 0) {
            stamp.setCachedBytes(bytes);
        }
        return bytes;
    }

    private static byte[] readAllBytes(InputStream is) throws IOException {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) baos.write(buf, 0, n);
        return baos.toByteArray();
    }

    /**
     * Adds a page stamp to this page by overlaying the source page content.
     *
     * @param stamp the page stamp to add
     * @throws IOException if content stream processing fails
     */
    public void addStamp(PdfPageStamp stamp) throws IOException {
        if (stamp == null) throw new IllegalArgumentException("Stamp must not be null");

        Page source = stamp.getSourcePage();
        if (source == null) throw new IllegalArgumentException("Source page must not be null");
        Document targetDocument = owningDocument;
        if (targetDocument == null) {
            throw new IOException("Page is not attached to a document");
        }

        PdfObjectReference formRef = stamp.getCachedFormReference();
        if (formRef == null || stamp.getCachedTargetDocument() != targetDocument) {
            Rectangle sourceRect = source.getRect();
            if (sourceRect == null) {
                sourceRect = new Rectangle(0, 0, 612, 792);
            }
            PdfStream formStream = createStampFormXObject(targetDocument, source, sourceRect);
            formRef = targetDocument.registerImportedObject(formStream);
            stamp.cacheFormReference(targetDocument, formRef);
        }

        Resources resources = ensureResources();
        PdfDictionary xObjects = resources.getXObjects();
        if (xObjects == null) {
            xObjects = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("XObject"), xObjects);
        }
        String resourceName = createUniqueXObjectName(xObjects, "FmStamp", stamp.getStampId());
        xObjects.set(PdfName.of(resourceName), formRef);

        ContentStreamBuilder builder = new ContentStreamBuilder();
        builder.saveState();
        builder.drawXObject(resourceName);
        builder.restoreState();
        byte[] wrapped = wrapStampContent(builder.toByteArray(), stamp.getStampId(), "PdfPageStamp", resourceName);

        if (stamp.isBackground()) {
            prependToContentStream(wrapped);
        } else {
            appendToContentStream(wrapped);
        }
        Rectangle rect = source.getRect();
        recordStampInfo("PdfPageStamp", stamp.getStampId(), null, 0, 0,
                rect != null ? rect.getWidth() : 0, rect != null ? rect.getHeight() : 0, resourceName);
    }

    /**
     * Returns stamp metadata records stored on this page.
     *
     * @return a mutable array of metadata dictionaries
     */
    public PdfArray getStampInfoRecords() {
        PdfBase existing = resolveRef(pageDict.get(OPENPDF_STAMP_INFO));
        if (existing instanceof PdfArray) {
            return (PdfArray) existing;
        }
        PdfArray records = new PdfArray();
        pageDict.set(OPENPDF_STAMP_INFO, records);
        return records;
    }

    public boolean removeStampById(int stampId) throws IOException {
        boolean removed = false;
        PdfArray records = getStampInfoRecords();
        java.util.List<String> resourceNames = new java.util.ArrayList<>();
        for (int i = records.size() - 1; i >= 0; i--) {
            PdfBase item = records.get(i);
            if (!(item instanceof PdfDictionary)) {
                continue;
            }
            PdfDictionary dict = (PdfDictionary) item;
            if (dict.getInt("StampId", Integer.MIN_VALUE) != stampId) {
                continue;
            }
            PdfBase resourceBase = dict.get("ResourceName");
            if (resourceBase instanceof PdfString) {
                resourceNames.add(((PdfString) resourceBase).getString());
            }
            records.remove(i);
            removed = true;
        }
        removed |= removeStampedContentStreams(stampId);
        for (String resourceName : resourceNames) {
            removeXObjectResource(resourceName);
        }
        return removed;
    }

    private void recordStampInfo(String type, int stampId, String text,
                                 double x, double y, double width, double height) {
        recordStampInfo(type, stampId, text, x, y, width, height, null);
    }

    /**
     * Records a stamp-tracking entry for a stamp applied through a path other
     * than {@link #addStamp} (e.g. an image stamp routed via {@code PdfFileMend}
     * so the underlying {@code /XObject} is registered). Lets the facades layer
     * keep {@code getStamps}/{@code deleteStampById} aware of such stamps
     * (PDFNEWNET-33319). {@code resourceName} is the page {@code /XObject} name
     * to drop when the stamp is deleted, or {@code null} if none.
     *
     * @param type         stamp type label (e.g. {@code "ImageStamp"})
     * @param stampId      the stamp identifier
     * @param text         the stamp text, or {@code null}
     * @param x            lower-left X in page space
     * @param y            lower-left Y in page space
     * @param width        stamp width
     * @param height       stamp height
     * @param resourceName associated {@code /XObject} resource name, or {@code null}
     */
    public void addStampInfoRecord(String type, int stampId, String text,
                                   double x, double y, double width, double height,
                                   String resourceName) {
        recordStampInfo(type, stampId, text, x, y, width, height, resourceName);
    }

    private void recordStampInfo(String type, int stampId, String text,
                                 double x, double y, double width, double height,
                                 String resourceName) {
        PdfDictionary info = new PdfDictionary();
        info.set("Type", new PdfString(type));
        info.set("StampId", PdfInteger.valueOf(stampId));
        if (text != null) {
            info.set("Text", new PdfString(text));
        }
        info.set("X", new PdfFloat(x));
        info.set("Y", new PdfFloat(y));
        info.set("Width", new PdfFloat(width));
        info.set("Height", new PdfFloat(height));
        if (resourceName != null && !resourceName.isEmpty()) {
            info.set("ResourceName", new PdfString(resourceName));
        }
        getStampInfoRecords().add(info);
    }

    private double estimateTextStampWidth(TextStamp stamp) {
        String value = stamp.getValue();
        if (value == null) {
            return 0;
        }
        double fontSize = stamp.getTextState().getFontSize();
        if (fontSize <= 0) {
            fontSize = 12;
        }
        return Math.max(fontSize, value.length() * fontSize * 0.5);
    }

    private double estimateTextStampHeight(TextStamp stamp) {
        double fontSize = stamp.getTextState().getFontSize();
        return fontSize > 0 ? fontSize * 1.2 : 14.4;
    }

    private PdfStream createTextStampFormXObject(TextStamp stamp, double width, double height) {
        PdfStream formStream = new PdfStream();
        formStream.set("Type", PdfName.of("XObject"));
        formStream.set("Subtype", PdfName.of("Form"));
        formStream.set("BBox", new Rectangle(0, 0, Math.max(width, 1.0), Math.max(height, 1.0)).toPdfArray());
        // Tag the form with the stamp id so it can be identified on read-back
        // (mirrors Aspose's /StampId marker used by stamp analysis).
        if (stamp.getStampId() != 0) {
            formStream.set("StampId", PdfInteger.valueOf(stamp.getStampId()));
        }

        ContentStreamBuilder builder = new ContentStreamBuilder();
        builder.beginText();
        String fontName = stamp.getTextState().getFontName();
        if (fontName == null || fontName.isEmpty()) {
            fontName = "Helvetica";
        }
        double fontSize = stamp.getTextState().getFontSize();
        if (fontSize <= 0) {
            fontSize = 12;
        }
        // AutoAdjustFontSizeToFitStampRectangle: shrink (or grow) the font so the
        // text fits the stamp's Width×Height. Uses the same width/height estimates
        // as the stamp-box sizing (inverting them) so the glyph run and the BBox
        // stay consistent.
        if (stamp.isAutoAdjustFontSizeToFitStampRectangle()
                && stamp.getWidth() > 0 && stamp.getHeight() > 0) {
            String v = stamp.getValue() != null ? stamp.getValue() : "";
            int len = Math.max(1, v.length());
            double widthFit = stamp.getWidth() / (len * 0.5);   // inverse of estimateTextStampWidth
            double heightFit = stamp.getHeight() / 1.2;          // inverse of estimateTextStampHeight
            double fit = Math.min(widthFit, heightFit);
            if (fit > 0) {
                fontSize = fit;
            }
        }
        String fontRes = builder.registerFont(fontName);
        builder.setFont(fontRes, fontSize);

        Color fg = stamp.getTextState().getForegroundColor();
        if (fg != null) {
            builder.setRGBFillColor(fg.getR(), fg.getG(), fg.getB());
        }

        builder.setTextMatrix(1, 0, 0, 1, 0, 0);
        builder.showText(stamp.getValue() != null ? stamp.getValue() : "");
        builder.endText();

        formStream.setDecodedData(builder.toByteArray());
        PdfDictionary resources = new PdfDictionary();
        mergeFontResources(resources, builder);
        formStream.set("Resources", resources);
        return formStream;
    }

    /**
     * Resolves the X position based on horizontal alignment.
     */
    private double resolveStampX(HorizontalAlignment align, double indent, double width, Rectangle box) {
        if (align == null) align = HorizontalAlignment.None;
        switch (align) {
            case Center: return box.getLLX() + (box.getWidth() - width) / 2;
            case Right:  return box.getLLX() + box.getWidth() - indent - width;
            default:     return box.getLLX() + indent;
        }
    }

    /**
     * Resolves the Y position based on vertical alignment.
     */
    private double resolveStampY(VerticalAlignment align, double indent, double height, Rectangle box) {
        if (align == null) align = VerticalAlignment.None;
        switch (align) {
            case Center: return box.getLLY() + (box.getHeight() - height) / 2;
            case Top:    return box.getLLY() + box.getHeight() - indent - height;
            default:     return box.getLLY() + indent;
        }
    }

    /**
     * Wraps text into lines that fit within the given width.
     * Uses an approximate character width based on the font size.
     *
     * @param text       the text to wrap
     * @param fontName   the font name (used for width estimation)
     * @param fontSize   the font size in points
     * @param availWidth the available width in points
     * @return list of text lines
     */
    private java.util.List<String> wrapText(String text, String fontName, double fontSize, double availWidth) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        if (text == null || text.isEmpty()) {
            lines.add("");
            return lines;
        }
        // Approximate average character width as 0.5 * fontSize for standard fonts
        double avgCharWidth = fontSize * 0.5;
        if (avgCharWidth <= 0) avgCharWidth = 6;
        int maxCharsPerLine = (int) (availWidth / avgCharWidth);
        if (maxCharsPerLine <= 0) maxCharsPerLine = 1;

        String[] words = text.split(" ");
        StringBuilder currentLine = new StringBuilder();
        for (String word : words) {
            if (currentLine.length() == 0) {
                currentLine.append(word);
            } else if (currentLine.length() + 1 + word.length() <= maxCharsPerLine) {
                currentLine.append(' ').append(word);
            } else {
                lines.add(currentLine.toString());
                currentLine = new StringBuilder(word);
            }
        }
        if (currentLine.length() > 0) {
            lines.add(currentLine.toString());
        }
        return lines;
    }

    /**
     * Merges font resources from a ContentStreamBuilder into this page's resources.
     */
    private void mergeFontResources(ContentStreamBuilder builder) {
        Resources res = ensureResources();
        mergeFontResources(res.getPdfDictionary(), builder);
    }

    private void mergeFontResources(PdfDictionary resDict, ContentStreamBuilder builder) {
        PdfBase fontsBase = resDict.get("Font");
        PdfDictionary fontsDict;
        if (fontsBase instanceof PdfDictionary) {
            fontsDict = (PdfDictionary) fontsBase;
        } else {
            fontsDict = new PdfDictionary();
            resDict.set(PdfName.of("Font"), fontsDict);
        }

        for (java.util.Map.Entry<String, String> entry : builder.getFontResources().entrySet()) {
            String baseFont = entry.getKey();
            String resName = entry.getValue();
            if (fontsDict.get(resName) == null) {
                PdfDictionary fontDict = new PdfDictionary();
                fontDict.set(PdfName.of("Type"), PdfName.of("Font"));
                fontDict.set(PdfName.of("Subtype"), PdfName.of("Type1"));
                fontDict.set(PdfName.of("BaseFont"), PdfName.of(baseFont));
                fontsDict.set(PdfName.of(resName), fontDict);
            }
        }
    }

    /**
     * Prepends raw content stream data before this page's existing /Contents.
     * <p>
     * If /Contents is absent, creates a new PdfStream. If /Contents exists,
     * inserts the new stream before the existing content.
     * </p>
     *
     * @param data the content stream bytes to prepend
     */
    public void prependToContentStream(byte[] data) {
        if (data == null) throw new IllegalArgumentException("Data must not be null");
        // Flush any pending cache mutations into /Contents before prepending,
        // then invalidate so the next getContents() re-parses the combined
        // content stream including the freshly prepended bytes.
        try { flushContentsIfDirty(); } catch (IOException ignored) {}
        clearContentsCache();
        PdfStream newStream = new PdfStream();
        newStream.setDecodedData(data);

        PdfBase existing = resolveRef(pageDict.get(PdfName.CONTENTS));
        if (existing == null) {
            pageDict.set(PdfName.CONTENTS, newStream);
        } else if (existing instanceof PdfStream) {
            PdfArray arr = new PdfArray();
            arr.add(newStream);
            arr.add(existing);
            pageDict.set(PdfName.CONTENTS, arr);
        } else if (existing instanceof PdfArray) {
            PdfArray arr = (PdfArray) existing;
            // Insert at beginning
            PdfArray newArr = new PdfArray();
            newArr.add(newStream);
            for (int i = 0; i < arr.size(); i++) {
                newArr.add(arr.get(i));
            }
            pageDict.set(PdfName.CONTENTS, newArr);
        }
    }

    /**
     * Appends raw content stream data to this page's /Contents.
     * <p>
     * If /Contents is absent, creates a new PdfStream. If /Contents is a PdfStream,
     * wraps the existing stream and the new stream in a PdfArray. If /Contents is
     * already a PdfArray, appends a new PdfStream to it.
     * </p>
     *
     * @param data the content stream bytes to append
     * @throws IllegalArgumentException if data is null
     */
    public void appendToContentStream(byte[] data) {
        if (data == null) {
            throw new IllegalArgumentException("Data must not be null");
        }
        // Flush any pending cache mutations into /Contents before appending,
        // then invalidate so the next getContents() re-parses the combined
        // content stream including the freshly appended bytes.
        try { flushContentsIfDirty(); } catch (IOException ignored) {}
        clearContentsCache();
        PdfStream newStream = new PdfStream();
        newStream.setDecodedData(data);

        PdfBase existing = resolveRef(pageDict.get(PdfName.CONTENTS));
        if (existing == null) {
            pageDict.set(PdfName.CONTENTS, newStream);
        } else if (existing instanceof PdfStream) {
            PdfArray arr = new PdfArray();
            arr.add(existing);
            arr.add(newStream);
            pageDict.set(PdfName.CONTENTS, arr);
        } else if (existing instanceof PdfArray) {
            ((PdfArray) existing).add(newStream);
        }
    }

    private boolean removeStampedContentStreams(int stampId) throws IOException {
        String marker = OPENPDF_STAMP_BEGIN + stampId + ":";
        PdfBase existing = resolveRef(pageDict.get(PdfName.CONTENTS));
        if (existing == null) {
            return false;
        }
        if (existing instanceof PdfStream) {
            byte[] data = ((PdfStream) existing).getDecodedData();
            if (containsStampMarker(data, marker)) {
                ((PdfStream) existing).setDecodedData(new byte[0]);
                clearContentsCache();
                return true;
            }
            return false;
        }
        if (existing instanceof PdfArray) {
            PdfArray array = (PdfArray) existing;
            PdfArray kept = new PdfArray();
            boolean removed = false;
            for (int i = 0; i < array.size(); i++) {
                PdfBase item = array.get(i);
                PdfBase resolved = resolveRef(item);
                if (resolved instanceof PdfStream
                        && containsStampMarker(((PdfStream) resolved).getDecodedData(), marker)) {
                    removed = true;
                    continue;
                }
                kept.add(item);
            }
            if (removed) {
                if (kept.size() == 0) {
                    pageDict.remove(PdfName.CONTENTS);
                } else if (kept.size() == 1) {
                    pageDict.set(PdfName.CONTENTS, kept.get(0));
                } else {
                    pageDict.set(PdfName.CONTENTS, kept);
                }
                clearContentsCache();
            }
            return removed;
        }
        return false;
    }

    private boolean containsStampMarker(byte[] data, String marker) {
        if (data == null || data.length == 0) {
            return false;
        }
        return new String(data, java.nio.charset.StandardCharsets.US_ASCII).contains(marker);
    }

    private void removeXObjectResource(String resourceName) throws IOException {
        if (resourceName == null || resourceName.isEmpty()) {
            return;
        }
        Resources resources = getResources();
        if (resources == null) {
            return;
        }
        PdfDictionary xObjects = resources.getXObjects();
        if (xObjects == null) {
            return;
        }
        xObjects.remove(PdfName.of(resourceName));
        if (xObjects.isEmpty()) {
            resources.getPdfDictionary().remove(PdfName.of("XObject"));
        }
    }

    private String createUniqueXObjectName(PdfDictionary xObjects, String prefix, int stampId) {
        String base = prefix + (stampId > 0 ? stampId : Integer.toUnsignedString(System.identityHashCode(this)));
        String candidate = base;
        int counter = 1;
        while (xObjects.get(PdfName.of(candidate)) != null) {
            counter++;
            candidate = base + "_" + counter;
        }
        return candidate;
    }

    /**
     * Installs an ExtGState carrying the stamp's constant alpha ({@code /ca} and
     * {@code /CA}) in the page's {@code /Resources/ExtGState} and returns its
     * resource name, for {@link ContentStreamBuilder#setExtGState(String)}.
     *
     * @param resources the page resources
     * @param opacity   the constant alpha in [0,1]
     * @param stampId   the stamp id (used to build a stable resource name)
     * @return the ExtGState resource name
     */
    private String installStampOpacityGState(Resources resources, double opacity, int stampId) {
        PdfDictionary extGStates = resources.getExtGState();
        if (extGStates == null) {
            extGStates = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("ExtGState"), extGStates);
        }
        String name = createUniqueXObjectName(extGStates, "GS", stampId);
        PdfDictionary gs = new PdfDictionary();
        gs.set(PdfName.of("Type"), PdfName.of("ExtGState"));
        gs.set(PdfName.of("ca"), new PdfFloat(opacity));
        gs.set(PdfName.of("CA"), new PdfFloat(opacity));
        extGStates.set(PdfName.of(name), gs);
        return name;
    }

    private byte[] wrapStampContent(byte[] content, int stampId, String type, String resourceName) {
        StringBuilder sb = new StringBuilder();
        sb.append(OPENPDF_STAMP_BEGIN).append(stampId).append(':').append(type);
        if (resourceName != null && !resourceName.isEmpty()) {
            sb.append(':').append(resourceName);
        }
        sb.append('\n');
        byte[] prefix = sb.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        byte[] suffix = (OPENPDF_STAMP_END + stampId + "\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        byte[] wrapped = new byte[prefix.length + content.length + suffix.length];
        System.arraycopy(prefix, 0, wrapped, 0, prefix.length);
        System.arraycopy(content, 0, wrapped, prefix.length, content.length);
        System.arraycopy(suffix, 0, wrapped, prefix.length + content.length, suffix.length);
        return wrapped;
    }

    private PdfStream createStampFormXObject(Document targetDocument, Page sourcePage, Rectangle sourceRect) throws IOException {
        PdfStream formStream = new PdfStream();
        formStream.set("Type", PdfName.of("XObject"));
        formStream.set("Subtype", PdfName.of("Form"));
        formStream.set("BBox", sourceRect.toPdfArray());

        PdfDictionary sourceResources = sourcePage.getResources() != null
                ? sourcePage.getResources().getPdfDictionary()
                : null;
        if (sourceResources != null) {
            PdfObjectCloner cloner = new PdfObjectCloner(targetDocument::registerImportedObject);
            PdfBase clonedResources = cloner.cloneAny(sourceResources);
            if (clonedResources instanceof PdfDictionary) {
                formStream.set("Resources", clonedResources);
            }
        }

        byte[] sourceData = readPageContentBytes(sourcePage);
        formStream.setDecodedData(sourceData != null ? sourceData : new byte[0]);
        return formStream;
    }

    private byte[] readPageContentBytes(Page sourcePage) throws IOException {
        PdfBase sourceContents = sourcePage.getRawContents();
        if (sourceContents instanceof PdfObjectReference) {
            sourceContents = ((PdfObjectReference) sourceContents).dereference();
        }
        if (sourceContents instanceof PdfStream) {
            return ((PdfStream) sourceContents).getDecodedData();
        }
        if (sourceContents instanceof PdfArray) {
            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            PdfArray arr = (PdfArray) sourceContents;
            for (int i = 0; i < arr.size(); i++) {
                PdfBase item = arr.get(i);
                if (item instanceof PdfObjectReference) {
                    try {
                        item = ((PdfObjectReference) item).dereference();
                    } catch (Exception ignored) {
                    }
                }
                if (item instanceof PdfStream) {
                    byte[] decoded = ((PdfStream) item).getDecodedData();
                    if (decoded != null) {
                        baos.write(decoded);
                    }
                }
            }
            return baos.toByteArray();
        }
        return null;
    }

    /**
     * Ensures this page has a /Resources dictionary, creating one if absent.
     *
     * @return the Resources object for this page (never null)
     */
    public Resources ensureResources() {
        Resources res = getResources();
        if (res == null) {
            PdfDictionary resDict = new PdfDictionary();
            pageDict.set(PdfName.RESOURCES, resDict);
            res = new Resources(resDict);
        }
        return res;
    }

    /**
     * Registers a Standard-14 (Type1) font on this page's {@code /Resources/Font}
     * dictionary and returns its resource name (e.g. {@code "FHelvetica"}),
     * reusing an existing entry whose {@code /BaseFont} already matches.
     * <p>
     * Intended for callers that emit text-showing operators referencing a font by
     * its resource name — for example a {@code Tf} ({@link org.aspose.pdf.operators.SelectFont})
     * operator added directly to the page's {@link OperatorCollection}. The font
     * is a non-embedded Standard-14 base font with WinAnsiEncoding (except Symbol
     * and ZapfDingbats, which use their built-in encodings). See ISO 32000-1:2008
     * §9.6.2.1.
     * </p>
     *
     * @param baseFont the Standard-14 base font name (e.g. {@code "Helvetica"},
     *                 {@code "Times-Bold"}, {@code "Courier-Oblique"})
     * @return the resource name under which the font is registered in {@code /Resources/Font}
     * @throws IllegalArgumentException if {@code baseFont} is null or empty
     */
    public String registerStandardFontResource(String baseFont) {
        if (baseFont == null || baseFont.isEmpty()) {
            throw new IllegalArgumentException("baseFont must not be null or empty");
        }
        return ArtifactSupport.ensureStandardFont(this, baseFont);
    }

    /**
     * Registers an external object (image or form) on this page's
     * {@code /Resources/XObject} sub-dictionary and returns the generated
     * resource name (ISO 32000-1:2008, §7.8.3). The caller is then expected to
     * invoke it with a {@code Do} content operator (optionally preceded by a
     * {@code cm} placement matrix).
     * <p>
     * This is the low-level primitive behind higher-level helpers such as
     * {@link #addImage(String, Rectangle)} and is exposed so adapter layers that
     * emit their own content operators (e.g. a compatibility {@code PdfCanvas})
     * can place an XObject without re-implementing resource bookkeeping. If the
     * identical stream instance is already registered its existing name is
     * reused rather than creating a duplicate entry.
     *
     * @param xobject the image or form XObject stream to register
     * @return the resource name under which the XObject was registered (without
     *         the leading slash)
     * @throws IllegalArgumentException if {@code xobject} is null
     */
    public String registerXObjectResource(PdfStream xobject) {
        if (xobject == null) {
            throw new IllegalArgumentException("xobject must not be null");
        }
        Resources resources = ensureResources();
        PdfDictionary xObjects = resources.getXObjects();
        if (xObjects == null) {
            xObjects = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("XObject"), xObjects);
        }
        // Reuse an existing registration of the same instance to avoid bloating
        // /Resources when one XObject is placed several times.
        for (PdfName key : xObjects.keySet()) {
            if (xObjects.get(key) == xobject) {
                return key.getName();
            }
        }
        String name = createUniqueXObjectName(xObjects, "Xo", 0);
        xObjects.set(PdfName.of(name), xobject);
        return name;
    }

    /**
     * Registers a graphics-state parameter dictionary on this page's
     * {@code /Resources/ExtGState} sub-dictionary and returns the generated
     * resource name (ISO 32000-1:2008, §8.4.5). The caller is expected to invoke
     * it with a {@code gs} content operator.
     * <p>
     * Exposed for the same reason as {@link #registerXObjectResource(PdfStream)}:
     * adapter layers emitting raw content operators need to attach an ExtGState
     * without duplicating resource bookkeeping. A re-registered identical
     * instance reuses its existing name.
     *
     * @param extGState the graphics-state parameter dictionary to register
     * @return the resource name under which the dictionary was registered
     *         (without the leading slash)
     * @throws IllegalArgumentException if {@code extGState} is null
     */
    public String registerExtGStateResource(PdfDictionary extGState) {
        if (extGState == null) {
            throw new IllegalArgumentException("extGState must not be null");
        }
        Resources resources = ensureResources();
        PdfDictionary gsDict = resources.getExtGState();
        if (gsDict == null) {
            gsDict = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("ExtGState"), gsDict);
        }
        for (PdfName key : gsDict.keySet()) {
            if (gsDict.get(key) == extGState) {
                return key.getName();
            }
        }
        String name = createUniqueXObjectName(gsDict, "Gs", 0);
        gsDict.set(PdfName.of(name), extGState);
        return name;
    }

    /**
     * Registers a shading dictionary (or mesh-shading stream — {@code PdfStream}
     * is a {@code PdfDictionary}) on this page's {@code /Resources/Shading}
     * sub-dictionary and returns the generated resource name (ISO 32000-1:2008,
     * §8.7.4.3). The caller is expected to invoke it with an {@code sh} content
     * operator.
     * <p>
     * Exposed for the same reason as {@link #registerXObjectResource(PdfStream)}:
     * adapter layers emitting raw content operators need to attach a shading
     * without duplicating resource bookkeeping. A re-registered identical
     * instance reuses its existing name.
     *
     * @param shading the shading dictionary or mesh stream to register
     * @return the resource name under which the shading was registered (without
     *         the leading slash)
     * @throws IllegalArgumentException if {@code shading} is null
     */
    public String registerShadingResource(PdfDictionary shading) {
        if (shading == null) {
            throw new IllegalArgumentException("shading must not be null");
        }
        Resources resources = ensureResources();
        PdfDictionary shDict = resources.getShadings();
        if (shDict == null) {
            shDict = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("Shading"), shDict);
        }
        for (PdfName key : shDict.keySet()) {
            if (shDict.get(key) == shading) {
                return key.getName();
            }
        }
        String name = createUniqueXObjectName(shDict, "Sh", 0);
        shDict.set(PdfName.of(name), shading);
        return name;
    }

    /**
     * Registers a pattern dictionary (shading pattern /PatternType 2) or tiling
     * pattern stream ({@code PdfStream} is a {@code PdfDictionary}) on this page's
     * {@code /Resources/Pattern} sub-dictionary and returns the generated
     * resource name (ISO 32000-1:2008, §8.7.3). The caller is expected to select
     * the {@code /Pattern} colour space ({@code cs}/{@code CS}) and then name the
     * pattern as the current colour ({@code scn}/{@code SCN}).
     * <p>
     * Exposed for the same reason as {@link #registerXObjectResource(PdfStream)}:
     * adapter layers emitting raw content operators need to attach a pattern
     * without duplicating resource bookkeeping. A re-registered identical
     * instance reuses its existing name.
     *
     * @param pattern the shading-pattern dictionary or tiling-pattern stream
     * @return the resource name under which the pattern was registered (without
     *         the leading slash)
     * @throws IllegalArgumentException if {@code pattern} is null
     */
    public String registerPatternResource(PdfDictionary pattern) {
        if (pattern == null) {
            throw new IllegalArgumentException("pattern must not be null");
        }
        Resources resources = ensureResources();
        PdfDictionary patDict = resources.getPatterns();
        if (patDict == null) {
            patDict = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("Pattern"), patDict);
        }
        for (PdfName key : patDict.keySet()) {
            if (patDict.get(key) == pattern) {
                return key.getName();
            }
        }
        String name = createUniqueXObjectName(patDict, "P", 0);
        patDict.set(PdfName.of(name), pattern);
        return name;
    }

    /**
     * Registers a marked-content property list on this page's
     * {@code /Resources/Properties} sub-dictionary and returns the generated
     * resource name (ISO 32000-1:2008, §14.6.2 / §7.8.3). The caller is expected
     * to reference it from a {@code BDC} operator ({@code /Tag /Name BDC}).
     * <p>
     * Exposed for the same reason as {@link #registerXObjectResource(PdfStream)}:
     * adapter layers emitting raw content operators need to attach a
     * marked-content property list (e.g. {@code /MCID}, optional-content
     * membership) by name without duplicating resource bookkeeping. A
     * re-registered identical instance reuses its existing name.
     *
     * @param properties the marked-content property dictionary to register
     * @return the resource name under which the dictionary was registered
     *         (without the leading slash)
     * @throws IllegalArgumentException if {@code properties} is null
     */
    public String registerPropertiesResource(PdfDictionary properties) {
        if (properties == null) {
            throw new IllegalArgumentException("properties must not be null");
        }
        Resources resources = ensureResources();
        PdfDictionary propsDict = resources.getProperties();
        if (propsDict == null) {
            propsDict = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("Properties"), propsDict);
        }
        for (PdfName key : propsDict.keySet()) {
            if (propsDict.get(key) == properties) {
                return key.getName();
            }
        }
        String name = createUniqueXObjectName(propsDict, "MC", 0);
        propsDict.set(PdfName.of(name), properties);
        return name;
    }

    /**
     * Registers an already-indirect marked-content property object (typically an
     * optional-content group reference from
     * {@link Document#addOptionalContentGroup(String)}) on this page's
     * {@code /Resources/Properties} and returns the generated resource name.
     * <p>
     * Unlike {@link #registerPropertiesResource(PdfDictionary)}, this stores the
     * given indirect {@code reference} verbatim rather than a dictionary, so the
     * content's {@code /OC /Name BDC} points at the very same object listed in the
     * catalog's {@code /OCProperties} — the identity a viewer keys layer
     * visibility on (ISO 32000-1:2008, §8.11.3.2). A reference already present is
     * reused.
     *
     * @param reference the indirect reference to register (e.g. an OCG)
     * @return the resource name under which it was registered (without the
     *         leading slash)
     * @throws IllegalArgumentException if {@code reference} is null
     */
    public String registerPropertiesResourceRef(
            org.aspose.pdf.engine.pdfobjects.PdfObjectReference reference) {
        if (reference == null) {
            throw new IllegalArgumentException("reference must not be null");
        }
        Resources resources = ensureResources();
        PdfDictionary propsDict = resources.getProperties();
        if (propsDict == null) {
            propsDict = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("Properties"), propsDict);
        }
        for (PdfName key : propsDict.keySet()) {
            if (propsDict.get(key) == reference) {
                return key.getName();
            }
        }
        String name = createUniqueXObjectName(propsDict, "MC", 0);
        propsDict.set(PdfName.of(name), reference);
        return name;
    }

    /**
     * Replaces the page content stream with the given operator collection.
     * <p>
     * Serializes the operators to content stream syntax and stores them
     * as a new PdfStream in the page dictionary's /Contents entry.
     * </p>
     *
     * @param operators the operator collection to set as the page content
     * @throws IOException if serialization fails
     */
    public void setContents(OperatorCollection operators) throws IOException {
        if (operators == null) {
            throw new IllegalArgumentException("Operators must not be null");
        }
        // Byte-level serialization: op.toString() routes operands through
        // US-ASCII and turns every byte >= 0x80 in literal strings into '?'
        // (same defect flushContentsIfDirty fixed in Sprint 30 — WinAnsi
        // umlauts, CID codes). writeTo preserves the exact operand bytes.
        java.io.ByteArrayOutputStream contentBytes = new java.io.ByteArrayOutputStream();
        for (Operator op : operators) {
            op.writeTo(contentBytes);
            contentBytes.write('\n');
        }
        byte[] data = contentBytes.toByteArray();
        PdfStream stream = new PdfStream();
        stream.setDecodedData(data);
        pageDict.set(PdfName.CONTENTS, stream);
        // Invalidate the cache rather than caching the caller-supplied
        // collection verbatim. The renderer (and other engine consumers)
        // dispatch on operator SUBTYPE — the cm handler applies the matrix only
        // for a ConcatenateMatrix instance, q/Q only for GSave/GRestore, etc.
        // A programmatically built list of generic Operator("cm")/Operator("q")
        // objects (e.g. from flow compaction) would therefore be SILENTLY
        // SKIPPED when rendered in-memory, while the very same content renders
        // correctly after save→reload (the parser reconstructs typed operators).
        // Dropping the cache makes the next getContents() re-parse the faithful
        // bytes we just wrote through ContentStreamParser, yielding typed,
        // render-ready operators — so in-memory render matches the saved output.
        this.contentsCache = null;
        this.contentsDirty = false;
        // We just wrote authoritative bytes from the caller's collection, so the
        // page is no longer in a degraded (undecodable-source) state.
        this.contentsDegraded = false;
    }

    /**
     * Looks up an inheritable property by walking up the /Parent chain
     * (ISO 32000-1:2008, §7.7.3.4).
     *
     * @param key the property name
     * @return the resolved value, or null if not found in the tree
     */
    private PdfBase getInheritable(PdfName key) {
        PdfDictionary current = pageDict;
        while (current != null) {
            PdfBase value = current.get(key);
            if (value != null) {
                return resolveRef(value);
            }
            PdfBase parent = current.get(PdfName.PARENT);
            parent = resolveRef(parent);
            current = (parent instanceof PdfDictionary) ? (PdfDictionary) parent : null;
        }
        return null;
    }

    /**
     * Resolves an indirect object reference. If the value is a PdfObjectReference,
     * dereferences it. Otherwise returns the value as-is.
     *
     * @param value the PDF value to resolve
     * @return the resolved value, or null
     */
    private PdfBase resolveRef(PdfBase value) {
        if (value == null) {
            return null;
        }
        if (value instanceof PdfObjectReference) {
            try {
                return ((PdfObjectReference) value).dereference();
            } catch (IOException e) {
                LOG.warning(() -> "Failed to dereference: " + e.getMessage());
                return null;
            }
        }
        return value;
    }

    /**
     * Converts a PDF value to a Rectangle if it is a PdfArray of 4 elements.
     *
     * @param value the PDF value
     * @return the Rectangle, or null
     */
    private Rectangle toRectangle(PdfBase value) {
        if (value instanceof PdfArray) {
            PdfArray array = (PdfArray) value;
            if (array.size() == 4) {
                return Rectangle.fromPdfArray(array);
            }
        }
        return null;
    }

    /**
     * Returns {@code true} if the page has no visible content (empty or absent content stream).
     * <p>
     * Examines the content stream operators and returns {@code false} if any
     * text-showing, image-drawing, or path-painting operator is found.
     * </p>
     *
     * @return {@code true} if the page appears blank
     * @throws IOException if content stream parsing fails
     */
    public boolean isBlank() throws IOException {
        PdfBase contents = pageDict.get(PdfName.CONTENTS);
        if (contents == null) return true;
        OperatorCollection ops = getContents();
        for (Operator op : ops) {
            String n = op.getName();
            if ("Tj".equals(n) || "TJ".equals(n) || "Do".equals(n) ||
                "re".equals(n) || "m".equals(n) || "l".equals(n) ||
                "f".equals(n) || "F".equals(n) || "S".equals(n) ||
                "B".equals(n) || "b".equals(n)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Replaces all occurrences of {@code searchText} with {@code replaceText}
     * in this page's content stream.
     *
     * @param searchText  the text to find
     * @param replaceText the replacement text
     * @return the number of replacements made
     * @throws IOException if content stream processing fails
     */
    public int replaceText(String searchText, String replaceText) throws IOException {
        if (searchText == null || searchText.isEmpty()) return 0;

        TextFragmentAbsorber absorber = new TextFragmentAbsorber(searchText);
        accept(absorber);

        TextFragmentCollection matches = absorber.getTextFragments();
        int count = 0;
        for (int i = 0; i < matches.size(); i++) {
            TextFragment frag = matches.get(i);
            frag.setText(replaceText);
            count++;
        }
        return count;
    }
}
