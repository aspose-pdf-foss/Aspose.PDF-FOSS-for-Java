package org.aspose.pdf.annotations;

import org.aspose.pdf.*;
import org.aspose.pdf.engine.pdfobjects.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Redaction annotation (ISO 32000-1:2008, Section 12.5.6.23, /Subtype /Redact).
 * <p>
 * A redaction annotation identifies content that is intended to be removed from
 * the document. The intent is to mark regions of a page for redaction prior to
 * actually applying the redaction (removing the content permanently).
 * </p>
 */
public class RedactionAnnotation extends MarkupAnnotation {

    private static final Logger LOG = Logger.getLogger(RedactionAnnotation.class.getName());

    /**
     * Constructs a redaction annotation from an existing PDF dictionary.
     *
     * @param dict the PDF dictionary backing this annotation
     * @param page the page this annotation belongs to
     */
    public RedactionAnnotation(PdfDictionary dict, Page page) {
        super(dict, page);
    }

    /**
     * Constructs a new redaction annotation with the given rectangle on the specified page.
     *
     * @param page the page this annotation belongs to
     * @param rect the annotation rectangle
     */
    public RedactionAnnotation(Page page, Rectangle rect) {
        super(page, rect);
        dict.set(PdfName.of("Subtype"), PdfName.of("Redact"));
    }

    /**
     * Returns the overlay text to be displayed over the redacted region after redaction is applied.
     *
     * @return the overlay text string, or null if not set
     */
    public String getOverlayText() {
        PdfBase ot = dict.get("OverlayText");
        return (ot instanceof PdfString) ? ((PdfString) ot).getString() : null;
    }

    /**
     * Sets the overlay text to be displayed over the redacted region after redaction is applied.
     *
     * @param text the overlay text string, or null to remove
     */
    public void setOverlayText(String text) {
        if (text != null) {
            dict.set(PdfName.of("OverlayText"), new PdfString(text));
        } else {
            dict.remove(PdfName.of("OverlayText"));
        }
    }

    /**
     * Returns the fill color used to paint the redacted area after applying redaction.
     * This is stored as the /IC (interior color) entry per ISO 32000.
     *
     * @return the fill color, or null if not set
     */
    public Color getFillColor() {
        PdfBase ic = dict.get("IC");
        if (ic instanceof PdfArray) {
            PdfArray arr = (PdfArray) ic;
            if (arr.size() == 3) {
                return Color.fromRgb(arr.getFloat(0, 0), arr.getFloat(1, 0), arr.getFloat(2, 0));
            }
            if (arr.size() == 1) {
                return Color.fromGray(arr.getFloat(0, 0));
            }
            if (arr.size() == 4) {
                return Color.fromCmyk(arr.getFloat(0, 0), arr.getFloat(1, 0),
                        arr.getFloat(2, 0), arr.getFloat(3, 0));
            }
        }
        return null;
    }

    /**
     * Sets the fill color used to paint the redacted area after applying redaction.
     * This is stored as the /IC (interior color) entry per ISO 32000.
     *
     * @param color the fill color, or null to remove
     */
    public void setFillColor(Color color) {
        if (color == null) {
            dict.remove(PdfName.of("IC"));
            return;
        }
        PdfArray arr = new PdfArray();
        arr.add(new PdfFloat(color.getR()));
        arr.add(new PdfFloat(color.getG()));
        arr.add(new PdfFloat(color.getB()));
        dict.set(PdfName.of("IC"), arr);
    }

    /**
     * Returns the border color of the redaction annotation.
     * This is the annotation color (/C entry) which defines the border appearance.
     *
     * @return the border color, or null if not set
     */
    public Color getBorderColor() {
        return getColor();
    }

    /**
     * Sets the border color of the redaction annotation.
     * This is the annotation color (/C entry) which defines the border appearance.
     *
     * @param color the border color, or null to remove
     */
    public void setBorderColor(Color color) {
        setColor(color);
    }

    /**
     * Returns the quad points defining the redaction region as an array of {@link Point} objects.
     *
     * @return the quad points, or null if not set
     */
    public Point[] getQuadPoint() {
        PdfBase qp = dict.get("QuadPoints");
        if (qp instanceof PdfArray) {
            PdfArray arr = (PdfArray) qp;
            int count = arr.size() / 2;
            if (count == 0) return null;
            Point[] points = new Point[count];
            for (int i = 0; i < count; i++) {
                points[i] = new Point(arr.getFloat(i * 2, 0), arr.getFloat(i * 2 + 1, 0));
            }
            return points;
        }
        return null;
    }

    /**
     * Sets the quad points defining the redaction region from an array of {@link Point} objects.
     *
     * @param points the quad points, or null to remove
     */
    public void setQuadPoint(Point[] points) {
        if (points == null) {
            dict.remove(PdfName.of("QuadPoints"));
            return;
        }
        PdfArray arr = new PdfArray();
        for (Point p : points) {
            arr.add(new PdfFloat(p.getX()));
            arr.add(new PdfFloat(p.getY()));
        }
        dict.set(PdfName.of("QuadPoints"), arr);
    }

    /**
     * Applies the redaction by removing supported content from the annotation
     * area, drawing a filled rectangle and removing the annotation from the page.
     * <p>
     * Content that cannot be securely redacted causes the operation to fail.
     * <p>
     * The operation also requires the owning document to be saved as a
     * history-free full rewrite. If the redaction cannot be applied, this
     * method throws {@link IllegalStateException} and does not report success.
     * Equivalent to {@code redact(new RedactionOptions())}, but discards the
     * result. Use that overload to learn whether an original shared form,
     * image or image soft mask may remain and expose the removed content.
     * </p>
     *
     * @throws IllegalStateException if the annotation is detached, has no
     *                               rectangle, or redaction cannot be applied
     */
    public void redact() {
        redact(new RedactionOptions());
    }

    /**
     * Applies this annotation using the requested shared-form scope.
     *
     * <p>With {@link SharedFormScope#SELECTED_PLACEMENT}, only the selected
     * placement is redacted. Other uses may retain the same content. Inspect
     * {@link RedactionResult#isSharedFormRetained()} and
     * {@link RedactionResult#isSharedImageRetained()}, and save the document
     * after processing all required placements. Independent copies of content
     * are not detected by this result.</p>
     *
     * <p>The implementation currently supports verified classes of text,
     * images, paths and forms. Supported selected-placement copies include
     * verified filled rectangles, composite text with verifiable embedded
     * glyph outlines, and directly invoked supported images. Unsupported
     * content is rejected. Shared images inside forms cannot yet be copied.
     * {@link SharedFormScope#ALL_USES} is not yet implemented and is rejected
     * before the document is changed.</p>
     *
     * @param options non-null options controlling shared forms
     * @return the affected page and whether an original shared form remains
     * @throws IllegalArgumentException if options is null
     * @throws IllegalStateException if the redaction cannot be safely applied
     * @throws UnsupportedOperationException if the requested scope is not supported
     */
    public RedactionResult redact(RedactionOptions options) {
        if (options == null) throw new IllegalArgumentException("Redaction options must not be null");
        if (options.getSharedFormScope() == SharedFormScope.ALL_USES) {
            throw new UnsupportedOperationException("Redaction of all shared form uses is not yet supported");
        }
        if (page == null) {
            throw new IllegalStateException("Cannot redact an annotation without an associated page");
        }
        Document document = page.getOwningDocument();
        if (document == null) {
            throw new IllegalStateException("Cannot redact an annotation without an owning document");
        }

        // Redaction is destructive: force the eventual save to discard all
        // previous revisions and unreachable object copies.
        document.requestSecureRewrite();
        List<org.aspose.pdf.text.TextFragment> changedFragments = new ArrayList<>();
        List<String> originalTexts = new ArrayList<>();
        List<String> replacementTexts = new ArrayList<>();
        List<ImageEdit> imageEdits = new ArrayList<>();
        List<VectorEdit> vectorEdits = new ArrayList<>();
        List<FormEdit> formEdits = new ArrayList<>();
        List<CompositeTextEdit> compositeEdits = new ArrayList<>();
        List<CompositeTextEdit> appliedComposite = new ArrayList<>();
        Map<PdfStream, List<CompositeTextEdit>> formTextProofs = new IdentityHashMap<>();
        int appliedFormEdits = 0;
        int appliedVectorEdits = 0;
        boolean retainedSharedForm = false;
        boolean retainedSharedImage = false;

        try {
            Rectangle rect = getRect();
            if (rect == null) {
                throw new IllegalStateException("Cannot redact an annotation without a rectangle");
            }
            if (!Double.isFinite(rect.getLLX()) || !Double.isFinite(rect.getLLY())
                    || !Double.isFinite(rect.getURX()) || !Double.isFinite(rect.getURY())
                    || rect.getWidth() <= 0 || rect.getHeight() <= 0) {
                throw new IllegalStateException("Cannot redact an empty or invalid rectangle");
            }
            List<Rectangle> areas = redactionAreas(rect);
            validateContentStreams(page);

            // Redaction must REMOVE the underlying text, not merely paint over it —
            // painted-over content stays extractable (and searchable), which defeats
            // the purpose of redaction (ISO 32000-1 §12.5.6.23: the content within
            // the region is to be removed). A fragment fully inside the area is
            // deleted whole; a fragment that merely overlaps it loses only the
            // characters actually covered (PDFNET_50927: redacting the ":" of
            // "Date:  13 November 2019" must keep the rest of the line).
            org.aspose.pdf.text.TextFragmentAbsorber all =
                    new org.aspose.pdf.text.TextFragmentAbsorber();
            all.visit(page);
            // Prepare all replacements before mutating any fragment. A failure
            // during discovery therefore cannot leave a partially edited page.
            for (org.aspose.pdf.text.TextFragment tf : all.getTextFragments()) {
                Rectangle fr = tf.getRectangle();
                if (fr == null) continue;
                CompositeTextEdit composite = CompositeTextEdit.prepare(page, tf, areas);
                if (composite != null) {
                    if (composite.stream != null)
                        formTextProofs.computeIfAbsent(composite.stream, ignored -> new ArrayList<>()).add(composite);
                    if (composite.changed) compositeEdits.add(composite);
                    continue;
                }
                String original = tf.getText();
                String remaining = original;
                for (Rectangle area : areas) {
                    if (!fr.isIntersect(area)) continue;
                    String part = textOutsideRedaction(tf, fr, area);
                    if (part == null) continue;
                    if (part.isEmpty()) { remaining = ""; break; }
                    if (remaining == null || part.length() != remaining.length()) {
                        remaining = "";
                        break;
                    }
                    StringBuilder combined = new StringBuilder(remaining);
                    for (int c = 0; c < part.length(); c++) {
                        if (part.charAt(c) != original.charAt(c)) combined.setCharAt(c, part.charAt(c));
                    }
                    remaining = combined.toString();
                }
                if (remaining != null && !remaining.equals(tf.getText())) {
                    changedFragments.add(tf);
                    originalTexts.add(tf.getText());
                    replacementTexts.add(remaining);
                }
            }
            java.util.Set<PdfStream> verifiedTextForms = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            java.util.Set<PdfStream> copiedTextForms = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            for (Map.Entry<PdfStream, List<CompositeTextEdit>> entry : formTextProofs.entrySet()) {
                boolean changed = false;
                for (CompositeTextEdit edit : entry.getValue()) changed |= edit.changed;
                if (isVerifiedTextOnlyForm(entry.getKey(), entry.getValue())
                        || isVerifiedMixedForm(page, entry.getKey(), entry.getValue(), areas)) {
                    verifiedTextForms.add(entry.getKey());
                }
                if (changed && !formHasSingleUse(document, entry.getKey())) {
                    int invocation = directSingleInvocation(page, entry.getKey());
                    if (invocation < 0 || !verifiedTextForms.contains(entry.getKey())) {
                        throw new UnsupportedOperationException("Secure redaction cannot verify a shared text form use");
                    }
                    for (org.aspose.pdf.text.TextFragment fragment : changedFragments) {
                        if (fragment.getSourceContentStream() == entry.getKey()) {
                            throw new UnsupportedOperationException("Mixed edits in a shared text form are not supported");
                        }
                    }
                    formEdits.add(copyVerifiedTextForm(page, invocation, entry.getKey(), entry.getValue()));
                    copiedTextForms.add(entry.getKey());
                }
            }
            for (CompositeTextEdit edit : compositeEdits) {
                if (edit.stream != null && !verifiedTextForms.contains(edit.stream))
                    throw new UnsupportedOperationException("Secure redaction cannot verify all text Form content");
            }
            // A fragment edit may replace the whole source operator. Do not mix it
            // with a glyph edit in the same operator, since neither rollback nor
            // preservation of the untouched codes could then be proved.
            for (CompositeTextEdit edit : compositeEdits) {
                for (org.aspose.pdf.text.TextFragment fragment : changedFragments) {
                    if (fragment.getSourceOperators() != edit.operators) continue;
                    int first = Math.max(0, fragment.getSourceOperatorIndex());
                    int last = Math.min(edit.operators.size() - 1, fragment.getLastSourceOperatorIndex());
                    for (int i = first; i <= last; i++) {
                        if (edit.operators.getAt(i) == edit.original)
                            throw new UnsupportedOperationException("Overlapping text edits share a content operator");
                    }
                }
            }
            for (CompositeTextEdit edit : compositeEdits) {
                if (copiedTextForms.contains(edit.stream)) continue;
                edit.apply();
                appliedComposite.add(edit);
            }
            for (int i = 0; i < changedFragments.size(); i++) {
                changedFragments.get(i).setText(replacementTexts.get(i));
            }

            // Text extraction does not see image pixels. Redacting only the
            // page content therefore leaves the original Image XObject
            // recoverable. Prepare and mutate the pixel payload itself.
            java.util.Set<PdfStream> emptiedForms = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            for (int i = 0; i < changedFragments.size(); i++) {
                PdfStream source = changedFragments.get(i).getSourceContentStream();
                if (source != null && replacementTexts.get(i).isEmpty()) emptiedForms.add(source);
            }
            imageEdits = prepareImageEdits(document, page, areas, vectorEdits, emptiedForms, formEdits, verifiedTextForms);
            if (changedFragments.isEmpty() && compositeEdits.isEmpty() && imageEdits.isEmpty()
                    && vectorEdits.isEmpty() && formEdits.isEmpty()) {
                throw new UnsupportedOperationException(
                        "Secure redaction found no supported content in areas " + areas);
            }
            for (ImageEdit edit : imageEdits) {
                edit.apply();
            }
            for (ImageEdit edit : imageEdits) {
                if (edit.copyEdit != null && (isReachableFromCatalog(document, edit.stream)
                        || (edit.softMask != null && isReachableFromCatalog(document, edit.softMask)))) {
                    retainedSharedImage = true;
                }
            }
            for (FormEdit edit : formEdits) {
                edit.apply();
                appliedFormEdits++;
            }
            for (FormEdit edit : formEdits) {
                if (edit.sharedFormRetained && isReachableFromCatalog(document, edit.stream)) {
                    retainedSharedForm = true;
                }
            }
            for (int i = vectorEdits.size() - 1; i >= 0; i--) {
                vectorEdits.get(i).apply();
                appliedVectorEdits++;
            }

            // Determine fill color (default to white if not set)
            Color fill = getFillColor();
            double r = 1.0, g = 1.0, b = 1.0;
            if (fill != null) {
                r = fill.getR();
                g = fill.getG();
                b = fill.getB();
            }

            // Build content stream operators to draw a filled rectangle
            StringBuilder sb = new StringBuilder();
            sb.append("\nq\n");
            // Set fill color
            sb.append(formatDouble(r)).append(' ')
              .append(formatDouble(g)).append(' ')
              .append(formatDouble(b)).append(" rg\n");
            // Draw rectangle
            for (Rectangle area : areas) {
                sb.append(formatDouble(area.getLLX())).append(' ')
                  .append(formatDouble(area.getLLY())).append(' ')
                  .append(formatDouble(area.getWidth())).append(' ')
                  .append(formatDouble(area.getHeight())).append(" re\nf\n");
                String overlayText = getOverlayText();
                if (overlayText != null && !overlayText.isEmpty()) {
                // Simple overlay text placement at center of rect
                double cx = area.getLLX() + area.getWidth() / 2.0;
                double cy = area.getLLY() + area.getHeight() / 2.0;
                sb.append("BT\n");
                sb.append("/Helvetica 10 Tf\n");
                sb.append("0 0 0 rg\n"); // black text
                sb.append(formatDouble(cx)).append(' ').append(formatDouble(cy)).append(" Td\n");
                sb.append('(').append(escapePdfString(overlayText)).append(") Tj\n");
                sb.append("ET\n");
                }
            }

            sb.append("Q\n");

            page.flushContentsIfDirty();
            page.appendToContentStream(sb.toString().getBytes(StandardCharsets.US_ASCII));

            // Remove the redaction annotation from the page
            page.getAnnotations().delete(this);

            LOG.fine("Redaction applied at rect " + rect);
            return new RedactionResult(page.getNumber(), retainedSharedForm, retainedSharedImage);
        } catch (Exception e) {
            for (int i = vectorEdits.size() - appliedVectorEdits; i < vectorEdits.size(); i++) {
                try {
                    vectorEdits.get(i).rollback();
                } catch (RuntimeException rollbackFailure) {
                    LOG.log(Level.SEVERE, "Failed to roll back a partial vector redaction", rollbackFailure);
                }
            }
            for (int i = appliedFormEdits - 1; i >= 0; i--) {
                try { formEdits.get(i).rollback(); }
                catch (RuntimeException rollbackFailure) {
                    LOG.log(Level.SEVERE, "Failed to roll back a partial form redaction", rollbackFailure);
                }
            }
            for (int i = imageEdits.size() - 1; i >= 0; i--) {
                try {
                    imageEdits.get(i).rollback();
                } catch (RuntimeException rollbackFailure) {
                    LOG.log(Level.SEVERE, "Failed to roll back a partial image redaction", rollbackFailure);
                }
            }
            for (int i = changedFragments.size() - 1; i >= 0; i--) {
                try {
                    changedFragments.get(i).setText(originalTexts.get(i));
                } catch (RuntimeException rollbackFailure) {
                    LOG.log(Level.SEVERE, "Failed to roll back a partial redaction", rollbackFailure);
                }
            }
            for (int i = appliedComposite.size() - 1; i >= 0; i--) {
                try { appliedComposite.get(i).rollback(); }
                catch (RuntimeException rollbackFailure) {
                    LOG.log(Level.SEVERE, "Failed to roll back composite text redaction", rollbackFailure);
                }
            }
            throw new IllegalStateException("Failed to apply secure redaction", e);
        }
    }

    /** ISO 32000-1 12.5.6.23: QuadPoints take precedence over Rect. */
    private List<Rectangle> redactionAreas(Rectangle fallback) throws IOException {
        PdfBase value = dict.get("QuadPoints");
        if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
        if (value == null) return java.util.Collections.singletonList(fallback);
        if (!(value instanceof PdfArray) || ((PdfArray) value).size() == 0
                || ((PdfArray) value).size() % 8 != 0) {
            throw new UnsupportedOperationException("Invalid redaction quadrilaterals");
        }
        PdfArray points = (PdfArray) value;
        List<Rectangle> areas = new ArrayList<>();
        for (int base = 0; base < points.size(); base += 8) {
            double[] x = new double[4], y = new double[4];
            double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < 4; i++) {
                x[i] = numberValue(points.get(base + 2 * i));
                y[i] = numberValue(points.get(base + 2 * i + 1));
                if (!Double.isFinite(x[i]) || !Double.isFinite(y[i])) {
                    throw new UnsupportedOperationException("Invalid redaction quadrilateral coordinate");
                }
                minX = Math.min(minX, x[i]); maxX = Math.max(maxX, x[i]);
                minY = Math.min(minY, y[i]); maxY = Math.max(maxY, y[i]);
            }
            if (!(maxX > minX && maxY > minY)) {
                throw new UnsupportedOperationException("Empty redaction quadrilateral");
            }
            int corners = 0;
            for (int i = 0; i < 4; i++) {
                if ((x[i] != minX && x[i] != maxX) || (y[i] != minY && y[i] != maxY)) {
                    throw new UnsupportedOperationException("Rotated redaction quadrilateral is not supported");
                }
                int corner = (x[i] == maxX ? 1 : 0) | (y[i] == maxY ? 2 : 0);
                corners |= 1 << corner;
            }
            if (corners != 15) throw new UnsupportedOperationException("Invalid redaction quadrilateral");
            areas.add(new Rectangle(minX, minY, maxX, maxY));
        }
        return areas;
    }

    /** Redaction must not proceed if Page.getContents would skip an unreadable segment. */
    private static void validateContentStreams(Page page) throws IOException {
        PdfBase contents = page.getPdfDictionary().get(PdfName.CONTENTS);
        if (contents instanceof PdfObjectReference) contents = ((PdfObjectReference) contents).dereference();
        if (contents == null) return;
        if (contents instanceof PdfStream) {
            ((PdfStream) contents).verifyCompleteContentDecoding();
            ((PdfStream) contents).getDecodedData();
            return;
        }
        if (contents instanceof PdfArray) {
            PdfArray streams = (PdfArray) contents;
            for (int i = 0; i < streams.size(); i++) {
                PdfBase stream = streams.get(i);
                if (stream instanceof PdfObjectReference) stream = ((PdfObjectReference) stream).dereference();
                if (!(stream instanceof PdfStream)) {
                    throw new UnsupportedOperationException("Secure redaction cannot inspect a content segment");
                }
                ((PdfStream) stream).verifyCompleteContentDecoding();
                ((PdfStream) stream).getDecodedData();
            }
            return;
        }
        throw new UnsupportedOperationException("Secure redaction cannot inspect page contents");
    }

    /**
     * Finds image invocations covered by the annotation and prepares their
     * pixel edits. Supports 8-bit DeviceGray/DeviceRGB and 1-bit DeviceGray
     * samples, including CCITT and JPEG streams that are rewritten with Flate.
     * Other encodings fail closed rather than leaving recoverable image data.
     */
    private static List<ImageEdit> prepareImageEdits(Document document, Page targetPage,
                                                     List<Rectangle> areas, List<VectorEdit> vectors,
                                                     java.util.Set<PdfStream> emptiedForms,
                                                     List<FormEdit> formEdits,
                                                     java.util.Set<PdfStream> verifiedTextForms) throws IOException {
        Map<PdfStream, List<ImagePlacement>> occurrences = new IdentityHashMap<>();
        List<ImagePlacement> affected = new ArrayList<>();
        for (Page page : document.getPages()) {
            ImagePlacementAbsorber absorber = new ImagePlacementAbsorber();
            page.accept(absorber);
            for (ImagePlacement placement : absorber.getImagePlacements()) {
                PdfStream stream = placement.getImage().getPdfStream();
                occurrences.computeIfAbsent(stream, ignored -> new ArrayList<>()).add(placement);
                if (page == targetPage) {
                    for (Rectangle area : areas) {
                        if (placement.getRectangle().isIntersect(area)) {
                            affected.add(placement);
                            break;
                        }
                    }
                }
            }
        }

        rejectUnsupportedDrawing(document, targetPage, areas, vectors, emptiedForms, formEdits, verifiedTextForms);
        List<ImageEdit> edits = new ArrayList<>();
        for (ImagePlacement placement : affected) {
            PdfStream stream = placement.getImage().getPdfStream();
            List<ImagePlacement> uses = occurrences.get(stream);
            ImageEdit edit = ImageEdit.prepare(placement, areas);
            boolean shared = uses == null || uses.size() != 1 || !hasSingleReachableReference(document, stream)
                    || (edit.softMask != null && !hasSingleReachableReference(document, edit.softMask));
            if (shared) {
                int index = placement.getPageContentOperatorIndex();
                if (index < 0) {
                    throw new UnsupportedOperationException(
                            "Secure redaction cannot yet copy a shared image inside a form");
                }
                edit.copyEdit = new FormEdit(stream, edit.replacement, targetPage, index,
                        edit.softMask, edit.replacementMask);
            }
            edits.add(edit);
        }
        return edits;
    }

    /** Reject content classes for which this implementation has no secure raster/edit path. */
    private static void rejectUnsupportedDrawing(Document document, Page page, List<Rectangle> areas,
                                                 List<VectorEdit> vectors, java.util.Set<PdfStream> emptiedForms,
                                                 List<FormEdit> formEdits, java.util.Set<PdfStream> verifiedTextForms)
            throws IOException {
        Matrix matrix = Matrix.IDENTITY;
        java.util.Deque<Matrix> matrices = new java.util.ArrayDeque<>();
        java.util.Deque<double[]> strokeStates = new java.util.ArrayDeque<>();
        java.util.Deque<StrokePaint> strokePaintStates = new java.util.ArrayDeque<>();
        java.util.Deque<Integer> textRenderingStates = new java.util.ArrayDeque<>();
        java.util.Deque<Double> textRiseStates = new java.util.ArrayDeque<>();
        int textRenderingMode = 0;
        double textRise = 0;
        StrokePaint strokePaint = new StrokePaint();
        double lineWidth = 1.0;
        double miterLimit = 10.0;
        PathBounds path = new PathBounds();
        Resources resources = page.getResources();
        PdfDictionary xobjects = resources == null ? null : resources.getXObjects();
        OperatorCollection contents = page.getContents();
        for (int index = 0; index < contents.size(); index++) {
            Operator op = contents.getAt(index);
            String name = op.getName();
            if ("q".equals(name)) {
                matrices.push(matrix);
                strokeStates.push(new double[]{lineWidth, miterLimit});
                strokePaintStates.push(strokePaint.copy());
                textRenderingStates.push(textRenderingMode);
                textRiseStates.push(textRise);
            } else if ("Q".equals(name)) {
                if (matrices.isEmpty()) {
                    throw new UnsupportedOperationException("Unbalanced graphics state in redaction");
                }
                matrix = matrices.pop();
                double[] saved = strokeStates.pop();
                lineWidth = saved[0];
                miterLimit = saved[1];
                strokePaint = strokePaintStates.pop();
                textRenderingMode = textRenderingStates.pop();
                textRise = textRiseStates.pop();
            } else if ("cm".equals(name)) {
                double[] values = numericOperands(op, 6);
                matrix = new Matrix(values).multiply(matrix);
            } else if ("w".equals(name)) {
                lineWidth = numericOperands(op, 1)[0];
            } else if ("Tr".equals(name)) {
                double mode = numericOperands(op, 1)[0];
                if (mode != Math.rint(mode) || mode < 0 || mode > 7)
                    throw new UnsupportedOperationException("Invalid text rendering mode");
                textRenderingMode = (int) mode;
            } else if ("Ts".equals(name)) {
                textRise = numericOperands(op, 1)[0];
            } else if ("M".equals(name)) {
                miterLimit = numericOperands(op, 1)[0];
            } else if ("J".equals(name) || "j".equals(name)) {
                double value = numericOperands(op, 1)[0];
                if (value != Math.rint(value) || value < 0 || value > 2) {
                    throw new UnsupportedOperationException("Invalid stroke style");
                }
                if ("J".equals(name)) strokePaint.cap = (int) value;
                else strokePaint.join = (int) value;
            } else if ("d".equals(name)) {
                if (op.getOperands().size() != 2 || !(op.getOperands().get(0) instanceof PdfArray)) {
                    throw new UnsupportedOperationException("Invalid stroke dash");
                }
                double phase = numberValue(op.getOperands().get(1));
                if (!Double.isFinite(phase) || phase < 0) {
                    throw new UnsupportedOperationException("Invalid stroke dash phase");
                }
                strokePaint.dashed = ((PdfArray) op.getOperands().get(0)).size() != 0;
            } else if ("G".equals(name) || "RG".equals(name) || "K".equals(name)) {
                numericOperands(op, "G".equals(name) ? 1 : "RG".equals(name) ? 3 : 4);
                strokePaint.space = null;
                strokePaint.color = new Operator(name.toLowerCase(java.util.Locale.ROOT), op.getOperands());
                strokePaint.pattern = false;
            } else if ("CS".equals(name)) {
                strokePaint.space = new Operator("cs", op.getOperands());
                strokePaint.color = null;
                strokePaint.pattern = op.getOperands().size() != 1
                        || !(op.getOperands().get(0) instanceof PdfName)
                        || "Pattern".equals(((PdfName) op.getOperands().get(0)).getName());
                if (!strokePaint.pattern && resources != null && resources.getColorSpaces() != null) {
                    PdfBase colorSpace = resources.getColorSpaces().get((PdfName) op.getOperands().get(0));
                    if (colorSpace instanceof PdfObjectReference) colorSpace = ((PdfObjectReference) colorSpace).dereference();
                    if (colorSpace instanceof PdfArray && ((PdfArray) colorSpace).size() > 0) {
                        PdfBase kind = ((PdfArray) colorSpace).get(0);
                        strokePaint.pattern = kind instanceof PdfName && "Pattern".equals(((PdfName) kind).getName());
                    }
                }
            } else if ("SC".equals(name) || "SCN".equals(name)) {
                strokePaint.color = new Operator(name.toLowerCase(java.util.Locale.ROOT), op.getOperands());
                for (PdfBase operand : op.getOperands()) {
                    if (!(operand instanceof PdfInteger) && !(operand instanceof PdfFloat)) strokePaint.pattern = true;
                }
            } else if ("gs".equals(name)) {
                if (op.getOperands().size() != 1 || !(op.getOperands().get(0) instanceof PdfName)
                        || resources == null || resources.getExtGState() == null) {
                    throw new UnsupportedOperationException("Cannot determine redaction graphics state");
                }
                PdfBase gs = resources.getExtGState().get((PdfName) op.getOperands().get(0));
                if (gs instanceof PdfObjectReference) gs = ((PdfObjectReference) gs).dereference();
                if (!(gs instanceof PdfDictionary)) {
                    throw new UnsupportedOperationException("Cannot determine redaction graphics state");
                }
                PdfDictionary state = (PdfDictionary) gs;
                if (state.get("LW") != null) lineWidth = numberValue(state.get("LW"));
                if (state.get("ML") != null) miterLimit = numberValue(state.get("ML"));
                strokePaint.apply(state);
            } else if ("m".equals(name) || "l".equals(name) || "c".equals(name)
                    || "v".equals(name) || "y".equals(name) || "re".equals(name)) {
                path.add(op, matrix, index);
            } else if ("h".equals(name)) {
                path.close(index);
            } else if ("n".equals(name)) {
                // ISO 32000-1 8.5.4: W/W* followed by n changes clipping
                // without painting the path. The path is not graphics state.
                path.clear();
            } else if ("f".equals(name) || "F".equals(name) || "f*".equals(name)) {
                List<Rectangle> hits = new ArrayList<>();
                for (Rectangle area : areas) {
                    if (path.intersects(area) && path.fillIntersects(area, "f*".equals(name))) hits.add(area);
                }
                if (!hits.isEmpty()) {
                    if (path.clipping || !path.contiguous || path.lastIndex != index - 1) {
                        throw new UnsupportedOperationException(
                                "Secure redaction refuses overlapping vector content: " + name);
                    }
                    if (hits.size() == 1 && path.count == 1 && "re".equals(contents.getAt(index - 1).getName())
                            && matrix.getB() == 0 && matrix.getC() == 0) {
                        vectors.add(VectorEdit.prepare(contents, index - 1, matrix, hits.get(0)));
                    } else {
                        vectors.add(VectorEdit.preparePath(contents, path, matrix, hits, "f*".equals(name)));
                    }
                }
                path.clear();
            } else if ("W".equals(name) || "W*".equals(name)) {
                path.clipping = true;
            } else if ("S".equals(name) || "s".equals(name) || "B".equals(name)
                    || "B*".equals(name) || "b".equals(name) || "b*".equals(name)) {
                if ("s".equals(name) || "b".equals(name) || "b*".equals(name)) {
                    path.closeForPainting();
                }
                // The Frobenius norm bounds any CTM stretch; miter limit
                // bounds joins (ISO 32000-1 8.4.3.2 and 8.4.3.5).
                double scale = Math.sqrt(matrix.getA() * matrix.getA() + matrix.getB() * matrix.getB()
                        + matrix.getC() * matrix.getC() + matrix.getD() * matrix.getD());
                double margin = lineWidth * 0.5 * Math.max(2.0, miterLimit) * scale;
                if (lineWidth <= 0 || miterLimit < 1 || !Double.isFinite(margin)) {
                    throw new UnsupportedOperationException(
                            "Secure redaction refuses overlapping or unbounded stroke: " + name
                                    + " bounds=" + path.minX + "," + path.minY + ","
                                    + path.maxX + "," + path.maxY + " margin=" + margin);
                }
                boolean hits = false;
                boolean completelyInside = false;
                for (Rectangle area : areas) {
                    Rectangle expanded = new Rectangle(area.getLLX() - margin, area.getLLY() - margin,
                            area.getURX() + margin, area.getURY() + margin);
                    boolean strokeHits = path.intersects(expanded)
                            && path.strokeIntersects(area, matrix, lineWidth, miterLimit);
                    boolean fillHits = ("B".equals(name) || "B*".equals(name)
                            || "b".equals(name) || "b*".equals(name))
                            && path.intersects(area) && path.fillIntersects(area, name.endsWith("*"));
                    hits |= strokeHits || fillHits;
                    completelyInside |= path.inside(area, margin);
                }
                if (hits) {
                    if (!path.clipping && path.contiguous && path.lastIndex == index - 1
                            && completelyInside) {
                        vectors.add(VectorEdit.removePath(contents, path));
                    } else if (!path.clipping && path.contiguous && path.lastIndex == index - 1
                            && ("S".equals(name) || "s".equals(name)) && strokePaint.canSplit()) {
                        vectors.add(VectorEdit.prepareStroke(contents, path, index, matrix, areas,
                                lineWidth, miterLimit, strokePaint));
                    } else {
                        throw new UnsupportedOperationException(
                                "Secure redaction refuses overlapping stroke: " + name);
                    }
                }
                path.clear();
            } else if ("sh".equals(name) || "BI".equals(name)) {
                throw new UnsupportedOperationException(
                        "Secure redaction refuses unsupported vector or inline-image content: " + name);
            }
            if ("Do".equals(name) && !op.getOperands().isEmpty()
                    && op.getOperands().get(0) instanceof PdfName && xobjects != null) {
                PdfBase value = xobjects.get(((PdfName) op.getOperands().get(0)).getName());
                if (value instanceof PdfObjectReference) {
                    value = ((PdfObjectReference) value).dereference();
                }
                if (value instanceof PdfStream
                        && !"Image".equals(((PdfStream) value).getNameAsString("Subtype"))) {
                    PdfStream formStream = (PdfStream) value;
                    boolean intersects = false;
                    for (Rectangle area : areas) intersects |= formMayIntersect(formStream, matrix, area);
                    boolean removeForm = intersects && formInsideRedaction(formStream, matrix, areas)
                            && !strokePaint.masked && isSelfContainedSimpleForm(formStream)
                            && formHasSingleUse(document, formStream);
                    if (removeForm) formEdits.add(new FormEdit(formStream));
                    FormEdit rectangleEdit = null;
                    if (intersects && !removeForm && !strokePaint.masked
                            && !verifiedTextForms.contains(formStream)
                            && "Form".equals(formStream.getNameAsString("Subtype"))) {
                        rectangleEdit = prepareRectangleFormEdit(document, page, index, formStream, matrix, areas);
                        if (rectangleEdit != null) formEdits.add(rectangleEdit);
                    }
                    if (!"Form".equals(formStream.getNameAsString("Subtype"))
                            || (intersects && !isImageOnlyForm(formStream, xobjects)
                                && !(textRenderingMode == 0 && textRise == 0
                                    && textFormVerticallyDisjoint(formStream, matrix, areas))
                                && !removeForm
                                && rectangleEdit == null
                                && !verifiedTextForms.contains(formStream)
                                && !(emptiedForms.contains(formStream) && isEmptyTextOnlyForm(formStream)
                                    && formHasSingleUse(document, formStream)))) {
                        throw new UnsupportedOperationException(
                                "Secure redaction refuses overlapping or unbounded Form XObject content: "
                                        + ((PdfName) op.getOperands().get(0)).getName());
                    }
                }
            }
        }
    }

    /** Rewrites verified composite glyph codes into TJ advances, preserving all other codes. */
    private static final class CompositeTextEdit {
        private final Page page;
        private final PdfStream stream;
        private final OperatorCollection operators;
        private final Operator original, replacement;
        private final boolean changed;

        private CompositeTextEdit(Page page, PdfStream stream, OperatorCollection operators, Operator original,
                                  Operator replacement, boolean changed) {
            this.page = page; this.stream = stream; this.operators = operators; this.original = original;
            this.replacement = replacement; this.changed = changed;
        }

        static CompositeTextEdit prepare(Page page, org.aspose.pdf.text.TextFragment fragment,
                                         List<Rectangle> areas) throws IOException {
            double[][] bounds = fragment.getCharacterInkXBounds();
            String decoded = fragment.getText();
            org.aspose.pdf.engine.font.PdfFont font = fragment.getSourceFont();
            if (bounds == null || decoded == null || bounds.length != decoded.length()
                    || !(font instanceof org.aspose.pdf.engine.font.Type0Font)
                    || !("Identity-H".equals(((org.aspose.pdf.engine.font.Type0Font) font).getEncodingName())
                         || "UniGB-UCS2-H".equals(((org.aspose.pdf.engine.font.Type0Font) font).getEncodingName()))
                    || fragment.getSourceOperators() == null
                    || (fragment.getSourceContentStream() == null && fragment.getSourceOperators() != page.getContents())
                    || fragment.getSourceOperatorIndex() != fragment.getLastSourceOperatorIndex()
                    || fragment.getSourceTextStart() != 0 || fragment.getSourceTextLength() != decoded.length()) return null;
            int index = fragment.getSourceOperatorIndex();
            OperatorCollection ops = fragment.getSourceOperators();
            PdfStream stream = fragment.getSourceContentStream();
            if (index < 0 || index >= ops.size()) return null;
            Operator op = ops.getAt(index);
            if ((!"Tj".equals(op.getName()) && !"TJ".equals(op.getName())) || op.getOperands().size() != 1) return null;
            PdfBase value = op.getOperands().get(0);
            if ("Tj".equals(op.getName()) && !(value instanceof PdfString)
                    || "TJ".equals(op.getName()) && !(value instanceof PdfArray)) return null;
            PdfArray input = value instanceof PdfArray ? (PdfArray) value : new PdfArray();
            if (value instanceof PdfString) input.add(value);
            java.io.ByteArrayOutputStream combined = new java.io.ByteArrayOutputStream();
            for (int i = 0; i < input.size(); i++) {
                PdfBase item = input.get(i);
                if (item instanceof PdfString) {
                    byte[] bytes = ((PdfString) item).getBytes();
                    if ((bytes.length & 1) != 0) return null;
                    combined.write(bytes, 0, bytes.length);
                } else if (!(item instanceof PdfInteger) && !(item instanceof PdfFloat)) return null;
            }
            byte[] raw = combined.toByteArray();
            if (!decoded.equals(font.decode(raw))) return null;
            double fontSize = fragment.getTextState().getFontSize();
            double spacing = fragment.getTextState().getCharacterSpacing();
            if (!Double.isFinite(fontSize) || fontSize == 0 || !Double.isFinite(spacing)) return null;
            boolean[] remove = new boolean[decoded.length()];
            boolean changed = false;
            for (int i = 0; i < remove.length; i++) {
                if (bounds[i] == null || bounds[i].length != 4) return null;
                if (Double.isNaN(bounds[i][0]) && Double.isNaN(bounds[i][1])) continue;
                if (!Double.isFinite(bounds[i][0]) || !Double.isFinite(bounds[i][1])
                        || !Double.isFinite(bounds[i][2]) || !Double.isFinite(bounds[i][3])) return null;
                for (Rectangle area : areas) {
                    if (bounds[i][3] > area.getLLY() && bounds[i][2] < area.getURY()
                            && bounds[i][1] > area.getLLX() && bounds[i][0] < area.getURX()) {
                        remove[i] = true; changed = true; break;
                    }
                }
            }
            if (!changed) {
                // Preserve the established conservative fallback for a form
                // whose approximate fragment rectangle intersects the area but
                // whose measured glyph ink does not (e.g. PDFNET_46803).
                if (stream != null) {
                    for (Rectangle area : areas)
                        if (fragment.getRectangle().isIntersect(area)) return null;
                }
                return new CompositeTextEdit(page, stream, ops, op, op, false);
            }
            PdfArray output = new PdfArray();
            int character = 0;
            for (int i = 0; i < input.size(); i++) {
                PdfBase item = input.get(i);
                if (!(item instanceof PdfString)) { output.add(item); continue; }
                byte[] bytes = ((PdfString) item).getBytes();
                java.io.ByteArrayOutputStream kept = new java.io.ByteArrayOutputStream();
                for (int j = 0; j < bytes.length; j += 2) {
                    String glyphText = font.decode(new byte[]{bytes[j], bytes[j + 1]});
                    if (glyphText == null || glyphText.isEmpty() || !decoded.startsWith(glyphText, character)) return null;
                    boolean removeGlyph = false;
                    for (int k = 0; k < glyphText.length(); k++) removeGlyph |= remove[character + k];
                    character += glyphText.length();
                    if (!removeGlyph) { kept.write(bytes[j]); kept.write(bytes[j + 1]); continue; }
                    if (kept.size() > 0) { output.add(new PdfString(kept.toByteArray())); kept.reset(); }
                    int code = ((bytes[j] & 255) << 8) | (bytes[j + 1] & 255);
                    double advance = (font.getWidth(code) * font.getWidthUnitScale() + spacing / fontSize) * 1000;
                    if (!Double.isFinite(advance)) return null;
                    output.add(new PdfFloat(-advance));
                }
                if (kept.size() > 0) output.add(new PdfString(kept.toByteArray()));
            }
            if (character != decoded.length()) return null;
            return new CompositeTextEdit(page, stream, ops, op,
                    new Operator("TJ", java.util.Collections.singletonList(output)), true);
        }

        private void replace(Operator from, Operator to) {
            for (int i = 0; i < operators.size(); i++) {
                if (operators.getAt(i) == from) {
                    if (stream == null) {
                        operators.setAt(i, to);
                        page.markContentsDirty();
                    } else {
                        java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
                        try {
                            for (Operator operator : operators) {
                                (operator == from ? to : operator).writeTo(data);
                                data.write('\n');
                            }
                        } catch (IOException e) { throw new IllegalStateException("Cannot write text Form XObject", e); }
                        operators.setAt(i, to);
                        stream.setDecodedData(data.toByteArray());
                    }
                    return;
                }
            }
            throw new IllegalStateException("Composite text operator changed during redaction");
        }
        void apply() { replace(original, replacement); }
        void rollback() { replace(replacement, original); }
    }

    /** Every nonempty text-showing operator must have a complete glyph proof. */
    private static boolean isVerifiedTextOnlyForm(PdfStream form, List<CompositeTextEdit> proofs) throws IOException {
        if (proofs.isEmpty()) return false;
        form.verifyCompleteContentDecoding();
        OperatorCollection ops = proofs.get(0).operators;
        java.util.Set<Operator> verified = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (CompositeTextEdit proof : proofs) {
            if (proof.stream != form || proof.operators != ops || !verified.add(proof.original)) return false;
        }
        PdfDictionary resources = form.getDictionary("Resources");
        if (resources == null) return false;
        for (PdfName key : resources.keySet()) {
            if (!"Font".equals(key.getName()) && !"ProcSet".equals(key.getName())
                    && !"ExtGState".equals(key.getName())) return false;
        }
        int depth = 0;
        boolean inText = false;
        for (Operator op : ops) {
            switch (op.getName()) {
                case "q": if (inText) return false; depth++; break;
                case "Q": if (inText || --depth < 0) return false; break;
                case "BT": if (inText) return false; inText = true; break;
                case "ET": if (!inText) return false; inText = false; break;
                case "Tj": case "TJ":
                    if (!inText || (!emptyTextOperands(op.getOperands()) && !verified.contains(op))) return false;
                    break;
                case "gs":
                    if (!isHarmlessTextGraphicsState(resources, op)) return false;
                    break;
                case "cm": numericOperands(op, 6); break;
                case "w": case "J": case "j": case "M": case "i": numericOperands(op, 1); break;
                case "ri":
                    if (op.getOperands().size() != 1 || !(op.getOperands().get(0) instanceof PdfName)) return false;
                    break;
                case "d":
                    if (op.getOperands().size() != 2 || !(op.getOperands().get(0) instanceof PdfArray)
                            || !Double.isFinite(numberValue(op.getOperands().get(1)))) return false;
                    for (int i = 0; i < ((PdfArray) op.getOperands().get(0)).size(); i++) {
                        if (!Double.isFinite(numberValue(((PdfArray) op.getOperands().get(0)).get(i)))) return false;
                    }
                    break;
                case "Tf": case "Tm": case "Td": case "TD": case "T*":
                case "Tc": case "Tw": case "Tz": case "TL": case "Ts": case "Tr":
                case "g": case "G": case "rg": case "RG": case "k": case "K": break;
                default: return false;
            }
        }
        return depth == 0 && !inText;
    }

    /** Accept only an explicitly neutral extended state; other states need separate proof. */
    private static boolean isHarmlessTextGraphicsState(PdfDictionary resources, Operator op) throws IOException {
        if (op.getOperands().size() != 1 || !(op.getOperands().get(0) instanceof PdfName)) return false;
        PdfDictionary states = resources.getDictionary("ExtGState");
        if (states == null) return false;
        PdfBase raw = states.get((PdfName) op.getOperands().get(0));
        if (raw instanceof PdfObjectReference) raw = ((PdfObjectReference) raw).dereference();
        if (!(raw instanceof PdfDictionary)) return false;
        for (Map.Entry<PdfName, PdfBase> entry : (PdfDictionary) raw) {
            PdfBase value = entry.getValue();
            if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
            switch (entry.getKey().getName()) {
                case "Type": if (!(value instanceof PdfName) || !"ExtGState".equals(((PdfName) value).getName())) return false; break;
                case "ca": case "CA": if (numberValue(value) != 1.0) return false; break;
                case "AIS": if (!(value instanceof PdfBoolean) || ((PdfBoolean) value).getValue()) return false; break;
                case "BM": if (!(value instanceof PdfName) || !"Normal".equals(((PdfName) value).getName())) return false; break;
                case "SMask": if (!(value instanceof PdfName) || !"None".equals(((PdfName) value).getName())) return false; break;
                case "TR2": if (!(value instanceof PdfName) || !"Default".equals(((PdfName) value).getName())) return false; break;
                default: return false;
            }
        }
        return true;
    }

    /** Proves that all nontext painting in a directly invoked form misses the redaction. */
    private static boolean isVerifiedMixedForm(Page page, PdfStream form, List<CompositeTextEdit> proofs,
                                               List<Rectangle> areas) throws IOException {
        if (proofs.isEmpty()) return false;
        form.verifyCompleteContentDecoding();
        OperatorCollection ops = proofs.get(0).operators;
        java.util.Set<Operator> verified = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (CompositeTextEdit proof : proofs)
            if (proof.stream != form || proof.operators != ops || !verified.add(proof.original)) return false;
        PdfDictionary resources = form.getDictionary("Resources");
        if (resources == null) return false;
        for (PdfName key : resources.keySet()) {
            if (!"Font".equals(key.getName()) && !"ProcSet".equals(key.getName())
                    && !"XObject".equals(key.getName())) return false;
        }
        PdfDictionary images = resources.getDictionary("XObject");
        PdfDictionary pageObjects = page.getResources().getXObjects();
        if (pageObjects == null) return false;
        Matrix pageMatrix = Matrix.IDENTITY, foundMatrix = null;
        double pageWidth = 1, pageMiter = 10, inheritedWidth = 0, inheritedMiter = 0;
        java.util.Deque<Matrix> pageMatrices = new java.util.ArrayDeque<>();
        java.util.Deque<double[]> pageStrokes = new java.util.ArrayDeque<>();
        for (Operator op : page.getContents()) {
            switch (op.getName()) {
                case "q": pageMatrices.push(pageMatrix); pageStrokes.push(new double[]{pageWidth, pageMiter}); break;
                case "Q":
                    if (pageMatrices.isEmpty()) return false;
                    pageMatrix = pageMatrices.pop(); double[] state = pageStrokes.pop();
                    pageWidth = state[0]; pageMiter = state[1]; break;
                case "cm": pageMatrix = new Matrix(numericOperands(op, 6)).multiply(pageMatrix); break;
                case "w": pageWidth = numericOperands(op, 1)[0]; break;
                case "M": pageMiter = numericOperands(op, 1)[0]; break;
                case "gs":
                    // Extended graphics state may change line width or joins.
                    // Refuse the proof unless all such state is handled.
                    return false;
                case "Do":
                    if (op.getOperands().size() != 1 || !(op.getOperands().get(0) instanceof PdfName)) return false;
                    PdfBase value = pageObjects.get((PdfName) op.getOperands().get(0));
                    if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
                    if (value == form) {
                        if (foundMatrix != null) return false;
                        foundMatrix = pageMatrix; inheritedWidth = pageWidth; inheritedMiter = pageMiter;
                    }
                    break;
                default: break;
            }
        }
        if (foundMatrix == null || !pageMatrices.isEmpty()) return false;
        PdfBase rawMatrix = form.get("Matrix");
        if (rawMatrix instanceof PdfObjectReference) rawMatrix = ((PdfObjectReference) rawMatrix).dereference();
        Matrix matrix = foundMatrix;
        if (rawMatrix != null) {
            if (!(rawMatrix instanceof PdfArray) || ((PdfArray) rawMatrix).size() != 6) return false;
            double[] values = new double[6];
            for (int i = 0; i < 6; i++) {
                values[i] = numberValue(((PdfArray) rawMatrix).get(i));
                if (!Double.isFinite(values[i])) return false;
            }
            matrix = new Matrix(values).multiply(matrix);
        }
        double width = inheritedWidth, miter = inheritedMiter;
        java.util.Deque<Matrix> matrices = new java.util.ArrayDeque<>();
        java.util.Deque<double[]> strokes = new java.util.ArrayDeque<>();
        PathBounds path = new PathBounds();
        boolean inText = false;
        for (int index = 0; index < ops.size(); index++) {
            Operator op = ops.getAt(index);
            String name = op.getName();
            switch (name) {
                case "q": if (inText) return false; matrices.push(matrix); strokes.push(new double[]{width, miter}); break;
                case "Q":
                    if (inText || matrices.isEmpty()) return false;
                    matrix = matrices.pop(); double[] saved = strokes.pop(); width = saved[0]; miter = saved[1]; break;
                case "cm": matrix = new Matrix(numericOperands(op, 6)).multiply(matrix); break;
                case "w": width = numericOperands(op, 1)[0]; break;
                case "M": miter = numericOperands(op, 1)[0]; break;
                case "J": case "j": numericOperands(op, 1); break;
                case "m": case "l": case "c": case "v": case "y": case "re": path.add(op, matrix, index); break;
                case "h": path.close(index); break;
                case "W": case "W*": path.clipping = true; break;
                case "n": path.clear(); break;
                case "f": case "F": case "f*":
                    for (Rectangle area : areas) if (path.intersects(area)) return false;
                    path.clear(); break;
                case "S": case "s":
                    double scale = Math.sqrt(matrix.getA() * matrix.getA() + matrix.getB() * matrix.getB()
                            + matrix.getC() * matrix.getC() + matrix.getD() * matrix.getD());
                    double margin = width * .5 * Math.max(2, miter) * scale;
                    if (!(width > 0) || !(miter >= 1) || !Double.isFinite(margin)) return false;
                    for (Rectangle area : areas) {
                        Rectangle expanded = new Rectangle(area.getLLX() - margin, area.getLLY() - margin,
                                area.getURX() + margin, area.getURY() + margin);
                        if (path.intersects(expanded)) return false;
                    }
                    path.clear(); break;
                case "BT": if (inText) return false; inText = true; break;
                case "ET": if (!inText) return false; inText = false; break;
                case "Tj": case "TJ":
                    if (!inText || (!emptyTextOperands(op.getOperands()) && !verified.contains(op))) return false;
                    break;
                case "Tf": case "Tm": case "Td": case "TD": case "T*":
                case "Tc": case "Tw": case "Tz": case "TL": case "Ts": case "Tr":
                case "g": case "G": case "rg": case "RG": case "k": case "K": break;
                case "Do":
                    if (images == null || op.getOperands().size() != 1 || !(op.getOperands().get(0) instanceof PdfName)) return false;
                    PdfBase value = images.get((PdfName) op.getOperands().get(0));
                    if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
                    if (!(value instanceof PdfStream) || !"Image".equals(((PdfStream) value).getNameAsString("Subtype"))) return false;
                    Rectangle bounds = matrix.transform(new Rectangle(0, 0, 1, 1));
                    if (!Double.isFinite(bounds.getLLX()) || !Double.isFinite(bounds.getLLY())
                            || !Double.isFinite(bounds.getURX()) || !Double.isFinite(bounds.getURY())) return false;
                    for (Rectangle area : areas) if (bounds.isIntersect(area)) return false;
                    break;
                default: return false;
            }
        }
        return matrices.isEmpty() && !inText;
    }

    /** A fully covered single-use form can be scrubbed if no referenced resource paints content. */
    private static boolean isSelfContainedSimpleForm(PdfStream form) throws IOException {
        form.verifyCompleteContentDecoding();
        for (PdfName key : form.keySet()) {
            switch (key.getName()) {
                case "Type": case "Subtype": case "Length": case "Filter": case "DecodeParms":
                case "BBox": case "Matrix": case "Resources": case "FormType": break;
                case "Name": if (!(form.get(key) instanceof PdfName)) return false; break;
                default: return false;
            }
        }
        PdfDictionary resources = form.getDictionary("Resources");
        if (resources == null) return false;
        for (PdfName key : resources.keySet()) {
            String name = key.getName();
            if ("ProcSet".equals(name)) continue;
            if ("XObject".equals(name)) {
                PdfDictionary objects = resources.getDictionary("XObject");
                if (objects == null || !objects.isEmpty()) return false;
            } else if ("Font".equals(name)) {
                PdfDictionary fonts = resources.getDictionary("Font");
                if (fonts == null) return false;
                for (PdfName fontName : fonts.keySet()) {
                    PdfBase value = fonts.get(fontName);
                    if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
                    if (!(value instanceof PdfDictionary)) return false;
                    PdfDictionary font = (PdfDictionary) value;
                    String baseFont = font.getNameAsString("BaseFont");
                    if (!"Type1".equals(font.getNameAsString("Subtype")) || !isStandardFont(baseFont)
                            || font.get("ToUnicode") != null || font.get("FontDescriptor") != null) return false;
                    PdfBase encoding = font.get("Encoding");
                    if (encoding != null && !(encoding instanceof PdfName)) return false;
                }
            } else return false;
        }
        boolean fillColor = false, strokeColor = false;
        java.util.Deque<boolean[]> colors = new java.util.ArrayDeque<>();
        for (Operator op : org.aspose.pdf.engine.parser.ContentStreamParser.parseToCollection(form)) {
            switch (op.getName()) {
                case "q": colors.push(new boolean[]{fillColor, strokeColor}); break;
                case "Q": if (colors.isEmpty()) return false;
                    boolean[] saved = colors.pop(); fillColor = saved[0]; strokeColor = saved[1]; break;
                case "g": numericOperands(op, 1); fillColor = true; break;
                case "rg": numericOperands(op, 3); fillColor = true; break;
                case "k": numericOperands(op, 4); fillColor = true; break;
                case "G": numericOperands(op, 1); strokeColor = true; break;
                case "RG": numericOperands(op, 3); strokeColor = true; break;
                case "K": numericOperands(op, 4); strokeColor = true; break;
                case "S": case "s": case "f": case "F": case "f*": case "B": case "B*":
                case "b": case "b*": case "Tj": case "TJ": case "'": case "\"":
                    if (!fillColor || !strokeColor) return false;
                    break;
                case "cm": case "w": case "J": case "j": case "M": case "d":
                case "m": case "l": case "c": case "v": case "y": case "h": case "re":
                case "n": case "W": case "W*":
                case "BT": case "ET": case "Tf": case "Tm": case "Td": case "TD": case "T*":
                case "Tc": case "Tw": case "Tz": case "TL": case "Ts": case "Tr": break;
                default: return false;
            }
        }
        return colors.isEmpty();
    }

    private static boolean isStandardFont(String name) {
        if (name == null) return false;
        switch (name) {
            case "Courier": case "Courier-Bold": case "Courier-Oblique": case "Courier-BoldOblique":
            case "Helvetica": case "Helvetica-Bold": case "Helvetica-Oblique": case "Helvetica-BoldOblique":
            case "Times-Roman": case "Times-Bold": case "Times-Italic": case "Times-BoldItalic":
            case "Symbol": case "ZapfDingbats": return true;
            default: return false;
        }
    }

    private static boolean formInsideRedaction(PdfStream form, Matrix caller, List<Rectangle> areas) throws IOException {
        PdfBase raw = form.get("BBox");
        if (raw instanceof PdfObjectReference) raw = ((PdfObjectReference) raw).dereference();
        if (!(raw instanceof PdfArray) || ((PdfArray) raw).size() != 4) return false;
        PdfArray bbox = (PdfArray) raw;
        double x0 = numberValue(bbox.get(0)), y0 = numberValue(bbox.get(1));
        double x1 = numberValue(bbox.get(2)), y1 = numberValue(bbox.get(3));
        if (!(x0 < x1 && y0 < y1)) return false;
        Matrix placement = caller;
        PdfBase formMatrix = form.get("Matrix");
        if (formMatrix instanceof PdfObjectReference) formMatrix = ((PdfObjectReference) formMatrix).dereference();
        if (formMatrix != null) {
            if (!(formMatrix instanceof PdfArray) || ((PdfArray) formMatrix).size() != 6) return false;
            double[] values = new double[6];
            for (int i = 0; i < 6; i++) values[i] = numberValue(((PdfArray) formMatrix).get(i));
            placement = new Matrix(values).multiply(caller);
        }
        Rectangle bounds = placement.transform(new Rectangle(x0, y0, x1, y1));
        if (!Double.isFinite(bounds.getLLX()) || !Double.isFinite(bounds.getLLY())
                || !Double.isFinite(bounds.getURX()) || !Double.isFinite(bounds.getURY())) return false;
        for (Rectangle area : areas) {
            if (bounds.getLLX() >= area.getLLX() && bounds.getLLY() >= area.getLLY()
                    && bounds.getURX() <= area.getURX() && bounds.getURY() <= area.getURY()) return true;
        }
        return false;
    }

    private static final class FormEdit {
        private final PdfStream stream;
        private final byte[] original;
        private final byte[] replacement;
        private final Page page;
        private final int invocationIndex;
        private final boolean sharedFormRetained;
        private final PdfStream replacementMaskSource;
        private final byte[] replacementMaskData;
        private PdfBase originalResources;
        private Operator originalInvocation;
        FormEdit(PdfStream stream) throws IOException { this(stream, new byte[0]); }
        FormEdit(PdfStream stream, byte[] replacement) throws IOException {
            this(stream, replacement, null, -1);
        }
        FormEdit(PdfStream stream, byte[] replacement, Page page, int invocationIndex) throws IOException {
            this(stream, replacement, page, invocationIndex, null, null);
        }
        FormEdit(PdfStream stream, byte[] replacement, Page page, int invocationIndex,
                 PdfStream replacementMaskSource, byte[] replacementMaskData) throws IOException {
            this.stream = stream; this.original = stream.getDecodedData().clone(); this.replacement = replacement;
            this.page = page; this.invocationIndex = invocationIndex; this.sharedFormRetained = page != null;
            this.replacementMaskSource = replacementMaskSource; this.replacementMaskData = replacementMaskData;
        }
        void apply() throws IOException {
            if (page == null) { stream.setDecodedData(replacement); return; }
            OperatorCollection operators = page.getContents();
            originalInvocation = operators.getAt(invocationIndex);
            if (!"Do".equals(originalInvocation.getName()) || originalInvocation.getOperands().size() != 1
                    || !(originalInvocation.getOperands().get(0) instanceof PdfName)) {
                throw new IllegalStateException("Form invocation changed during redaction");
            }
            PdfDictionary resources = new PdfDictionary(page.getResources().getPdfDictionary());
            PdfDictionary objects = new PdfDictionary(page.getResources().getXObjects());
            PdfName oldName = (PdfName) originalInvocation.getOperands().get(0);
            PdfBase existing = objects.get(oldName);
            if (existing instanceof PdfObjectReference) existing = ((PdfObjectReference) existing).dereference();
            if (existing != stream) throw new IllegalStateException("XObject resource changed during redaction");
            int suffix = 1;
            PdfName newName;
            String prefix = "Image".equals(stream.getNameAsString("Subtype")) ? "RedactedImage" : "RedactedForm";
            do { newName = PdfName.of(prefix + suffix++); } while (objects.containsKey(newName));
            PdfStream copy = new PdfStream(new PdfDictionary(stream), replacement);
            copy.remove(PdfName.of("Length"));
            copy.remove(PdfName.of("Filter"));
            copy.remove(PdfName.of("DecodeParms"));
            if (replacementMaskSource != null) {
                PdfStream mask = new PdfStream(new PdfDictionary(replacementMaskSource), replacementMaskData);
                mask.remove(PdfName.of("Length"));
                mask.remove(PdfName.of("Filter"));
                mask.remove(PdfName.of("DecodeParms"));
                copy.set(PdfName.of("SMask"), mask);
            }
            objects.set(newName, copy);
            // A nested form may inherit the page's resources and invoke the
            // same name. Keep the original entry whenever another use exists.
            boolean usedElsewhereOnPage = countFormUses(operators, page.getResources().getXObjects(), stream,
                    java.util.Collections.newSetFromMap(new IdentityHashMap<>())) > 1;
            // Patterns and extended graphics states can paint indirectly via
            // streams whose resource use is not covered by the Do traversal.
            // Retain the old name until those paths can be proved independent.
            if (resources.get("Pattern") != null || resources.get("ExtGState") != null) {
                usedElsewhereOnPage = true;
            }
            PdfDictionary pageFonts = resources.getDictionary("Font");
            if (resources.get("Font") != null && pageFonts == null) usedElsewhereOnPage = true;
            if (pageFonts != null) {
                for (Map.Entry<PdfName, PdfBase> entry : pageFonts) {
                    PdfBase value = entry.getValue();
                    if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
                    if (!(value instanceof PdfDictionary)
                            || "Type3".equals(((PdfDictionary) value).getNameAsString("Subtype"))) {
                        usedElsewhereOnPage = true;
                        break;
                    }
                }
            }
            if (!usedElsewhereOnPage) objects.remove(oldName);
            resources.set(PdfName.of("XObject"), objects);
            originalResources = page.getPdfDictionary().get(PdfName.RESOURCES);
            try {
                page.getPdfDictionary().set(PdfName.RESOURCES, resources);
                operators.setAt(invocationIndex, new Operator("Do", java.util.Collections.singletonList(newName)));
                page.markContentsDirty();
            } catch (RuntimeException e) {
                page.getPdfDictionary().set(PdfName.RESOURCES, originalResources);
                operators.setAt(invocationIndex, originalInvocation);
                page.markContentsDirty();
                throw e;
            }
        }
        void rollback() {
            if (page == null) { stream.setDecodedData(original); return; }
            page.getPdfDictionary().set(PdfName.RESOURCES, originalResources);
            try {
                page.getContents().setAt(invocationIndex, originalInvocation);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot restore form invocation", e);
            }
            page.markContentsDirty();
        }
    }

    /** Finds the single direct invocation of a target form on this page. */
    private static int directSingleInvocation(Page page, PdfStream target) throws IOException {
        PdfDictionary objects = page.getResources().getXObjects();
        if (objects == null || countFormUses(page.getContents(), objects, target,
                java.util.Collections.newSetFromMap(new IdentityHashMap<>())) != 1) return -1;
        OperatorCollection ops = page.getContents();
        for (int i = 0; i < ops.size(); i++) {
            Operator op = ops.getAt(i);
            if (!"Do".equals(op.getName()) || op.getOperands().size() != 1
                    || !(op.getOperands().get(0) instanceof PdfName)) continue;
            PdfBase value = objects.get((PdfName) op.getOperands().get(0));
            if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
            if (value == target) return i;
        }
        return -1;
    }

    /** Serializes verified edits into a new form without touching the shared source. */
    private static FormEdit copyVerifiedTextForm(Page page, int invocation, PdfStream form,
                                                 List<CompositeTextEdit> proofs) throws IOException {
        Map<Operator, Operator> replacements = new IdentityHashMap<>();
        OperatorCollection ops = proofs.get(0).operators;
        for (CompositeTextEdit proof : proofs) {
            if (proof.stream != form || proof.operators != ops || replacements.containsKey(proof.original)) {
                throw new UnsupportedOperationException("Ambiguous shared form text edits");
            }
            replacements.put(proof.original, proof.replacement);
        }
        java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
        for (Operator op : ops) {
            Operator replacement = replacements.get(op);
            (replacement == null ? op : replacement).writeTo(data);
            data.write('\n');
        }
        return new FormEdit(form, data.toByteArray(), page, invocation);
    }

    /** Rewrites verified rectangle-only form content, preserving the original operator stream on failure. */
    private static FormEdit prepareRectangleFormEdit(Document document, Page page, int invocationIndex,
                                                      PdfStream form, Matrix caller,
                                                      List<Rectangle> areas) throws IOException {
        if (areas.size() != 1 || form.get("Group") != null) return null;
        form.verifyCompleteContentDecoding();
        Matrix matrix = caller;
        PdfBase transform = form.get("Matrix");
        if (transform instanceof PdfObjectReference) transform = ((PdfObjectReference) transform).dereference();
        if (transform != null) {
            if (!(transform instanceof PdfArray) || ((PdfArray) transform).size() != 6) return null;
            double[] values = new double[6];
            for (int i = 0; i < values.length; i++) {
                values[i] = numberValue(((PdfArray) transform).get(i));
                if (!Double.isFinite(values[i])) return null;
            }
            matrix = new Matrix(values).multiply(caller);
        }
        OperatorCollection ops = org.aspose.pdf.engine.parser.ContentStreamParser.parseToCollection(form);
        java.util.Deque<Matrix> stack = new java.util.ArrayDeque<>();
        java.util.Deque<Boolean> fillStates = new java.util.ArrayDeque<>();
        boolean explicitFill = false;
        List<VectorEdit> edits = new ArrayList<>();
        int rectangle = -1;
        for (int i = 0; i < ops.size(); i++) {
            Operator op = ops.getAt(i);
            String name = op.getName();
            if (rectangle >= 0 && !"f".equals(name) && !"F".equals(name) && !"f*".equals(name)) return null;
            switch (name) {
                case "q": stack.push(matrix); fillStates.push(explicitFill); break;
                case "Q":
                    if (stack.isEmpty()) return null;
                    matrix = stack.pop(); explicitFill = fillStates.pop(); break;
                case "cm": matrix = new Matrix(numericOperands(op, 6)).multiply(matrix); break;
                case "g": numericOperands(op, 1); explicitFill = true; break;
                case "rg": numericOperands(op, 3); explicitFill = true; break;
                case "k": numericOperands(op, 4); explicitFill = true; break;
                case "G": numericOperands(op, 1); break;
                case "RG": numericOperands(op, 3); break;
                case "K": numericOperands(op, 4); break;
                case "re": numericOperands(op, 4); rectangle = i; break;
                case "f": case "F": case "f*":
                    if (rectangle < 0 || !explicitFill || matrix.getB() != 0 || matrix.getC() != 0) return null;
                    PathBounds bounds = new PathBounds();
                    bounds.add(ops.getAt(rectangle), matrix, rectangle);
                    if (bounds.intersects(areas.get(0)) && bounds.fillIntersects(areas.get(0), "f*".equals(name))) {
                        edits.add(VectorEdit.prepare(ops, rectangle, matrix, areas.get(0)));
                    }
                    rectangle = -1;
                    break;
                default: return null;
            }
        }
        if (!stack.isEmpty() || rectangle >= 0 || edits.isEmpty()) return null;
        boolean singleUse = formHasSingleUse(document, form);
        for (int i = edits.size() - 1; i >= 0; i--) edits.get(i).apply();
        java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
        for (Operator op : ops) { op.writeTo(data); data.write('\n'); }
        return singleUse ? new FormEdit(form, data.toByteArray())
                : new FormEdit(form, data.toByteArray(), page, invocationIndex);
    }

    /** Prove vertical separation using actual embedded glyph outlines, not the broad Form BBox. */
    private static boolean textFormVerticallyDisjoint(PdfStream form, Matrix caller, List<Rectangle> areas)
            throws IOException {
        form.verifyCompleteContentDecoding();
        PdfDictionary resources = form.getDictionary("Resources");
        PdfDictionary fonts = resources == null ? null : resources.getDictionary("Font");
        if (fonts == null) return false;
        Matrix placement = caller;
        PdfBase matrixValue = form.get("Matrix");
        if (matrixValue instanceof PdfObjectReference) matrixValue = ((PdfObjectReference) matrixValue).dereference();
        if (matrixValue != null) {
            if (!(matrixValue instanceof PdfArray) || ((PdfArray) matrixValue).size() != 6) return false;
            double[] values = new double[6];
            for (int i = 0; i < 6; i++) values[i] = numberValue(((PdfArray) matrixValue).get(i));
            placement = new Matrix(values).multiply(caller);
        }
        if (placement.getB() != 0 || !Double.isFinite(placement.getD()) || !Double.isFinite(placement.getF())) return false;
        org.aspose.pdf.engine.font.CIDFont font = null;
        double fontSize = 0, textY = 0, textScaleY = 0;
        boolean inText = false, positioned = false;
        int depth = 0;
        for (Operator op : org.aspose.pdf.engine.parser.ContentStreamParser.parseToCollection(form)) {
            String name = op.getName();
            switch (name) {
                case "q": if (inText) return false; depth++; break;
                case "Q": if (inText || --depth < 0) return false; font = null; positioned = false; break;
                case "BT": if (inText) return false; inText = true; positioned = false; break;
                case "ET": if (!inText) return false; inText = false; break;
                case "Tf":
                    if (!inText || op.getOperands().size() != 2 || !(op.getOperands().get(0) instanceof PdfName)) return false;
                    PdfBase value = fonts.get((PdfName) op.getOperands().get(0));
                    if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
                    if (!(value instanceof PdfDictionary)) return false;
                    org.aspose.pdf.engine.font.PdfFont loaded = org.aspose.pdf.engine.font.PdfFont.fromDictionary((PdfDictionary) value, null);
                    if (!(loaded instanceof org.aspose.pdf.engine.font.Type0Font)
                            || !"Identity-H".equals(((org.aspose.pdf.engine.font.Type0Font) loaded).getEncodingName())) return false;
                    font = ((org.aspose.pdf.engine.font.Type0Font) loaded).getDescendantFont();
                    fontSize = numberValue(op.getOperands().get(1));
                    if (font == null || !font.isType2() || !font.hasGlyphOutlines() || !Double.isFinite(fontSize)) return false;
                    break;
                case "Tm":
                    if (!inText) return false;
                    double[] tm = numericOperands(op, 6);
                    if (tm[1] != 0) return false;
                    textScaleY = tm[3]; textY = tm[5]; positioned = true;
                    break;
                case "Tj": case "TJ":
                    if (!inText || font == null || !positioned || op.getOperands().size() != 1) return false;
                    PdfBase text = op.getOperands().get(0);
                    if ("Tj".equals(name) && !(text instanceof PdfString)) return false;
                    if ("TJ".equals(name) && !(text instanceof PdfArray)) return false;
                    PdfArray strings = text instanceof PdfArray ? (PdfArray) text : new PdfArray();
                    if (text instanceof PdfString) strings.add(text);
                    for (int i = 0; i < strings.size(); i++) {
                        PdfBase item = strings.get(i);
                        if (item instanceof PdfInteger || item instanceof PdfFloat) continue;
                        if (!(item instanceof PdfString)) return false;
                        byte[] bytes = ((PdfString) item).getBytes();
                        if ((bytes.length & 1) != 0) return false;
                        for (int j = 0; j < bytes.length; j += 2) {
                            int cid = ((bytes[j] & 255) << 8) | (bytes[j + 1] & 255);
                            int glyphId = font.toGlyphId(cid);
                            if (glyphId == 0) return false;
                            java.awt.geom.GeneralPath glyph = font.glyphOutline(glyphId);
                            if (glyph == null) return false;
                            java.awt.geom.Rectangle2D bounds = glyph.getBounds2D();
                            if (bounds.isEmpty()) continue;
                            double y0 = placement.transformPoint(0, textY + textScaleY * fontSize * bounds.getMinY())[1];
                            double y1 = placement.transformPoint(0, textY + textScaleY * fontSize * bounds.getMaxY())[1];
                            if (!Double.isFinite(y0) || !Double.isFinite(y1)) return false;
                            for (Rectangle area : areas)
                                if (Math.max(y0, y1) >= area.getLLY() && Math.min(y0, y1) <= area.getURY()) return false;
                        }
                    }
                    break;
                case "Tc": case "Tw": case "Tz": numericOperands(op, 1); break;
                case "g": case "G": numericOperands(op, 1); break;
                case "rg": case "RG": numericOperands(op, 3); break;
                case "k": case "K": numericOperands(op, 4); break;
                default: return false;
            }
        }
        return depth == 0 && !inText;
    }

    /** A form whose only painted text has been removed has no remaining visible payload. */
    private static boolean isEmptyTextOnlyForm(PdfStream form) throws IOException {
        form.verifyCompleteContentDecoding();
        int depth = 0;
        for (Operator op : org.aspose.pdf.engine.parser.ContentStreamParser.parseToCollection(form)) {
            switch (op.getName()) {
                case "q": depth++; break;
                case "Q": if (--depth < 0) return false; break;
                case "BT": case "ET": case "Tf": case "Tm": case "Td": case "TD": case "T*":
                case "Tc": case "Tw": case "Tz": case "TL": case "Ts": case "Tr":
                case "g": case "G": case "rg": case "RG": case "k": case "K":
                    break;
                case "Tj": case "TJ": case "'": case "\"":
                    if (!emptyTextOperands(op.getOperands())) return false;
                    break;
                default: return false;
            }
        }
        return depth == 0;
    }

    private static boolean emptyTextOperands(List<PdfBase> operands) {
        for (PdfBase operand : operands) {
            if (operand instanceof PdfString && ((PdfString) operand).getBytes().length != 0) return false;
            if (operand instanceof PdfArray) {
                PdfArray array = (PdfArray) operand;
                for (int i = 0; i < array.size(); i++) {
                    PdfBase value = array.get(i);
                    if (value instanceof PdfString && ((PdfString) value).getBytes().length != 0) return false;
                    if (!(value instanceof PdfString) && !(value instanceof PdfInteger) && !(value instanceof PdfFloat)) return false;
                }
            } else if (!(operand instanceof PdfString) && !(operand instanceof PdfInteger) && !(operand instanceof PdfFloat)) return false;
        }
        return true;
    }

    /** Inspect invocation trees before accepting an edit to a mutable form stream. */
    private static boolean formHasSingleUse(Document document, PdfStream target) throws IOException {
        int count = 0;
        for (Page page : document.getPages()) {
            validateContentStreams(page);
            count += countFormUses(page.getContents(), page.getResources().getXObjects(), target,
                    java.util.Collections.newSetFromMap(new IdentityHashMap<>()));
            if (count > 1) return false;
        }
        return count == 1 && hasSingleReachableReference(document, target);
    }

    /** Also reject references from appearances or other catalog structures. */
    private static boolean hasSingleReachableReference(Document document, PdfStream target) throws IOException {
        java.util.Set<PdfBase> visited = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        java.util.Deque<PdfBase> pending = new java.util.ArrayDeque<>();
        pending.push(document.getCatalog());
        int references = 0;
        while (!pending.isEmpty()) {
            PdfBase item = pending.pop();
            if (item instanceof PdfObjectReference) item = ((PdfObjectReference) item).dereference();
            if (item == target) {
                if (++references > 1) return false;
                continue;
            }
            if (!(item instanceof PdfDictionary) && !(item instanceof PdfArray)) continue;
            if (!visited.add(item)) continue;
            if (visited.size() > 200000) return false;
            if (item instanceof PdfDictionary) {
                for (Map.Entry<PdfName, PdfBase> entry : (PdfDictionary) item)
                    if (entry.getValue() != null) pending.push(entry.getValue());
            } else {
                PdfArray array = (PdfArray) item;
                for (int i = 0; i < array.size(); i++) if (array.get(i) != null) pending.push(array.get(i));
            }
        }
        return references == 1;
    }

    /** Conservatively report a retained object if the reachable graph is too large to inspect. */
    private static boolean isReachableFromCatalog(Document document, PdfStream target) throws IOException {
        java.util.Set<PdfBase> visited = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        java.util.Deque<PdfBase> pending = new java.util.ArrayDeque<>();
        pending.push(document.getCatalog());
        while (!pending.isEmpty()) {
            PdfBase item = pending.pop();
            if (item instanceof PdfObjectReference) item = ((PdfObjectReference) item).dereference();
            if (item == target) return true;
            if (!(item instanceof PdfDictionary) && !(item instanceof PdfArray)) continue;
            if (!visited.add(item)) continue;
            if (visited.size() > 200000) return true;
            if (item instanceof PdfDictionary) {
                for (Map.Entry<PdfName, PdfBase> entry : (PdfDictionary) item)
                    if (entry.getValue() != null) pending.push(entry.getValue());
            } else {
                PdfArray array = (PdfArray) item;
                for (int i = 0; i < array.size(); i++) if (array.get(i) != null) pending.push(array.get(i));
            }
        }
        return false;
    }

    private static int countFormUses(OperatorCollection operators, PdfDictionary objects, PdfStream target,
                                     java.util.Set<PdfStream> active) throws IOException {
        if (objects == null) return 0;
        int count = 0;
        for (Operator op : operators) {
            if (!"Do".equals(op.getName())) continue;
            if (op.getOperands().size() != 1 || !(op.getOperands().get(0) instanceof PdfName))
                throw new UnsupportedOperationException("Invalid XObject invocation");
            PdfBase object = objects.get((PdfName) op.getOperands().get(0));
            if (object instanceof PdfObjectReference) object = ((PdfObjectReference) object).dereference();
            if (!(object instanceof PdfStream)) throw new UnsupportedOperationException("Unresolved XObject invocation");
            PdfStream stream = (PdfStream) object;
            if (stream == target) count++;
            if ("Form".equals(stream.getNameAsString("Subtype"))) {
                if (!active.add(stream)) throw new UnsupportedOperationException("Recursive Form XObject");
                try {
                    stream.verifyCompleteContentDecoding();
                    PdfDictionary res = stream.getDictionary("Resources");
                    PdfDictionary nested = res == null ? objects : res.getDictionary("XObject");
                    count += countFormUses(org.aspose.pdf.engine.parser.ContentStreamParser.parseToCollection(stream),
                            nested, target, active);
                } finally { active.remove(stream); }
            }
            if (count > 1) return count;
        }
        return count;
    }

    /** Images in these forms are collected and edited by ImagePlacementAbsorber. */
    private static boolean isImageOnlyForm(PdfStream form, PdfDictionary parentXObjects) throws IOException {
        form.verifyCompleteContentDecoding();
        PdfDictionary formResources = form.getDictionary("Resources");
        PdfDictionary images = formResources == null ? parentXObjects : formResources.getDictionary("XObject");
        if (images == null) return false;
        int depth = 0;
        boolean foundImage = false;
        for (Operator op : org.aspose.pdf.engine.parser.ContentStreamParser.parseToCollection(form)) {
            String name = op.getName();
            switch (name) {
                case "q": depth++; break;
                case "Q": if (--depth < 0) return false; break;
                case "cm": numericOperands(op, 6); break;
                case "g": case "G": case "rg": case "RG": case "k": case "K":
                    break;
                case "Do":
                    if (op.getOperands().size() != 1 || !(op.getOperands().get(0) instanceof PdfName)) return false;
                    PdfBase value = images.get((PdfName) op.getOperands().get(0));
                    if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
                    if (!(value instanceof PdfStream)
                            || !"Image".equals(((PdfStream) value).getNameAsString("Subtype"))) return false;
                    foundImage = true;
                    break;
                default:
                    return false;
            }
        }
        return depth == 0 && foundImage;
    }

    /** A form cannot paint beyond its transformed BBox (ISO 32000-1 8.10.1). */
    private static boolean formMayIntersect(PdfStream stream, Matrix matrix, Rectangle redaction)
            throws IOException {
        PdfBase bboxValue = stream.get("BBox");
        if (bboxValue instanceof PdfObjectReference) bboxValue = ((PdfObjectReference) bboxValue).dereference();
        if (!(bboxValue instanceof PdfArray) || ((PdfArray) bboxValue).size() != 4) return true;
        PdfArray bbox = (PdfArray) bboxValue;
        double x0 = numberValue(bbox.get(0)), y0 = numberValue(bbox.get(1));
        double x1 = numberValue(bbox.get(2)), y1 = numberValue(bbox.get(3));
        PdfBase transform = stream.get("Matrix");
        if (transform instanceof PdfObjectReference) transform = ((PdfObjectReference) transform).dereference();
        Matrix formMatrix = Matrix.IDENTITY;
        if (transform != null) {
            if (!(transform instanceof PdfArray) || ((PdfArray) transform).size() != 6) return true;
            double[] values = new double[6];
            for (int i = 0; i < values.length; i++) values[i] = numberValue(((PdfArray) transform).get(i));
            formMatrix = new Matrix(values);
        }
        Rectangle bounds = formMatrix.multiply(matrix).transform(new Rectangle(Math.min(x0, x1), Math.min(y0, y1),
                Math.max(x0, x1), Math.max(y0, y1)));
        if (!Double.isFinite(bounds.getLLX()) || !Double.isFinite(bounds.getLLY())
                || !Double.isFinite(bounds.getURX()) || !Double.isFinite(bounds.getURY())) return true;
        return bounds.getLLX() <= redaction.getURX() && bounds.getURX() >= redaction.getLLX()
                && bounds.getLLY() <= redaction.getURY() && bounds.getURY() >= redaction.getLLY();
    }

    private static double[] numericOperands(Operator op, int expected) throws IOException {
        if (op.getOperands().size() != expected) {
            throw new UnsupportedOperationException("Invalid drawing operator: " + op.getName());
        }
        double[] result = new double[expected];
        for (int i = 0; i < expected; i++) {
            PdfBase value = op.getOperands().get(i);
            result[i] = numberValue(value);
            if (!Double.isFinite(result[i])) {
                throw new UnsupportedOperationException("Non-finite drawing operand: " + op.getName());
            }
        }
        return result;
    }

    private static double numberValue(PdfBase value) throws IOException {
        if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
        if (value instanceof PdfInteger) return ((PdfInteger) value).longValue();
        if (value instanceof PdfFloat) return ((PdfFloat) value).doubleValue();
        throw new UnsupportedOperationException("Invalid drawing number");
    }

    /** State required to convert a simple stroke into an equivalent filled outline. */
    private static final class StrokePaint {
        private int cap;
        private int join;
        private boolean dashed;
        private boolean pattern;
        private boolean masked;
        private boolean strokeOverprint;
        private boolean fillOverprint;
        private double strokeAlpha = 1;
        private double fillAlpha = 1;
        private Operator space;
        private Operator color = new Operator("g", java.util.Collections.singletonList(PdfInteger.ZERO));

        private StrokePaint copy() {
            StrokePaint result = new StrokePaint();
            result.cap = cap; result.join = join; result.dashed = dashed; result.pattern = pattern;
            result.masked = masked; result.strokeOverprint = strokeOverprint; result.fillOverprint = fillOverprint;
            result.strokeAlpha = strokeAlpha; result.fillAlpha = fillAlpha;
            result.space = space; result.color = color;
            return result;
        }

        private void apply(PdfDictionary gs) throws IOException {
            if (gs.get("LC") != null) cap = style(gs.get("LC"));
            if (gs.get("LJ") != null) join = style(gs.get("LJ"));
            if (gs.get("CA") != null) strokeAlpha = numberValue(gs.get("CA"));
            if (gs.get("ca") != null) fillAlpha = numberValue(gs.get("ca"));
            if (gs.get("OP") != null) strokeOverprint = booleanValue(gs.get("OP"));
            if (gs.get("op") != null) fillOverprint = booleanValue(gs.get("op"));
            if (gs.get("SMask") != null) {
                PdfBase value = gs.get("SMask");
                if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
                masked = !(value instanceof PdfName && "None".equals(((PdfName) value).getName()));
            }
            if (gs.get("D") != null) {
                PdfBase value = gs.get("D");
                if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
                if (!(value instanceof PdfArray) || ((PdfArray) value).size() != 2
                        || !(((PdfArray) value).get(0) instanceof PdfArray)) dashed = true;
                else dashed = ((PdfArray) ((PdfArray) value).get(0)).size() != 0;
            }
        }

        private static int style(PdfBase value) throws IOException {
            double number = numberValue(value);
            if (number != Math.rint(number) || number < 0 || number > 2) {
                throw new UnsupportedOperationException("Invalid stroke style");
            }
            return (int) number;
        }

        private static boolean booleanValue(PdfBase value) throws IOException {
            if (value instanceof PdfObjectReference) value = ((PdfObjectReference) value).dereference();
            if (!(value instanceof PdfBoolean)) throw new UnsupportedOperationException("Invalid overprint state");
            return ((PdfBoolean) value).getValue();
        }

        private boolean canSplit() {
            return !dashed && !pattern && !masked && !strokeOverprint && !fillOverprint
                    && color != null && Double.isFinite(strokeAlpha) && strokeAlpha >= 0
                    && strokeAlpha <= 1 && strokeAlpha == fillAlpha;
        }
    }

    /** Conservative bounds include all Bézier control points (ISO 32000-1 8.5.2). */
    private static final class PathBounds {
        private double minX = Double.POSITIVE_INFINITY;
        private double minY = Double.POSITIVE_INFINITY;
        private double maxX = Double.NEGATIVE_INFINITY;
        private double maxY = Double.NEGATIVE_INFINITY;
        private int count;
        private boolean clipping;
        private int firstIndex = -1;
        private int lastIndex = -1;
        private boolean contiguous = true;
        private java.awt.geom.Path2D.Double shape = new java.awt.geom.Path2D.Double();

        private void add(Operator op, Matrix matrix, int index) throws IOException {
            count++;
            recordIndex(index);
            String name = op.getName();
            int count = "c".equals(name) ? 6 :
                    ("v".equals(name) || "y".equals(name) || "re".equals(name) ? 4 : 2);
            double[] values = numericOperands(op, count);
            if ("re".equals(name)) {
                double x = values[0], y = values[1], w = values[2], h = values[3];
                point(matrix, x, y);
                point(matrix, x + w, y);
                point(matrix, x, y + h);
                point(matrix, x + w, y + h);
                double[] p0 = matrix.transformPoint(x, y), p1 = matrix.transformPoint(x + w, y);
                double[] p2 = matrix.transformPoint(x + w, y + h), p3 = matrix.transformPoint(x, y + h);
                shape.moveTo(p0[0], p0[1]);
                shape.lineTo(p1[0], p1[1]);
                shape.lineTo(p2[0], p2[1]);
                shape.lineTo(p3[0], p3[1]);
                shape.closePath();
            } else {
                for (int i = 0; i < values.length; i += 2) {
                    point(matrix, values[i], values[i + 1]);
                }
                double[] p = matrix.transformPoint(values[0], values[1]);
                if ("m".equals(name)) {
                    shape.moveTo(p[0], p[1]);
                } else {
                    java.awt.geom.Point2D current = shape.getCurrentPoint();
                    if (current == null) throw new UnsupportedOperationException("Invalid PDF path");
                    if ("l".equals(name)) {
                        shape.lineTo(p[0], p[1]);
                    } else if ("c".equals(name)) {
                        double[] p1 = matrix.transformPoint(values[2], values[3]);
                        double[] p2 = matrix.transformPoint(values[4], values[5]);
                        shape.curveTo(p[0], p[1], p1[0], p1[1], p2[0], p2[1]);
                    } else if ("v".equals(name)) {
                        double[] end = matrix.transformPoint(values[2], values[3]);
                        shape.curveTo(current.getX(), current.getY(), p[0], p[1], end[0], end[1]);
                    } else if ("y".equals(name)) {
                        double[] end = matrix.transformPoint(values[2], values[3]);
                        shape.curveTo(p[0], p[1], end[0], end[1], end[0], end[1]);
                    }
                }
            }
        }

        private void close(int index) {
            if (shape.getCurrentPoint() == null) throw new UnsupportedOperationException("Invalid PDF path");
            shape.closePath();
            count++;
            recordIndex(index);
        }

        private void closeForPainting() {
            if (shape.getCurrentPoint() == null) throw new UnsupportedOperationException("Invalid PDF path");
            shape.closePath();
        }

        private void recordIndex(int index) {
            if (firstIndex < 0) firstIndex = index;
            if (lastIndex >= 0 && index != lastIndex + 1) contiguous = false;
            lastIndex = index;
        }

        private void point(Matrix matrix, double x, double y) {
            double[] p = matrix.transformPoint(x, y);
            if (!Double.isFinite(p[0]) || !Double.isFinite(p[1])) {
                throw new UnsupportedOperationException("Invalid transformed drawing coordinates");
            }
            minX = Math.min(minX, p[0]);
            minY = Math.min(minY, p[1]);
            maxX = Math.max(maxX, p[0]);
            maxY = Math.max(maxY, p[1]);
        }

        private boolean intersects(Rectangle rect) {
            return minX <= rect.getURX() && maxX >= rect.getLLX()
                    && minY <= rect.getURY() && maxY >= rect.getLLY();
        }

        private boolean fillIntersects(Rectangle rect, boolean evenOdd) {
            // ISO 32000-1 8.5.3.3: the fill rule, not the control-point
            // bounding box, determines which part of the path is painted.
            java.awt.geom.Path2D.Double fill = (java.awt.geom.Path2D.Double) shape.clone();
            fill.setWindingRule(evenOdd ? java.awt.geom.Path2D.WIND_EVEN_ODD
                    : java.awt.geom.Path2D.WIND_NON_ZERO);
            java.awt.geom.Area painted = new java.awt.geom.Area(fill);
            return painted.intersects(rect.getLLX() - 1e-7, rect.getLLY() - 1e-7,
                    rect.getWidth() + 2e-7, rect.getHeight() + 2e-7);
        }

        private boolean inside(Rectangle rect, double margin) {
            return minX - margin >= rect.getLLX() && maxX + margin <= rect.getURX()
                    && minY - margin >= rect.getLLY() && maxY + margin <= rect.getURY();
        }

        private boolean strokeIntersects(Rectangle rect, Matrix matrix, double width, double miter) {
            // A solid square-capped stroke covers dashed, butt and round caps.
            // Union miter and round joins so neither join style is underestimated.
            Matrix inverse;
            try {
                inverse = matrix.reverse();
            } catch (IllegalStateException e) {
                throw new UnsupportedOperationException("Secure redaction cannot bound stroke", e);
            }
            if (width > Float.MAX_VALUE / 2 || miter > Float.MAX_VALUE / 2) {
                throw new UnsupportedOperationException("Secure redaction cannot bound stroke");
            }
            java.awt.geom.AffineTransform toUser = new java.awt.geom.AffineTransform(
                    inverse.getA(), inverse.getB(), inverse.getC(), inverse.getD(), inverse.getE(), inverse.getF());
            java.awt.geom.AffineTransform toPage = new java.awt.geom.AffineTransform(
                    matrix.getA(), matrix.getB(), matrix.getC(), matrix.getD(), matrix.getE(), matrix.getF());
            java.awt.Shape userPath = toUser.createTransformedShape(shape);
            float w = (float) (width * 1.00001 + 1e-7);
            float m = (float) (miter * 1.00001 + 1e-5);
            java.awt.BasicStroke mitred = new java.awt.BasicStroke(w, java.awt.BasicStroke.CAP_SQUARE,
                    java.awt.BasicStroke.JOIN_MITER, m);
            java.awt.BasicStroke rounded = new java.awt.BasicStroke(w, java.awt.BasicStroke.CAP_SQUARE,
                    java.awt.BasicStroke.JOIN_ROUND, m);
            java.awt.geom.Area painted = new java.awt.geom.Area(toPage.createTransformedShape(
                    mitred.createStrokedShape(userPath)));
            painted.add(new java.awt.geom.Area(toPage.createTransformedShape(rounded.createStrokedShape(userPath))));
            return painted.intersects(rect.getLLX() - 1e-7, rect.getLLY() - 1e-7,
                    rect.getWidth() + 2e-7, rect.getHeight() + 2e-7);
        }

        private void clear() {
            minX = minY = Double.POSITIVE_INFINITY;
            maxX = maxY = Double.NEGATIVE_INFINITY;
            count = 0;
            clipping = false;
            firstIndex = lastIndex = -1;
            contiguous = true;
            shape = new java.awt.geom.Path2D.Double();
        }
    }

    /** Replaces a path with geometry that excludes every redacted region. */
    private static final class VectorEdit {
        private final OperatorCollection contents;
        private final int index;
        private final List<Operator> original;
        private final List<Operator> replacement;

        private VectorEdit(OperatorCollection contents, int index, int originalCount, List<Operator> replacement) {
            this.contents = contents;
            this.index = index;
            this.original = new ArrayList<>();
            for (int i = 0; i < originalCount; i++) this.original.add(contents.getAt(index + i));
            this.replacement = replacement;
        }

        private static VectorEdit prepare(OperatorCollection contents, int index, Matrix matrix,
                                          Rectangle redaction) throws IOException {
            if (matrix.getB() != 0 || matrix.getC() != 0) {
                throw new UnsupportedOperationException("Secure redaction cannot split a rotated rectangle");
            }
            double[] v = numericOperands(contents.getAt(index), 4);
            double x0 = Math.min(v[0], v[0] + v[2]), x1 = Math.max(v[0], v[0] + v[2]);
            double y0 = Math.min(v[1], v[1] + v[3]), y1 = Math.max(v[1], v[1] + v[3]);
            Rectangle cut;
            try {
                cut = matrix.reverse().transform(redaction);
            } catch (IllegalStateException e) {
                throw new UnsupportedOperationException("Secure redaction cannot invert rectangle matrix", e);
            }
            double l = Math.max(x0, cut.getLLX()), r = Math.min(x1, cut.getURX());
            double b = Math.max(y0, cut.getLLY()), t = Math.min(y1, cut.getURY());
            if (!(l < r && b < t)) {
                throw new UnsupportedOperationException("Secure redaction cannot bound rectangle intersection");
            }
            List<Operator> replacement = new ArrayList<>();
            addRectangle(replacement, x0, y0, l, y1);
            addRectangle(replacement, r, y0, x1, y1);
            addRectangle(replacement, l, y0, r, b);
            addRectangle(replacement, l, t, r, y1);
            if (replacement.isEmpty()) replacement.add(new Operator("n"));
            return new VectorEdit(contents, index, 1, replacement);
        }

        private static VectorEdit removePath(OperatorCollection contents, PathBounds path) {
            return new VectorEdit(contents, path.firstIndex, path.lastIndex - path.firstIndex + 1,
                    java.util.Collections.singletonList(new Operator("n")));
        }

        private static VectorEdit preparePath(OperatorCollection contents, PathBounds path, Matrix matrix,
                                              List<Rectangle> areas, boolean evenOdd) {
            java.awt.geom.Path2D.Double fill = (java.awt.geom.Path2D.Double) path.shape.clone();
            fill.setWindingRule(evenOdd ? java.awt.geom.Path2D.WIND_EVEN_ODD
                    : java.awt.geom.Path2D.WIND_NON_ZERO);
            java.awt.geom.Area visible = new java.awt.geom.Area(fill);
            for (Rectangle area : areas) {
                visible.subtract(new java.awt.geom.Area(new java.awt.geom.Rectangle2D.Double(
                        area.getLLX(), area.getLLY(), area.getWidth(), area.getHeight())));
            }
            List<Operator> replacement = areaOperators(visible, matrix);
            if (replacement.isEmpty()) replacement.add(new Operator("n"));
            return new VectorEdit(contents, path.firstIndex, path.lastIndex - path.firstIndex + 1, replacement);
        }

        private static VectorEdit prepareStroke(OperatorCollection contents, PathBounds path, int paintIndex,
                                                Matrix matrix, List<Rectangle> areas, double width,
                                                double miter, StrokePaint paint) {
            Matrix inverse;
            try {
                inverse = matrix.reverse();
            } catch (IllegalStateException e) {
                throw new UnsupportedOperationException("Secure redaction cannot invert stroke matrix", e);
            }
            if (width > Float.MAX_VALUE || miter > Float.MAX_VALUE) {
                throw new UnsupportedOperationException("Secure redaction cannot represent stroke");
            }
            java.awt.geom.AffineTransform toUser = new java.awt.geom.AffineTransform(
                    inverse.getA(), inverse.getB(), inverse.getC(), inverse.getD(), inverse.getE(), inverse.getF());
            java.awt.geom.AffineTransform toPage = new java.awt.geom.AffineTransform(
                    matrix.getA(), matrix.getB(), matrix.getC(), matrix.getD(), matrix.getE(), matrix.getF());
            java.awt.BasicStroke stroke = new java.awt.BasicStroke((float) width, paint.cap, paint.join, (float) miter);
            java.awt.geom.Area visible = new java.awt.geom.Area(toPage.createTransformedShape(
                    stroke.createStrokedShape(toUser.createTransformedShape(path.shape))));
            for (Rectangle area : areas) {
                visible.subtract(new java.awt.geom.Area(new java.awt.geom.Rectangle2D.Double(
                        area.getLLX(), area.getLLY(), area.getWidth(), area.getHeight())));
            }
            List<Operator> replacement = new ArrayList<>();
            replacement.add(new Operator("q"));
            if (paint.space != null) replacement.add(paint.space);
            replacement.add(paint.color);
            replacement.addAll(areaOperators(visible, matrix));
            replacement.add(new Operator("f"));
            replacement.add(new Operator("Q"));
            return new VectorEdit(contents, path.firstIndex, paintIndex - path.firstIndex + 1, replacement);
        }

        private static List<Operator> areaOperators(java.awt.geom.Area visible, Matrix matrix) {
            Matrix inverse;
            try {
                inverse = matrix.reverse();
            } catch (IllegalStateException e) {
                throw new UnsupportedOperationException("Secure redaction cannot invert path matrix", e);
            }
            java.awt.geom.AffineTransform transform = new java.awt.geom.AffineTransform(
                    inverse.getA(), inverse.getB(), inverse.getC(), inverse.getD(), inverse.getE(), inverse.getF());
            java.awt.geom.PathIterator iterator = visible.getPathIterator(transform);
            double[] p = new double[6];
            double currentX = 0, currentY = 0, startX = 0, startY = 0;
            List<Operator> replacement = new ArrayList<>();
            while (!iterator.isDone()) {
                int type = iterator.currentSegment(p);
                for (int i = 0; i < (type == java.awt.geom.PathIterator.SEG_CUBICTO ? 6
                        : type == java.awt.geom.PathIterator.SEG_QUADTO ? 4
                        : type == java.awt.geom.PathIterator.SEG_CLOSE ? 0 : 2); i++) {
                    if (!Double.isFinite(p[i])) throw new UnsupportedOperationException("Invalid redacted path");
                }
                switch (type) {
                    case java.awt.geom.PathIterator.SEG_MOVETO:
                        replacement.add(new org.aspose.pdf.operators.MoveTo(p[0], p[1]));
                        currentX = startX = p[0]; currentY = startY = p[1];
                        break;
                    case java.awt.geom.PathIterator.SEG_LINETO:
                        replacement.add(new org.aspose.pdf.operators.LineTo(p[0], p[1]));
                        currentX = p[0]; currentY = p[1];
                        break;
                    case java.awt.geom.PathIterator.SEG_CUBICTO:
                        replacement.add(new org.aspose.pdf.operators.CurveTo(p[0], p[1], p[2], p[3], p[4], p[5]));
                        currentX = p[4]; currentY = p[5];
                        break;
                    case java.awt.geom.PathIterator.SEG_QUADTO:
                        replacement.add(new org.aspose.pdf.operators.CurveTo(
                                currentX + 2 * (p[0] - currentX) / 3,
                                currentY + 2 * (p[1] - currentY) / 3,
                                p[2] + 2 * (p[0] - p[2]) / 3,
                                p[3] + 2 * (p[1] - p[3]) / 3, p[2], p[3]));
                        currentX = p[2]; currentY = p[3];
                        break;
                    case java.awt.geom.PathIterator.SEG_CLOSE:
                        replacement.add(new org.aspose.pdf.operators.ClosePath());
                        currentX = startX; currentY = startY;
                        break;
                    default:
                        throw new UnsupportedOperationException("Unsupported redacted path segment");
                }
                iterator.next();
            }
            return replacement;
        }

        private static void addRectangle(List<Operator> result, double x0, double y0, double x1, double y1) {
            if (x1 > x0 && y1 > y0) {
                result.add(new org.aspose.pdf.operators.Re(x0, y0, x1 - x0, y1 - y0));
            }
        }

        private void apply() {
            for (int i = 0; i < original.size(); i++) contents.delete(index + 1);
            for (int i = 0; i < replacement.size(); i++) contents.insert(index + i + 1, replacement.get(i));
        }

        private void rollback() {
            for (int i = 0; i < replacement.size(); i++) contents.delete(index + 1);
            for (int i = 0; i < original.size(); i++) contents.insert(index + i + 1, original.get(i));
        }
    }

    private static final class ImageEdit {
        private final PdfStream stream;
        private final byte[] original;
        private final byte[] replacement;
        private final PdfStream softMask;
        private final byte[] originalMask;
        private final byte[] replacementMask;
        private final PdfBase originalFilter;
        private final PdfBase originalParameters;
        private final byte[] originalEncoded;
        private final boolean originalPending;
        private final boolean changeFilter;
        private FormEdit copyEdit;
        private boolean applied;

        private ImageEdit(PdfStream stream, byte[] original, byte[] replacement,
                          PdfStream softMask, byte[] originalMask, byte[] replacementMask,
                          boolean changeFilter) {
            this.stream = stream;
            this.original = original;
            this.replacement = replacement;
            this.softMask = softMask;
            this.originalMask = originalMask;
            this.replacementMask = replacementMask;
            this.originalFilter = stream.get("Filter");
            this.originalParameters = stream.get("DecodeParms");
            this.originalPending = stream.hasPendingDecodedData();
            this.originalEncoded = originalPending ? null : stream.getEncodedData();
            this.changeFilter = changeFilter;
        }

        private static ImageEdit prepare(ImagePlacement placement, List<Rectangle> areas)
                throws IOException {
            PdfStream stream = placement.getImage().getPdfStream();
            int width = stream.getInt("Width", 0);
            int height = stream.getInt("Height", 0);
            boolean stencil = placement.getImage().isImageMask();
            int bpc = stream.getInt("BitsPerComponent", stencil ? 1 : 8);
            if (width <= 0 || height <= 0 || (bpc != 8 && bpc != 1) || (stencil && bpc != 1)) {
                throw new UnsupportedOperationException(
                        "Secure redaction supports only 8-bit or 1-bit image XObjects");
            }
            String colorSpace = stream.getNameAsString("ColorSpace");
            int components;
            if (stencil) {
                components = 1;
            } else if ("DeviceRGB".equals(colorSpace)) {
                components = 3;
            } else if ("DeviceGray".equals(colorSpace)) {
                components = 1;
            } else {
                throw new UnsupportedOperationException(
                        "Secure redaction does not support image color space: " + colorSpace);
            }
            if (bpc == 1 && components != 1) {
                throw new UnsupportedOperationException("Secure redaction only supports 1-bit grayscale");
            }
            if (stream.get("Mask") != null) {
                throw new UnsupportedOperationException("Secure redaction cannot safely process explicit image masks");
            }
            boolean clearStencilBit = false;
            if (stencil && stream.get("Decode") != null) {
                PdfBase decode = stream.get("Decode");
                if (decode instanceof PdfObjectReference) decode = ((PdfObjectReference) decode).dereference();
                if (!(decode instanceof PdfArray) || ((PdfArray) decode).size() != 2) {
                    throw new UnsupportedOperationException("Secure redaction cannot interpret stencil decode");
                }
                double first = numberValue(((PdfArray) decode).get(0));
                double second = numberValue(((PdfArray) decode).get(1));
                if (first == 1 && second == 0) clearStencilBit = true;
                else if (first != 0 || second != 1) {
                    throw new UnsupportedOperationException("Secure redaction cannot interpret stencil decode");
                }
            }
            boolean changeFilter = false;
            for (PdfName filter : stream.getFilters()) {
                String name = filter.getName();
                if (("CCITTFaxDecode".equals(name) && bpc == 1 && components == 1)
                        || ("DCTDecode".equals(name) && bpc == 8)) {
                    changeFilter = true;
                } else if (!PdfName.FLATE_DECODE.equals(filter)) {
                    throw new UnsupportedOperationException(
                            "Secure redaction does not support image filter: " + filter.getName());
                }
            }

            byte[] original = stream.getDecodedData();
            long rowBytes = ((long) width * components * bpc + 7) / 8;
            if (rowBytes * height != original.length) {
                throw new UnsupportedOperationException(
                        "Secure redaction cannot safely map the image pixel payload");
            }
            byte[] replacement = original.clone();
            boolean[][] covered = new boolean[height][width];
            for (Rectangle area : areas) {
                boolean[][] partial = coveredPixels(placement.getMatrix(), area, width, height);
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) covered[y][x] |= partial[y][x];
                }
            }
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    if (covered[y][x]) {
                        if (bpc == 1) {
                            int offset = (int) (y * rowBytes + x / 8);
                            int bit = 1 << (7 - x % 8);
                            if (clearStencilBit) replacement[offset] &= (byte) ~bit;
                            else replacement[offset] |= (byte) bit;
                        } else {
                            int offset = (y * width + x) * components;
                            for (int c = 0; c < components; c++) {
                                replacement[offset + c] = (byte) 255;
                            }
                        }
                    }
                }
            }

            PdfStream softMask = null;
            byte[] originalMask = null;
            byte[] replacementMask = null;
            PdfBase maskValue = stream.get(PdfName.of("SMask"));
            if (maskValue instanceof PdfObjectReference) {
                maskValue = ((PdfObjectReference) maskValue).dereference();
            }
            if (maskValue != null) {
                if (!(maskValue instanceof PdfStream)) {
                    throw new UnsupportedOperationException("Secure redaction cannot safely process image mask");
                }
                softMask = (PdfStream) maskValue;
                if (softMask.getInt("Width", 0) != width || softMask.getInt("Height", 0) != height
                        || softMask.getInt("BitsPerComponent", 8) != 8
                        || !"DeviceGray".equals(softMask.getNameAsString("ColorSpace"))) {
                    throw new UnsupportedOperationException("Secure redaction cannot safely process image mask");
                }
                originalMask = softMask.getDecodedData();
                if (originalMask.length != width * height) {
                    throw new UnsupportedOperationException("Secure redaction cannot safely map image alpha");
                }
                replacementMask = originalMask.clone();
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        if (covered[y][x]) {
                            replacementMask[y * width + x] = 0;
                        }
                    }
                }
            }
            return new ImageEdit(stream, original, replacement, softMask,
                    originalMask, replacementMask, changeFilter);
        }

        private void apply() throws IOException {
            if (copyEdit != null) {
                copyEdit.apply();
                applied = true;
                return;
            }
            try {
                if (changeFilter) {
                    // CCITT and DCT decoders are read-only. Store redacted
                    // samples with Flate instead (ISO 32000-1 7.4.4).
                    stream.setFilter(PdfName.FLATE_DECODE);
                    stream.remove(PdfName.of("DecodeParms"));
                }
                stream.setDecodedData(replacement);
                if (softMask != null) {
                    softMask.setDecodedData(replacementMask);
                }
                applied = true;
            } catch (RuntimeException failure) {
                restoreImage();
                if (softMask != null) {
                    softMask.setDecodedData(originalMask);
                }
                throw failure;
            }
        }

        private void rollback() {
            if (!applied) return;
            if (copyEdit != null) { copyEdit.rollback(); applied = false; return; }
            restoreImage();
            if (softMask != null) {
                softMask.setDecodedData(originalMask);
            }
            applied = false;
        }

        private void restoreImage() {
            if (changeFilter) {
                stream.set(PdfName.FILTER, originalFilter);
                stream.set(PdfName.of("DecodeParms"), originalParameters);
                if (originalPending) stream.setDecodedData(original);
                else stream.setEncodedData(originalEncoded);
            } else {
                stream.setDecodedData(original);
            }
        }

        private static boolean[][] coveredPixels(Matrix matrix, Rectangle redaction,
                                                 int width, int height) {
            Matrix inverse = matrix.reverse();
            double[][] points = {
                    inverse.transformPoint(redaction.getLLX(), redaction.getLLY()),
                    inverse.transformPoint(redaction.getLLX(), redaction.getURY()),
                    inverse.transformPoint(redaction.getURX(), redaction.getLLY()),
                    inverse.transformPoint(redaction.getURX(), redaction.getURY())
            };
            double minU = 1, maxU = 0, minV = 1, maxV = 0;
            for (double[] point : points) {
                minU = Math.min(minU, point[0]);
                maxU = Math.max(maxU, point[0]);
                minV = Math.min(minV, point[1]);
                maxV = Math.max(maxV, point[1]);
            }
            minU = Math.max(0, minU); maxU = Math.min(1, maxU);
            minV = Math.max(0, minV); maxV = Math.min(1, maxV);
            boolean[][] result = new boolean[height][width];
            for (int y = 0; y < height; y++) {
                double v0 = 1.0 - (double) (y + 1) / height;
                double v1 = 1.0 - (double) y / height;
                for (int x = 0; x < width; x++) {
                    double u0 = (double) x / width;
                    double u1 = (double) (x + 1) / width;
                    result[y][x] = u1 > minU && u0 < maxU && v1 > minV && v0 < maxV;
                }
            }
            return result;
        }
    }

    /**
     * Computes the text of a fragment with the characters covered by the
     * redaction area removed.
     * <p>
     * A fragment whose rectangle lies (almost) entirely inside the area loses
     * all its text. For a partial horizontal overlap the covered character
     * range is derived from the extractor's per-character X boundaries when
     * available. If character boundaries are unavailable the entire intersecting
     * fragment is removed rather than guessing which characters are covered.
     * </p>
     *
     * @param tf   the fragment overlapping the redaction area
     * @param fr   the fragment rectangle (non-null)
     * @param rect the redaction rectangle (non-null)
     * @return the remaining text, {@code ""} to delete all, or {@code null} to keep as is
     */
    private static String textOutsideRedaction(org.aspose.pdf.text.TextFragment tf,
                                               Rectangle fr, Rectangle rect) {
        String text = tf.getText();
        if (text == null || text.isEmpty()) {
            return null;
        }
        final double tol = 0.5;
        boolean fullyInside = fr.getLLX() >= rect.getLLX() - tol
                && fr.getURX() <= rect.getURX() + tol
                && fr.getLLY() >= rect.getLLY() - tol
                && fr.getURY() <= rect.getURY() + tol;
        if (fullyInside) {
            return "";
        }
        // Any overlap can cover part of a glyph. A majority-overlap threshold
        // would leave that character extractable after a successful redaction.
        double vOverlap = Math.min(fr.getURY(), rect.getURY()) - Math.max(fr.getLLY(), rect.getLLY());
        double frHeight = fr.getURY() - fr.getLLY();
        if (frHeight <= 0 || vOverlap <= 0) {
            return null;
        }
        double[] xs = tf.getCharXPositions();
        int n = text.length();
        if (xs == null || xs.length != n + 1) {
            return "";
        }
        StringBuilder remaining = new StringBuilder(n);
        boolean removedAny = false;
        for (int i = 0; i < n; i++) {
            double left;
            double right;
            left = Math.min(xs[i], xs[i + 1]);
            right = Math.max(xs[i], xs[i + 1]);
            if (!Double.isFinite(left) || !Double.isFinite(right) || right <= left) return "";
            double cover = Math.min(right, rect.getURX()) - Math.max(left, rect.getLLX());
            boolean covered = cover > 0;
            if (covered) {
                removedAny = true;
                // Replace with a space instead of deleting so the surviving
                // glyphs keep their original advance positions: rectangles of
                // other pending redaction matches on the same line were
                // computed against the ORIGINAL layout and must stay valid
                // (PDFNET_40853 redacts three keywords sequentially).
                remaining.append(' ');
            } else {
                remaining.append(text.charAt(i));
            }
        }
        return removedAny ? remaining.toString() : null;
    }

    /**
     * Formats a double value for PDF content stream output.
     *
     * @param val the value to format
     * @return the formatted string
     */
    private static String formatDouble(double val) {
        if (val == (long) val) {
            return String.valueOf((long) val);
        }
        return String.valueOf(val);
    }

    /**
     * Escapes a string for use in a PDF literal string.
     *
     * @param s the string to escape
     * @return the escaped string
     */
    private static String escapePdfString(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)");
    }
}
