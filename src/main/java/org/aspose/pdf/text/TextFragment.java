package org.aspose.pdf.text;

import org.aspose.pdf.BaseParagraph;
import org.aspose.pdf.Operator;
import org.aspose.pdf.OperatorCollection;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.engine.layout.TextLayoutHelper;
import org.aspose.pdf.engine.text.TextExtractor;
import org.aspose.pdf.engine.font.PdfFont;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfFloat;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.engine.pdfobjects.PdfString;
import org.aspose.pdf.operators.BT;
import org.aspose.pdf.operators.ET;
import org.aspose.pdf.operators.MoveToNextLineShowText;
import org.aspose.pdf.operators.SelectFont;
import org.aspose.pdf.operators.SetGlyphsPositionShowText;
import org.aspose.pdf.operators.SetSpacingMoveToNextLineShowText;
import org.aspose.pdf.operators.ShowText;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Logger;

/**
 * Represents a fragment of text extracted from a PDF page.
 * <p>
 * A text fragment has a text value, position, bounding rectangle, and one or
 * more {@link TextSegment}s that may have different formatting. The text state
 * of the fragment is delegated to its first segment.
 * </p>
 * <p>
 * When a fragment was extracted from a page via {@link TextFragmentAbsorber},
 * calling {@link #setText(String)} will update the underlying content stream
 * so that the change is reflected when the document is saved.
 * </p>
 */
public class TextFragment extends BaseParagraph {

    private static final Logger LOG = Logger.getLogger(TextFragment.class.getName());

    private String text;
    private final List<TextSegment> segments;
    private final TextState initialTextState;
    private Position position;
    private Rectangle rectangle;
    private Page page;

    // Exact device/user-space X position of each character boundary, in the
    // same coordinate space as {@link #rectangle} (page-box origin normalised).
    // Length is text.length()+1 when present: charXPositions[i] is the left edge
    // of character i, charXPositions[i+n] the right edge of an n-char run. Set by
    // the extractor for upright, non-kerning-split fragments so the absorber can
    // pinpoint a sub-phrase's X without re-measuring (which loses per-space word
    // spacing). May be null — callers must fall back to approximation.
    private double[] charXPositions;
    private double[][] characterInkXBounds;

    // Engine font that rendered this fragment's source operator. Used by
    // TextReplaceOptions.AdjustSpaceWidth to measure the exact glyph advance of
    // replacement text in the same metric the renderer uses, so a compensating
    // TJ adjustment keeps following text in place. May be null.
    private PdfFont sourceFont;

    // Lazily-built char->code inverse of the simple source font's decode
    // pipeline, used to re-encode replacement text into a subset font's own
    // code space. See buildSimpleReverseMap().
    private transient java.util.Map<Character, Integer> simpleReverseMap;

    // Raw /Tf operand size of the source show operator. TextState.getFontSize()
    // reports the EFFECTIVE size (Tf × Tm scale, matching Aspose), but content-
    // stream math — the TJ compensation in replaceTextOp — works in unscaled
    // text space where only the raw Tf size is correct (character spacing does
    // not cancel out of n = Δadv·1000/Tfs). ≤0 when unknown.
    private double sourceTfSize = -1;

    // Text baseline rotation in device space, quantized to {0,90,180,270}.
    // Computed by the extractor from the combined text-matrix×CTM. 0 means the
    // ordinary horizontal left-to-right writing direction. Used by
    // TextAbsorber to group extracted glyphs into lines along the correct axis
    // (rotated text advances along Y and stacks lines along X). See BUG-EXT-WSPC.
    private int rotation = 0;

    private org.aspose.pdf.Note footNote;
    private org.aspose.pdf.Note endNote;

    // Source location for content stream modification
    private int sourceOperatorIndex = -1;
    private int lastSourceOperatorIndex = -1;
    // Sprint 36: track the source operator by identity so we can re-derive its
    // current index after a sibling fragment's update inserted/removed ops in
    // the same collection. Stale `sourceOperatorIndex` would otherwise point
    // at the wrong operator and silently corrupt subsequent replacements.
    private Operator sourceOperator;
    private Operator lastSourceOperator;
    private String sourceFontName;
    private int sourceTextStart = 0;
    private int sourceTextLength = -1;
    private OperatorCollection sourceOperators;
    private PdfStream sourceContentStream;
    // The /Resources dictionary that governs the source content stream (the page's
    // resources, or a Form XObject's own resources when the text is drawn inside a
    // form). Font replacement registers the new font here so the edited stream can
    // resolve it. Null when unknown (falls back to the page resources).
    private org.aspose.pdf.engine.pdfobjects.PdfDictionary sourceResources;
    private TextReplaceOptions textReplaceOptions;
    // Edit options carried over from the absorbing TextFragmentAbsorber. Drives
    // FontReplace.RemoveUnusedFonts behaviour when a fragment's font is replaced.
    private TextEditOptions editOptions;
    // Font assigned via setFont() whose source write-back is deferred to save
    // time (see scheduleFontWriteBack / flushPendingFontWriteBack). Deferral lets
    // callers flip embed/subset flags after setFont and have the final state honoured.
    private org.aspose.pdf.text.Font pendingFont;
    private boolean pendingFontRegistered;
    // Unicode text for a whole show operator changed before a deferred font
    // replacement. Its encoded bytes need not equal Unicode character codes.
    private String replacementOperatorText;
    // Text-space advance before a partial replacement, used only if a later
    // font-size change isolates that range from neighboring glyphs.
    private double originalReplacementAdvance = Double.NaN;
    private PdfArray replacementTail;
    private double replacementTailTf;
    // A search match may span several independently encoded text fragments,
    // including fragments in different content streams or fonts.
    private List<TextFragment> replacementSourceParts;
    private boolean replacementPartsRequireProof;

    void setReplacementPartsRequireProof(boolean value) {
        replacementPartsRequireProof = value;
    }

    void setReplacementSourceParts(List<TextFragment> parts) {
        this.replacementSourceParts = parts;
    }
    // Existing (originally non-embedded) document font to embed in place on save,
    // scheduled by getFont().setEmbedded(true). Distinct from pendingFont (a
    // setFont replacement): this keeps the font dict/encoding and only injects the
    // program bytes into the descriptor.
    private org.aspose.pdf.text.Font pendingEmbedExistingFont;
    // Underline path operators detected in the source content (each group = one
    // underline subpath: re/m/l constructing ops + the f/S paint op). Removed from
    // the content stream when the fragment's underline is turned off (see
    // TextEditOptions.ToAttemptGetUnderlineFromSource).
    private java.util.List<java.util.List<Operator>> sourceUnderlineOpGroups;
    private OperatorCollection sourceUnderlineCollection;
    // Background-rectangle write-back state (see applyBackgroundToSource): the
    // operators inserted for the last background colour, so a repeated
    // set-background call (setBackgroundColor fires once per shared-state segment)
    // is idempotent — the prior rectangles are removed before the new set.
    private final java.util.List<Operator> backgroundInsertedOps = new ArrayList<>();

    /**
     * Creates a TextFragment with the given text.
     *
     * @param text the fragment text
     */
    public TextFragment(String text) {
        this.text = text != null ? text : "";
        this.segments = new ArrayList<>();
        // Create default segment
        TextSegment initialSegment = new TextSegment(this.text);
        this.segments.add(initialSegment);
        this.initialTextState = initialSegment.getTextState();
    }

    /**
     * Creates an empty TextFragment.
     */
    public TextFragment() {
        this("");
    }

    /**
     * Returns the text content.
     *
     * @return the text
     */
    public String getText() {
        // Aspose semantics: TextFragment.Text is the concatenation of its
        // segments' texts (segments are the source of truth). Mutating a
        // segment's text or adding a segment is therefore reflected here without
        // an explicit fragment-level setText. Fall back to the stored text only
        // when there are no segments yet.
        if (segments != null && !segments.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (TextSegment s : segments) {
                if (s.getText() != null) sb.append(s.getText());
            }
            return sb.toString();
        }
        return text;
    }

    /**
     * Sets the text content.
     * <p>
     * If this fragment was extracted from a page (via {@code TextFragmentAbsorber}),
     * this method also updates the underlying content stream operator so the change
     * is reflected when the document is saved.
     * </p>
     *
     * @param text the new text value
     */
    public void setText(String text) {
        String oldText = this.text != null ? this.text : "";
        this.text = text != null ? text : "";
        syncPrimarySegmentText(this.text);
        if (page != null && sourceOperatorIndex >= 0) {
            try {
                if (textReplaceOptions != null
                        && textReplaceOptions.getReplaceAdjustmentAction()
                        == TextReplaceOptions.ReplaceAdjustment.WholeWordsHyphenation) {
                    replaceWithWholeWordsHyphenation(oldText, this.text);
                    return;
                }
                if (replacementSourceParts != null && !replacementSourceParts.isEmpty()) {
                    boolean closeGap = canCloseCompositeReplacementGap(replacementSourceParts, this.text);
                    if (!replacementPartsRequireProof || closeGap) {
                        for (int i = 0; i < replacementSourceParts.size(); i++) {
                            replacementSourceParts.get(i).setText(i == 0 ? this.text : "");
                        }
                        if (closeGap) closeCompositeReplacementGap(replacementSourceParts);
                        return;
                    }
                }
                updateContentStream(oldText, this.text);
            } catch (IOException e) {
                LOG.warning("Failed to update content stream: " + e.getMessage());
            }
        }
    }

    private boolean canCloseCompositeReplacementGap(List<TextFragment> parts, String replacement) throws IOException {
        if (replacement == null || replacement.isEmpty() || parts.size() < 2
                || (textReplaceOptions != null && textReplaceOptions.getReplaceAdjustmentAction()
                    != TextReplaceOptions.ReplaceAdjustment.None)) return false;
        for (int i = 0; i < replacement.length(); i++)
            if (replacement.charAt(i) < 32 || replacement.charAt(i) > 126) return false;
        TextFragment first = parts.get(0);
        if (first.sourceFont == null || !(first.sourceFont instanceof org.aspose.pdf.engine.font.Type0Font)
                || !"Identity-H".equals(((org.aspose.pdf.engine.font.Type0Font) first.sourceFont).getEncodingName())
                || first.sourceOperators == null || first.sourceContentStream == null) return false;
        byte[] replacementCodes = first.encodeReplacementText(replacement).getBytes();
        if (!replacement.equals(first.sourceFont.decode(replacementCodes))) return false;
        org.aspose.pdf.engine.font.Type0Font type0 = (org.aspose.pdf.engine.font.Type0Font) first.sourceFont;
        org.aspose.pdf.engine.font.CIDFont descendant = type0.getDescendantFont();
        if (descendant == null || !descendant.isType2() || !descendant.hasGlyphOutlines()) return false;
        for (int i = 0; i < replacementCodes.length; i += 2) {
            int code = ((replacementCodes[i] & 255) << 8) | (replacementCodes[i + 1] & 255);
            if (type0.getGlyphIdForCharacterCode(code) == 0) return false;
        }
        int previousIndex = -1;
        for (int i = 0; i < parts.size(); i++) {
            TextFragment part = parts.get(i);
            if (part.sourceOperators != first.sourceOperators || part.sourceContentStream != first.sourceContentStream
                    || part.sourceFont != first.sourceFont || part.sourceOperator == null
                    || part.sourceOperator != part.lastSourceOperator || !(part.sourceOperator instanceof ShowText)) return false;
            int current = indexOfByIdentity(first.sourceOperators, part.sourceOperator);
            if (current <= previousIndex) return false;
            for (int k = previousIndex + 1; previousIndex >= 0 && k < current; k++) {
                String name = first.sourceOperators.getAt(k).getName();
                if ("Tj".equals(name) || "TJ".equals(name) || "'".equals(name) || "\"".equals(name)) return false;
            }
            previousIndex = current;
            byte[] raw = rawOpBytes(first.sourceOperators.getAt(current));
            if (raw == null || raw.length % 2 != 0) return false;
            String decoded = part.sourceFont.decode(raw);
            if (decoded == null || decoded.length() * 2 != raw.length) return false;
            for (int k = 0; k < raw.length; k += 2) {
                String glyph = part.sourceFont.decode(new byte[]{raw[k], raw[k + 1]});
                if (glyph == null || glyph.length() != 1) return false;
            }
            int start = part.findBestReplacementStart(decoded, part.getText());
            if (start < 0) return false;
            int end = start + part.getText().length();
            if (i == 0 && end != decoded.length()) return false;
            if (i > 0 && start != 0) return false;
            if (i > 0 && i < parts.size() - 1 && end != decoded.length()) return false;
            if (i == parts.size() - 1 && end >= decoded.length()) return false;
        }
        return true;
    }

    private void closeCompositeReplacementGap(List<TextFragment> parts) throws IOException {
        TextFragment first = parts.get(0), last = parts.get(parts.size() - 1);
        OperatorCollection ops = first.sourceOperators;
        int firstIndex = indexOfByIdentity(ops, first.sourceOperator);
        int lastIndex = indexOfByIdentity(ops, last.sourceOperator);
        if (firstIndex < 0 || lastIndex <= firstIndex) return;
        int matrixIndex = -1;
        for (int i = lastIndex - 1; i >= 0; i--) {
            Operator op = ops.getAt(i);
            if (op instanceof org.aspose.pdf.operators.SetTextMatrix) { matrixIndex = i; break; }
            String name = op.getName();
            if (!"Tc".equals(name) && !"Tw".equals(name) && !"Tf".equals(name)
                    && !"Tz".equals(name) && !"Ts".equals(name) && !"Tr".equals(name)) return;
        }
        if (matrixIndex < 0) return;
        org.aspose.pdf.Matrix matrix = ((org.aspose.pdf.operators.SetTextMatrix) ops.getAt(matrixIndex)).getMatrix();
        if (Math.abs(matrix.getA() - 1) > 1e-8 || Math.abs(matrix.getB()) > 1e-8
                || Math.abs(matrix.getC()) > 1e-8 || Math.abs(matrix.getD() - 1) > 1e-8) return;
        TextFragment firstFound = null, lastFound = null;
        for (TextFragment f : new TextExtractor(page.getOwningDocument() == null
                ? null : page.getOwningDocument().getParser()).extract(page)) {
            if (f.getSourceContentStream() != first.sourceContentStream) continue;
            if (f.getSourceOperatorIndex() == firstIndex && f.getLastSourceOperatorIndex() == firstIndex) firstFound = f;
            if (f.getSourceOperatorIndex() == lastIndex && f.getLastSourceOperatorIndex() == lastIndex) lastFound = f;
        }
        if (firstFound == null || lastFound == null || firstFound.getRotation() != 0 || lastFound.getRotation() != 0
                || firstFound.getPosition() == null || lastFound.getPosition() == null
                || Math.abs(firstFound.getPosition().getYIndent() - lastFound.getPosition().getYIndent()) > 0.01
                || Math.abs(lastFound.getPosition().getXIndent() - matrix.getE()) > 0.01
                || Math.abs(lastFound.getPosition().getYIndent() - matrix.getF()) > 0.01) return;
        byte[] raw = rawOpBytes(ops.getAt(firstIndex));
        if (raw == null || raw.length % 2 != 0 || firstFound.getSourceFont() == null) return;
        double advance = 0;
        for (int i = 0; i < raw.length; i += 2) {
            int code = ((raw[i] & 255) << 8) | (raw[i + 1] & 255);
            advance += firstFound.getSourceFont().getWidth(code) * firstFound.getSourceFont().getWidthUnitScale()
                    * firstFound.getSourceTfSize() + firstFound.getTextState().getCharacterSpacing();
        }
        if (Math.abs(advance - firstFound.getRectangle().getWidth()) > 0.01) return;
        double shift = firstFound.getRectangle().getURX() - lastFound.getRectangle().getLLX();
        if (!Double.isFinite(shift)) return;
        // A later relative line move would inherit a shifted line matrix. Only
        // edit when the current line ends with an absolute reset or ET.
        int safeEnd = -1;
        for (int i = lastIndex + 1; i < ops.size(); i++) {
            Operator op = ops.getAt(i);
            String name = op.getName();
            if ("ET".equals(name)) { safeEnd = i; break; }
            if (op instanceof org.aspose.pdf.operators.SetTextMatrix) {
                org.aspose.pdf.Matrix m = ((org.aspose.pdf.operators.SetTextMatrix) op).getMatrix();
                if (Math.abs(m.getF() - matrix.getF()) > 0.01) { safeEnd = i; break; }
                if (Math.abs(m.getA() - matrix.getA()) > 1e-8 || Math.abs(m.getB() - matrix.getB()) > 1e-8
                        || Math.abs(m.getC() - matrix.getC()) > 1e-8 || Math.abs(m.getD() - matrix.getD()) > 1e-8) return;
            } else if (op instanceof org.aspose.pdf.operators.MoveTextPosition) {
                if (Math.abs(((org.aspose.pdf.operators.MoveTextPosition) op).getY()) > 1e-8) return;
            } else if (!"Tc".equals(name) && !"Tw".equals(name) && !"Tf".equals(name)
                    && !"Tz".equals(name) && !"Ts".equals(name) && !"Tr".equals(name)
                    && !"Tj".equals(name) && !"TJ".equals(name)) return;
        }
        if (safeEnd < 0) return;
        ops.setAt(matrixIndex, new org.aspose.pdf.operators.SetTextMatrix(new org.aspose.pdf.Matrix(
                matrix.getA(), matrix.getB(), matrix.getC(), matrix.getD(), matrix.getE() + shift, matrix.getF())));
        for (int i = lastIndex + 1; i < safeEnd; i++) {
            Operator op = ops.getAt(i);
            String name = op.getName();
            if (op instanceof org.aspose.pdf.operators.SetTextMatrix) {
                org.aspose.pdf.Matrix m = ((org.aspose.pdf.operators.SetTextMatrix) op).getMatrix();
                if (Math.abs(m.getF() - matrix.getF()) > 0.01 || Math.abs(m.getA() - matrix.getA()) > 1e-8
                        || Math.abs(m.getB() - matrix.getB()) > 1e-8 || Math.abs(m.getC() - matrix.getC()) > 1e-8
                        || Math.abs(m.getD() - matrix.getD()) > 1e-8) break;
                ops.setAt(i, new org.aspose.pdf.operators.SetTextMatrix(new org.aspose.pdf.Matrix(
                        m.getA(), m.getB(), m.getC(), m.getD(), m.getE() + shift, m.getF())));
            } else if (op instanceof org.aspose.pdf.operators.MoveTextPosition) {
                if (Math.abs(((org.aspose.pdf.operators.MoveTextPosition) op).getY()) > 1e-8) break;
            } else if (!"Tc".equals(name) && !"Tw".equals(name) && !"Tf".equals(name)
                    && !"Tz".equals(name) && !"Ts".equals(name) && !"Tr".equals(name)
                    && !"Tj".equals(name) && !"TJ".equals(name)) break;
        }
        first.sourceContentStream.setDecodedData(serializeOperators(ops));
        if (page.getOwningDocument() != null) page.getOwningDocument().requestFullRewrite();
    }

    private void syncPrimarySegmentText(String value) {
        if (segments.isEmpty()) {
            segments.add(new TextSegment(value));
            return;
        }
        // Aspose: setting the fragment text collapses it to a SINGLE segment —
        // the primary segment's text is replaced and any extra segments are
        // removed (its own style/state is preserved).
        segments.get(0).setText(value);
        while (segments.size() > 1) {
            segments.remove(segments.size() - 1);
        }
    }

    private void replaceWithWholeWordsHyphenation(String oldText, String newText) throws IOException {
        if (replacementSourceParts != null && !replacementSourceParts.isEmpty()) {
            for (TextFragment part : replacementSourceParts) {
                part.setText("");
            }
        } else {
            updateContentStream(oldText, "");
        }
        appendWrappedParagraph(newText);
    }

    private void appendWrappedParagraph(String newText) throws IOException {
        if (page == null || newText == null || newText.isEmpty()) {
            return;
        }
        Position anchor = position;
        Rectangle sourceRect = rectangle;
        if (anchor == null && sourceRect != null) {
            anchor = new Position(sourceRect.getLLX(), sourceRect.getLLY());
        }
        if (anchor == null) {
            return;
        }

        double startX = anchor.getXIndent();
        double startY = anchor.getYIndent();
        double availableWidth = computeAvailableReplacementWidth();
        if (availableWidth <= 0 && page.getRect() != null) {
            availableWidth = Math.max(40.0, page.getRect().getURX() - startX);
        }
        if (availableWidth <= 0) {
            availableWidth = 180.0;
        }

        final double layoutWidth = availableWidth;
        final double layoutX = startX;
        final double layoutY = startY;
        final Rectangle layoutSourceRect = sourceRect;
        List<TextFragment> syntheticLines = createWrappedLines(newText, layoutX, layoutY,
                layoutWidth, layoutSourceRect);
        page.addSyntheticTextFragments(syntheticLines);
        // The caller can change font or size after setText(). Recalculate once
        // at save time using the final shared TextState, before writing lines.
        page.addSyntheticTextRefresher(() -> page.replaceSyntheticTextFragments(syntheticLines,
                createWrappedLines(newText, layoutX, layoutY, layoutWidth, layoutSourceRect)));
    }

    private List<TextFragment> createWrappedLines(String newText, double startX, double startY,
                                                   double availableWidth, Rectangle sourceRect) {
        TextState sourceState = getTextState();
        String layoutFont = normalizeLayoutFont(sourceState != null ? sourceState.getFontName() : null);
        double fontSize = sourceState != null && sourceState.getFontSize() > 0
                ? sourceState.getFontSize() : 12.0;
        List<String> lines = TextLayoutHelper.wrapText(newText, layoutFont, fontSize, availableWidth);
        double currentY = startY;
        double lineHeight = TextLayoutHelper.getLineHeight(layoutFont, fontSize);
        List<TextFragment> syntheticLines = new ArrayList<>();
        double widthScale = sourceRect != null && availableWidth > sourceRect.getWidth() * 2.0 ? 0.81 : 0.95;
        for (String line : lines) {
            TextFragment lineFragment = new TextFragment(line);
            // Callers may set the replacement's font, size or color after
            // setText(). Keep the pending lines tied to that same state until
            // they are written during save.
            if (sourceState != null) {
                lineFragment.setTextState(sourceState);
            } else {
                lineFragment.getTextState().setFontName(layoutFont);
                lineFragment.getTextState().setFontSize(fontSize);
            }
            lineFragment.setPosition(new Position(startX, currentY));
            double lineWidth = TextLayoutHelper.measureTextWidth(line, layoutFont, fontSize);
            Rectangle lineRect = new Rectangle(startX, currentY,
                    startX + lineWidth * widthScale, currentY + fontSize * 1.095);
            lineFragment.setRectangle(lineRect);
            lineFragment.setPage(page);
            syntheticLines.add(lineFragment);
            currentY -= lineHeight;
        }
        return syntheticLines;
    }

    private double computeAvailableReplacementWidth() throws IOException {
        Rectangle sourceRect = rectangle;
        Position anchor = position;
        if (page == null || sourceRect == null || anchor == null) {
            return 0;
        }
        double startX = anchor.getXIndent();
        double pageWidth = page.getRect() != null ? page.getRect().getURX() - startX : 0;
        double bestWidth = pageWidth;
        boolean foundRightNeighbor = false;
        List<TextFragment> pageFragments = new TextExtractor(
                page.getOwningDocument() != null ? page.getOwningDocument().getParser() : null)
                .extract(page);
        for (TextFragment candidate : pageFragments) {
            Rectangle candidateRect = candidate.getRectangle();
            if (candidateRect == null || candidate.getText() == null
                    || candidate.getText().trim().isEmpty()) {
                continue;
            }
            if (candidateRect.getLLX() <= sourceRect.getURX() + 1.0) {
                continue;
            }
            double overlap = Math.min(sourceRect.getURY(), candidateRect.getURY())
                    - Math.max(sourceRect.getLLY(), candidateRect.getLLY());
            double minHeight = Math.min(sourceRect.getHeight(), candidateRect.getHeight());
            if (overlap < Math.max(1.0, minHeight * 0.4)) {
                continue;
            }
            foundRightNeighbor = true;
            bestWidth = Math.min(bestWidth, candidateRect.getLLX() - startX);
        }
        if (!foundRightNeighbor) {
            // In an otherwise empty line the original placeholder's width
            // is not a paragraph boundary. Use the remaining page width,
            // reserving a right margin comparable to the left inset when
            // there is room for it. Whitespace-only fragments are not
            // obstacles and do not define a column edge.
            double left = page.getRect() == null ? 0 : page.getRect().getLLX();
            double leftInset = Math.max(0, startX - left);
            double rightMargin = leftInset < pageWidth ? leftInset : 0;
            bestWidth = Math.max(0, pageWidth - rightMargin);
        }
        return bestWidth;
    }

    private String normalizeLayoutFont(String fontName) {
        if (fontName == null || fontName.isEmpty()) {
            return "Helvetica";
        }
        if (fontName.matches("[A-Z]\\d+_\\d+")) {
            return "Helvetica";
        }
        return fontName;
    }

    /**
     * Updates the content stream operator(s) that produced this fragment.
     * <p>
     * Mutates the page's cached {@link OperatorCollection} in place and then
     * marks the page dirty so {@link Page#flushContentsIfDirty()} serialises
     * the change back into {@code /Contents} during the next save.
     * </p>
     * <p>
     * If the fragment spans a range of adjacent text-showing operators
     * (kerning-split Tj/TJ within a single BT..ET), the range is tracked via
     * {@link #getLastSourceOperatorIndex()}. The first operator is replaced
     * with the new text; intermediate text-showing operators have their text
     * cleared so they no longer re-assemble into the original phrase on
     * reload. Non-text-showing ops (Td, Tm, Tf, ...) within the range are
     * left untouched so positioning is preserved.
     * </p>
     */
    private void updateContentStream(String oldText, String newText) throws IOException {
        OperatorCollection ops = sourceOperators != null
                ? sourceOperators
                : page != null ? page.getContents() : null;
        if (ops == null) {
            return;
        }
        // Sprint 36: re-derive the index from operator identity so a sibling
        // fragment's insert (e.g. font-restore via insertFontRestoreAfter)
        // doesn't leave us pointing at the wrong op.
        if (sourceOperator != null) {
            int refreshed = indexOfByIdentity(ops, sourceOperator);
            if (refreshed < 0) return;
            sourceOperatorIndex = refreshed;
        }
        if (lastSourceOperator != null && lastSourceOperator != sourceOperator) {
            int refreshed = indexOfByIdentity(ops, lastSourceOperator);
            if (refreshed < 0) return;
            lastSourceOperatorIndex = refreshed;
        } else if (lastSourceOperator == sourceOperator && sourceOperator != null) {
            lastSourceOperatorIndex = sourceOperatorIndex;
        }
        if (sourceOperatorIndex < 0 || sourceOperatorIndex >= ops.size()) return;

        if (replacementTail == null) {
            originalReplacementAdvance = (textReplaceOptions == null || textReplaceOptions.getReplaceAdjustmentAction()
                    == TextReplaceOptions.ReplaceAdjustment.None)
                    ? measurePartialAdvance(ops, sourceOperatorIndex, oldText) : Double.NaN;
        }
        boolean mutated = false;
        int last = lastSourceOperatorIndex >= sourceOperatorIndex
                ? lastSourceOperatorIndex : sourceOperatorIndex;
        String replacementTextForFont = null;
        boolean subsetFallback = false;
        if (last == sourceOperatorIndex && sourceFont != null && !sourceFont.isComposite()
                && textReplaceOptions != null && textReplaceOptions.getReplaceAdjustmentAction()
                    == TextReplaceOptions.ReplaceAdjustment.AdjustSpaceWidth) {
            mutated = replaceSubsetRangeWithFallback(ops, sourceOperatorIndex, oldText, newText);
            subsetFallback = mutated;
        }
        if (last == sourceOperatorIndex && sourceFont != null && !sourceFont.isComposite()
                && !mutated
                && (textReplaceOptions == null || textReplaceOptions.getReplaceAdjustmentAction()
                    == TextReplaceOptions.ReplaceAdjustment.None)) {
            mutated = replaceSuffixWithFallbackFont(ops, sourceOperatorIndex, oldText, newText);
        }
        if (!mutated && last == sourceOperatorIndex && sourceFont != null
                && oldText != null && !oldText.isEmpty()) {
            byte[] raw = rawOpBytes(ops.getAt(sourceOperatorIndex));
            String decoded = replacementOperatorText;
            if (decoded == null && raw != null) {
                try {
                    decoded = sourceFont.decode(raw);
                } catch (IOException e) {
                    LOG.fine("Cannot decode the original text for a later font change: " + e.getMessage());
                }
            }
            // Only reuse a complete operator: changing a font for a substring
            // must not silently rewrite unrelated neighbouring text.
            if (decoded != null && decoded.trim().equals(oldText.trim())) {
                int start = decoded.indexOf(oldText);
                if (start >= 0) {
                    replacementTextForFont = decoded.substring(0, start) + newText
                            + decoded.substring(start + oldText.length());
                }
            }
        }

        // TextReplaceOptions.AdjustSpaceWidth: keep text following the replaced
        // run in place by emitting a compensating TJ adjustment, so a longer or
        // shorter replacement does not shift the rest of the line (PDFNET_59697).
        if (!mutated && last == sourceOperatorIndex && newText.isEmpty() && sourceFont != null
                && !sourceFont.isComposite() && textReplaceOptions != null
                && textReplaceOptions.getReplaceAdjustmentAction()
                        == TextReplaceOptions.ReplaceAdjustment.None) {
            mutated = replaceDecodedRangeInSingleOp(ops, sourceOperatorIndex, oldText, newText, true);
        }
        if (!mutated && last == sourceOperatorIndex
                && textReplaceOptions != null
                && textReplaceOptions.getReplaceAdjustmentAction()
                        == TextReplaceOptions.ReplaceAdjustment.AdjustSpaceWidth) {
            mutated = replaceTextInSingleOpAdjustSpace(ops, sourceOperatorIndex, oldText, newText);
        }
        if (!mutated && last == sourceOperatorIndex && sourceFont != null && sourceFont.isComposite()) {
            mutated = replaceDecodedRangeInSingleOp(ops, sourceOperatorIndex, oldText, newText);
        }
        if (!mutated && last == sourceOperatorIndex && sourceFont != null && !sourceFont.isComposite()
                && "TJ".equals(ops.getAt(sourceOperatorIndex).getName())) {
            // Preserve positioning adjustments outside the edited range (ISO
            // 32000-1 §9.4.3); flattening TJ to Tj loses the remaining layout.
            mutated = replaceDecodedRangeInSingleOp(ops, sourceOperatorIndex, oldText, newText);
        }
        if (!mutated && last == sourceOperatorIndex && sourceTextLength >= 0
                && (sourceFont == null || !sourceFont.isComposite())) {
            mutated = replaceTextInSingleOp(ops, sourceOperatorIndex, oldText, newText);
        }
        if (!mutated && last == sourceOperatorIndex && sourceFont != null && !sourceFont.isComposite()) {
            mutated = replaceDecodedRangeInSingleOp(ops, sourceOperatorIndex, oldText, newText);
        }
        // When the fragment spans several adjacent text-show ops, replace only
        // the covered sub-range (tracked by sourceTextStart/Length in code
        // units) so text SHARING the first or last op — but outside the
        // fragment — is preserved. A subset simple font uses 1 byte per code,
        // so the char offsets line up with the raw payload bytes (PDFNET_59698:
        // clearing whole trailing ops wiped the sentence after a replaced date).
        boolean crossHandled = false;
        if (!mutated && last > sourceOperatorIndex
                && (sourceFont == null || !sourceFont.isComposite())
                && sourceTextStart >= 0 && sourceTextLength >= 0) {
            mutated = replaceAcrossOperators(ops, sourceOperatorIndex, last, newText);
            crossHandled = mutated;
        }
        if (!mutated && last == sourceOperatorIndex && sourceFont != null && sourceFont.isComposite()) {
            // A partial composite-font match must never be treated as raw
            // one-byte text or replaced by discarding the entire operator.
            return;
        }
        if (!mutated) {
            mutated = replaceTextOp(ops, sourceOperatorIndex, newText);
        }

        if (!crossHandled && last > sourceOperatorIndex && last < ops.size()) {
            for (int i = sourceOperatorIndex + 1; i <= last; i++) {
                if (clearTextOp(ops, i)) {
                    mutated = true;
                }
            }
        }

        // Sprint 36: emit a font-restore operator (`Tf /FontName Size`)
        // immediately after the last modified text-show op. Mirrors Aspose
        // redaction-pipeline behaviour where the original font state is
        // re-asserted after every replacement so subsequent content keeps
        // rendering in the right font and assertions like PDFNET_43250's
        // "original font really restored after text replacement" succeed.
        if (mutated && !subsetFallback) {
            insertFontRestoreAfter(ops, last);
        }

        if (mutated) {
            if (replacementTail != null) {
                int currentIndex = sourceOperator == null ? sourceOperatorIndex : indexOfByIdentity(ops, sourceOperator);
                if (currentIndex >= 0) {
                    byte[] current = rawOpBytes(ops.getAt(currentIndex));
                    SelectFont active = findActiveFontBefore(ops, currentIndex);
                    if (current != null && active != null) updateReplacementCompensation(sourceFont, current,
                            active.getSize(), sourceFont.isComposite() ? 2 : 1);
                }
            }
            replacementOperatorText = replacementTextForFont;
            if (sourceContentStream != null) {
                // setDecodedData clears the encoded cache; the writer's
                // prepareEncodedData() will re-encode through the existing
                // /Filter chain on save. Stripping /Filter here would emit
                // the modified content stream uncompressed, inflating the
                // saved PDF by ≈25% on large text-heavy fixtures (BUG-046).
                sourceContentStream.setDecodedData(serializeOperators(ops));
            } else if (page != null) {
                page.markContentsDirty();
            }
        }
    }

    /**
     * Paints a filled background rectangle behind each of this fragment's
     * segments in the source content stream (Aspose semantics: setting
     * {@code segment.getTextState().setBackgroundColor(c)} on an absorbed
     * fragment tints the text's background, surviving save/reload — the
     * {@code TextPositioning}/{@code Change_BackgroundColor} regression family).
     *
     * <p>All segments of an absorbed fragment share one {@link TextState}, so
     * this is invoked once per segment with the same colour; it is idempotent —
     * the operators inserted by a previous call for this fragment are removed
     * before the current set is inserted. One {@code q rg re f Q} group is
     * emitted per segment box (or the whole-fragment box when there are no
     * segment rectangles) at the front of the stream, so the fill sits behind
     * the glyphs and outside any {@code BT}/{@code ET} text object (path-painting
     * operators are illegal inside a text object, §9.4.1). Coordinates are the
     * segment rectangles in page space, matching the extractor's geometry.</p>
     *
     * @param color the background colour (ignored when null)
     */
    void applyBackgroundToSource(org.aspose.pdf.Color color) {
        if (color == null) {
            return;
        }
        try {
            OperatorCollection ops = sourceOperators != null
                    ? sourceOperators
                    : page != null ? page.getContents() : null;
            if (ops == null) {
                return;
            }
            // Idempotency: drop any rectangles a prior call inserted for this
            // fragment (setBackgroundColor fires once per shared-state segment).
            if (!backgroundInsertedOps.isEmpty()) {
                for (Operator inserted : backgroundInsertedOps) {
                    int at = indexOfByIdentity(ops, inserted);
                    if (at >= 0) {
                        // indexOfByIdentity is 0-based (pairs with getAt/addAt), so
                        // remove with the 0-based removeAt — NOT the 1-based delete,
                        // which threw for at==0 and otherwise dropped the wrong operator.
                        ops.removeAt(at);
                    }
                }
                backgroundInsertedOps.clear();
            }
            // Collect the boxes to tint: one per segment that carries a rectangle,
            // else the whole-fragment rectangle.
            java.util.List<Rectangle> boxes = new ArrayList<>();
            for (TextSegment seg : segments) {
                Rectangle r = seg.getRectangle();
                if (r != null) {
                    boxes.add(r);
                }
            }
            if (boxes.isEmpty()) {
                Rectangle r = getRectangle();
                if (r != null) {
                    boxes.add(r);
                }
            }
            if (boxes.isEmpty()) {
                return;
            }
            double red = color.getR();
            double green = color.getG();
            double blue = color.getB();
            // The extractor reports segment boxes in PAGE space, but the fill must
            // be expressed in the USER space active at the fragment's text (the page
            // content may set a base CTM — e.g. a 0.05 scale + Y translate — so the
            // glyphs' raw coordinates are ~20x the page coordinates). Recover that
            // CTM by replaying q/Q/cm up to the fragment's show operator, wrap the
            // fill in a matching `cm`, and convert each page box back to user space
            // (box_user = box_page × CTM⁻¹) so the painted rectangle lands exactly
            // behind the glyphs regardless of the page transform.
            org.aspose.pdf.Matrix ctm = computeCtmAt(ops, currentSourceIndex(ops));
            org.aspose.pdf.Matrix ctmInv;
            try {
                ctmInv = ctm.reverse();
            } catch (RuntimeException singular) {
                ctmInv = new org.aspose.pdf.Matrix(); // degenerate CTM — fall back to identity
                ctm = new org.aspose.pdf.Matrix();
            }
            // Insert at the front so the fill is drawn first (behind the text).
            int insertAt = 0;
            for (Rectangle box : boxes) {
                double[] ll = ctmInv.transformPoint(box.getLLX(), box.getLLY());
                double[] ur = ctmInv.transformPoint(box.getLLX() + box.getWidth(),
                        box.getLLY() + box.getHeight());
                // A Y-flipping base CTM (d < 0, common) maps the box to (top,
                // negative-height); normalise to a bottom-left origin with positive
                // extents so the emitted rectangle matches the conventional form.
                double rx = Math.min(ll[0], ur[0]);
                double ry = Math.min(ll[1], ur[1]);
                double rw = Math.abs(ur[0] - ll[0]);
                double rh = Math.abs(ur[1] - ll[1]);
                Operator gs = new org.aspose.pdf.operators.GSave();
                Operator cm = new org.aspose.pdf.operators.ConcatenateMatrix(ctm);
                Operator rg = new org.aspose.pdf.operators.SetRGBColor(red, green, blue);
                Operator re = new org.aspose.pdf.operators.Re(rx, ry, rw, rh);
                Operator fill = new org.aspose.pdf.operators.Fill();
                Operator gr = new org.aspose.pdf.operators.GRestore();
                ops.addAt(insertAt++, gs);
                ops.addAt(insertAt++, cm);
                ops.addAt(insertAt++, rg);
                ops.addAt(insertAt++, re);
                ops.addAt(insertAt++, fill);
                ops.addAt(insertAt++, gr);
                Collections.addAll(backgroundInsertedOps, gs, cm, rg, re, fill, gr);
            }
            if (sourceContentStream != null) {
                sourceContentStream.setDecodedData(serializeOperators(ops));
            } else if (page != null) {
                page.markContentsDirty();
            }
        } catch (IOException e) {
            LOG.warning("Failed to write background colour back to content stream: " + e.getMessage());
        }
    }

    /** Current index of this fragment's source show operator (identity-refreshed), or 0. */
    private int currentSourceIndex(OperatorCollection ops) {
        int idx = sourceOperatorIndex;
        if (sourceOperator != null) {
            int refreshed = indexOfByIdentity(ops, sourceOperator);
            if (refreshed >= 0) {
                idx = refreshed;
            }
        }
        return idx < 0 ? 0 : Math.min(idx, ops.size());
    }

    /**
     * Replays the graphics-state operators from the start of {@code ops} up to
     * {@code targetIndex} and returns the current transformation matrix in effect
     * there — the product of every {@code cm} honouring {@code q}/{@code Q}
     * save/restore nesting. Text objects cannot contain {@code cm} (§9.4.1), so
     * the CTM at the fragment's show operator equals the CTM at its enclosing
     * {@code BT}. Returns identity when nothing transforms the space.
     */
    private static org.aspose.pdf.Matrix computeCtmAt(OperatorCollection ops, int targetIndex) {
        org.aspose.pdf.Matrix ctm = new org.aspose.pdf.Matrix();
        java.util.Deque<org.aspose.pdf.Matrix> stack = new java.util.ArrayDeque<>();
        int end = Math.min(targetIndex, ops.size());
        for (int i = 0; i < end; i++) {
            Operator op = ops.getAt(i);
            if (op instanceof org.aspose.pdf.operators.GSave) {
                stack.push(ctm);
            } else if (op instanceof org.aspose.pdf.operators.GRestore) {
                if (!stack.isEmpty()) {
                    ctm = stack.pop();
                }
            } else if (op instanceof org.aspose.pdf.operators.ConcatenateMatrix) {
                // `cm M` sets CTM ← M · CTM (M applied to coordinates first).
                ctm = ((org.aspose.pdf.operators.ConcatenateMatrix) op).getMatrix().multiply(ctm);
            }
        }
        return ctm;
    }

    /**
     * Writes a changed font size back into the source content stream
     * (PDFNEWNET-30639: {@code absorbedFragment.getTextState().setFontSize(5)}
     * must survive save/reload). The governing operator is found by walking
     * back from the text-show op inside its BT block (§9.4.2 — text state
     * persists): a {@code Tm} whose glyph scale carries the effective size is
     * rescaled; otherwise the nearest {@code Tf}'s size operand is replaced.
     *
     * @param newSize the new font size in points (ignored if not positive)
     */
    void applyFontSizeToSource(double newSize, double oldSize) {
        if (newSize <= 0 || sourceOperatorIndex < 0) {
            return;
        }
        try {
            OperatorCollection ops = sourceOperators != null
                    ? sourceOperators
                    : page != null ? page.getContents() : null;
            if (ops == null) {
                return;
            }
            int idx = sourceOperatorIndex;
            if (sourceOperator != null) {
                int refreshed = indexOfByIdentity(ops, sourceOperator);
                if (refreshed >= 0) idx = refreshed;
            }
            if (idx < 0 || idx >= ops.size()) {
                return;
            }
            if (pendingFont != null && Double.isFinite(originalReplacementAdvance)
                    && isolateSizedPartialReplacement(ops, idx, newSize, oldSize)) return;
            // The on-screen size is Tf × |text-matrix glyph scale| × |CTM scale|.
            // We rewrite the single carrier operator found walking back from the
            // show op, using ABSOLUTE target values so repeated/again calls (and
            // several fragments that share one carrier operator) are idempotent
            // rather than compounding.
            //
            // A scaling Tm carries the size directly: target glyph scale = newSize
            // / rawTf (CTM assumed 1 here — the historical behaviour that already
            // round-trips fragments 1-3).
            //
            // A Tf whose active text matrix is unscaled OR is a scaling Tm set by
            // an EARLIER run (so the walk-back reaches the Tf first) carries only
            // part of the size: the rest is the inherited Tm/CTM scale. That scale
            // is oldSize/rawTf, so to land the effective size on newSize the Tf
            // must become newSize × rawTf / oldSize — e.g. corpus CommonDocument
            // p3 "Object": /F8 1 Tf under an inherited 9.96 Tm, oldSize 9.96 →
            // Tf = 5×1/9.96 = 0.502 (effective 5), not a naive 5 (effective 49.8).
            double rawTf = sourceTfSize > 0 ? sourceTfSize : 1.0;
            boolean mutated = false;
            for (int i = idx - 1; i >= 0; i--) {
                Operator op = ops.getAt(i);
                if (op instanceof org.aspose.pdf.operators.BT) {
                    break;
                }
                if (op instanceof org.aspose.pdf.operators.SetTextMatrix) {
                    org.aspose.pdf.Matrix m = ((org.aspose.pdf.operators.SetTextMatrix) op).getMatrix();
                    double glyphScale = Math.hypot(m.getC(), m.getD());
                    if (glyphScale > 1e-9 && Math.abs(glyphScale - 1.0) > 1e-9) {
                        if (Math.abs(newSize - rawTf * glyphScale) < 1e-6) {
                            break; // already at this size — no rewrite
                        }
                        double factor = newSize / (rawTf * glyphScale);
                        ops.setAt(i, new org.aspose.pdf.operators.SetTextMatrix(new org.aspose.pdf.Matrix(
                                m.getA() * factor, m.getB() * factor,
                                m.getC() * factor, m.getD() * factor,
                                m.getE(), m.getF())));
                        mutated = true;
                        break;
                    }
                    // identity glyph scale — the size lives in Tf; keep walking
                } else if (op instanceof org.aspose.pdf.operators.SelectFont) {
                    org.aspose.pdf.operators.SelectFont tf = (org.aspose.pdf.operators.SelectFont) op;
                    // Divide out the scale inherited from the active text matrix /
                    // CTM (oldSize/rawTf) so the on-screen size lands on newSize.
                    double inheritedScale = (oldSize > 1e-9 && rawTf > 1e-9) ? oldSize / rawTf : 1.0;
                    double newTf = inheritedScale > 1e-9 ? newSize / inheritedScale : newSize;
                    if (Math.abs(tf.getSize() - newTf) < 1e-6) {
                        break; // already at this size — no rewrite
                    }
                    ops.setAt(i, new org.aspose.pdf.operators.SelectFont(tf.getFontName(), newTf));
                    mutated = true;
                    break;
                }
            }
            if (mutated) {
                SelectFont active = findActiveFontBefore(ops, idx);
                byte[] current = rawOpBytes(ops.getAt(idx));
                if (active != null && current != null && replacementTail != null) {
                    updateReplacementCompensation(sourceFont, current, active.getSize(), sourceFont.isComposite() ? 2 : 1);
                    sourceTfSize = active.getSize();
                }
                if (sourceContentStream != null) {
                    sourceContentStream.setDecodedData(serializeOperators(ops));
                } else if (page != null) {
                    page.markContentsDirty();
                }
            }
        } catch (IOException e) {
            LOG.warning("Failed to write font size back to content stream: " + e.getMessage());
        }
    }

    /**
     * Schedules a deferred font write-back for {@code newFont} (assigned via
     * {@link TextState#setFont}). Seeds the font's default embed/subset flags so a
     * pre-save {@code getFont().isEmbedded()/isSubset()} is already correct —
     * embeddable fonts (real program bytes, non-Standard-14) default to
     * embedded+subset, Standard-14 / byte-less fonts to neither — then registers
     * this fragment with the owning document so the actual content-stream edit
     * runs at save time via {@link #flushPendingFontWriteBack()}. The deferral is
     * what lets a caller flip the flags after {@code setFont} (e.g.
     * {@code setSubset(false)}) and have the final state decide the output. When no
     * owning document is reachable (a detached fragment) the write-back runs now.
     *
     * @param newFont the font assigned to this fragment
     */
    void scheduleFontWriteBack(org.aspose.pdf.text.Font newFont) {
        if (newFont != null) {
            byte[] bytes = newFont.getFontData();
            boolean embeddable = bytes != null && bytes.length > 0 && !isStandard14(newFont.getName());
            newFont.setEmbedded(embeddable);
            newFont.setSubset(embeddable);
        }
        this.pendingFont = newFont;
        org.aspose.pdf.Document doc = page != null ? page.getOwningDocument() : null;
        if (doc != null) {
            if (!pendingFontRegistered) {
                doc.addPendingFontWriteBack(this);
                pendingFontRegistered = true;
            }
        } else {
            // Detached fragment: no save hook will fire, so write back eagerly.
            flushPendingFontWriteBack();
        }
    }

    /**
     * Schedules embedding an existing (originally non-embedded) document font in
     * place, triggered by {@code getFont().setEmbedded(true)} (FontTests.
     * Embed_ExistingFont1). Unlike {@link #scheduleFontWriteBack}, the font dict
     * and its encoding are kept — only the program bytes are injected into the
     * descriptor on save. No-op when nothing changed or no save hook is reachable.
     *
     * @param font the existing font to embed
     */
    void scheduleEmbedExisting(org.aspose.pdf.text.Font font) {
        if (font == null || pendingEmbedExistingFont == font) {
            return;
        }
        pendingEmbedExistingFont = font;
        org.aspose.pdf.Document doc = page != null ? page.getOwningDocument() : null;
        if (doc != null) {
            if (!pendingFontRegistered) {
                doc.addPendingFontWriteBack(this);
                pendingFontRegistered = true;
            }
        } else {
            flushPendingFontWriteBack();
        }
    }

    /**
     * Runs the deferred font write-backs scheduled by {@link #scheduleFontWriteBack}
     * and {@link #scheduleEmbedExisting}. Invoked from
     * {@code Document.flushDirtyPages()} at save time. For a {@code setFont}
     * replacement it picks the output path from the font's final flags (embeddable
     * + subset -> embed, else simple non-embedded by-name); for an embed-existing
     * request it injects the program into the current font's descriptor.
     */
    public void flushPendingFontWriteBack() {
        org.aspose.pdf.text.Font replacement = pendingFont;
        org.aspose.pdf.text.Font embedExisting = pendingEmbedExistingFont;
        pendingFont = null;
        pendingEmbedExistingFont = null;
        pendingFontRegistered = false;
        if (replacement != null) {
            applyFontToSource(replacement);
        }
        if (embedExisting != null) {
            applyEmbedExistingToSource(embedExisting);
        }
    }

    /**
     * Re-draws this fragment's glyphs with {@code newFont} in the source content
     * stream (Aspose semantics: {@code absorbedFragment.getTextState().setFont(f)}
     * must survive save/reload). Only handles an embeddable TrueType {@code Font}
     * (non-null {@link org.aspose.pdf.text.Font#getFontData()}); Standard-14
     * replacements carry no bytes and keep the legacy by-name behaviour.
     * <p>
     * Steps: (1) build/reuse an embedded Type0 (Identity-H, {@code /FontFile2})
     * resource on the page via {@link org.aspose.pdf.engine.font.ttf.Type0FontBuilder};
     * (2) re-encode the governing show operator's text to 2-byte glyph indices;
     * (3) bracket that operator with a {@code Tf} selecting the new resource and a
     * {@code Tf} restoring the previous font so surrounding text is untouched.
     *
     * @param newFont the replacement font (must carry TrueType bytes)
     */
    void applyFontToSource(org.aspose.pdf.text.Font newFont) {
        if (newFont == null || sourceOperatorIndex < 0 || page == null) {
            return;
        }
        byte[] ttf = newFont.getFontData();
        if (ttf == null || ttf.length == 0 || isStandard14(newFont.getName())
                || !newFont.isSubset()) {
            // Non-embedded output path. Taken for Standard-14 replacements
            // (Courier/Times-Roman/…, which carry no bytes), and for an otherwise
            // embeddable font the caller explicitly de-subset (setSubset(false) /
            // setEmbedded(false)): an embedded replacement is always subset, so
            // "not subset" means "not embedded" — register a simple by-name
            // resource and re-encode with WinAnsi (FontTests.*NonSubset*).
            applySimpleFontToSource(newFont);
            return;
        }
        // Embeddable font kept as a subset => embed it. The default flags were
        // seeded in scheduleFontWriteBack; reaching here means they survived to
        // save time, so the font really is embedded.
        newFont.setEmbedded(true);
        try {
            OperatorCollection ops = sourceOperators != null
                    ? sourceOperators
                    : page.getContents();
            if (ops == null) {
                return;
            }
            int idx = sourceOperatorIndex;
            if (sourceOperator != null) {
                int refreshed = indexOfByIdentity(ops, sourceOperator);
                if (refreshed >= 0) idx = refreshed;
            }
            if (idx < 0 || idx >= ops.size()) {
                return;
            }
            Operator showOp = ops.getAt(idx);
            String opText = replacementOperatorText != null
                    ? replacementOperatorText : getOpText(showOp);
            if (opText == null || opText.isEmpty()) {
                return;
            }

            // Text-state parameters survive BT/ET; q/Q save and restore them.
            SelectFont governing = findActiveFontBefore(ops, idx);
            double size = governing != null ? governing.getSize()
                    : (sourceTfSize > 0 ? sourceTfSize : getTextState().getFontSize());
            if (size <= 0) size = 1.0;

            // Register (or reuse) the embedded font on the page and parse a reader
            // for Unicode -> glyph-id encoding.
            org.aspose.pdf.engine.font.ttf.TrueTypeReader reader =
                    new org.aspose.pdf.engine.font.ttf.TrueTypeReader(ttf);
            String resName = registerEmbeddedFontOnPage(newFont, ttf);
            if (resName == null) {
                return;
            }

            // Re-encode this operator's text as Identity-H glyph indices.
            byte[] gidBytes = encodeAsGlyphIndices(opText, reader);
            if (replacementTail != null) {
                org.aspose.pdf.engine.pdfobjects.PdfDictionary resources = sourceResources != null
                        ? sourceResources : page.getResources().getPdfDictionary();
                org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts = asDict(resources.get("Font"));
                org.aspose.pdf.engine.pdfobjects.PdfDictionary fd = fonts == null ? null : asDict(fonts.get(resName));
                if (fd != null) {
                    PdfFont written = PdfFont.fromDictionary(fd,
                            page.getOwningDocument() == null ? null : page.getOwningDocument().getParser());
                    updateReplacementCompensation(written, gidBytes, size, 2);
                    sourceFont = written;
                    sourceFontName = resName;
                }
            }
            List<PdfBase> operand = new ArrayList<>(1);
            operand.add(new PdfString(gidBytes));
            ops.setAt(idx, new ShowText(operand));
            // Bracket with Tf(new)…Tf(restore). Insert the restore first so the
            // earlier insertion's index shift does not disturb it.
            if (governing != null) {
                ops.addAt(idx + 1, new SelectFont(governing.getFontName(), governing.getSize()));
            }
            ops.addAt(idx, new SelectFont(resName, size));

            // FontReplace.RemoveUnusedFonts: retire the displaced font so an
            // embedded replacement does not leave the original /Font entry (and
            // its font program) behind. removeUnusedFontResources repoints any
            // lingering selections of it — including the restore Tf bracketed in
            // above — at the embedded resource, then drops the now-unreferenced
            // entries (FontTests.Replace_Font_Subset expects a single font).
            if (editOptions != null
                    && editOptions.getFontReplaceBehavior() == TextEditOptions.FontReplace.RemoveUnusedFonts) {
                if (governing != null && governing.getFontName() != null) {
                    recordReplacedFont(governing.getFontName());
                }
                removeUnusedFontResources(ops, resName);
            }

            if (sourceContentStream != null) {
                sourceContentStream.setDecodedData(serializeOperators(ops));
            } else {
                page.markContentsDirty();
            }
            // A new font resource + rewritten content stream must survive reload.
            // An incremental append of a modified (form) content stream is not
            // reliably resolved on reopen (the appended xref entry can be shadowed
            // by the original), so force a full rewrite — it deduplicates objects
            // and serialises the in-memory edits cleanly.
            if (page.getOwningDocument() != null) {
                page.getOwningDocument().requestFullRewrite();
            }
        } catch (Exception e) {
            LOG.warning("Failed to write font change back to content stream: " + e.getMessage());
        }
    }

    /**
     * Writes back a Standard-14 (non-embedded) font replacement for this fragment.
     * Registers a simple {@code /Type1} resource (e.g. {@code /Courier}) in the
     * governing resources, repoints this fragment's active font-selection operator
     * at it, and re-encodes the show operator's text with WinAnsi single-byte
     * codes. When {@link TextEditOptions.FontReplace#RemoveUnusedFonts} is active,
     * prunes any {@code /Font} entries no longer referenced afterwards.
     *
     * @param newFont the Standard-14 replacement font
     */
    private void applySimpleFontToSource(org.aspose.pdf.text.Font newFont) {
        // Standard-14 fonts are neither embedded nor subset.
        newFont.setEmbedded(false);
        newFont.setSubset(false);
        try {
            OperatorCollection ops = sourceOperators != null ? sourceOperators : page.getContents();
            if (ops == null) {
                return;
            }
            int idx = sourceOperatorIndex;
            if (sourceOperator != null) {
                int refreshed = indexOfByIdentity(ops, sourceOperator);
                if (refreshed >= 0) idx = refreshed;
            }
            if (idx < 0 || idx >= ops.size()) {
                return;
            }
            Operator showOp = ops.getAt(idx);
            String opText = replacementOperatorText != null
                    ? replacementOperatorText : getOpText(showOp);
            if (opText == null || opText.isEmpty()) {
                return;
            }

            if (applySimpleFontToPartialRange(ops, idx, newFont)) return;

            // Register the simple font and apply it only to this show operator.
            // Adjacent operators can share the original Tf and must retain it.
            String resName = registerSimpleFontOnResources(newFont);
            if (resName == null) {
                return;
            }
            SelectFont governing = findActiveFontBefore(ops, idx);
            // Re-encode this operator's text as WinAnsi single-byte codes.
            byte[] enc = encodeWinAnsi(opText);
            if (replacementTail != null) {
                org.aspose.pdf.engine.pdfobjects.PdfDictionary resources = sourceResources != null
                        ? sourceResources : page.getResources().getPdfDictionary();
                org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts = asDict(resources.get("Font"));
                org.aspose.pdf.engine.pdfobjects.PdfDictionary fd = fonts == null ? null : asDict(fonts.get(resName));
                if (fd != null) {
                    PdfFont written = PdfFont.fromDictionary(fd,
                            page.getOwningDocument() == null ? null : page.getOwningDocument().getParser());
                    double size = governing != null ? governing.getSize() : sourceTfSize;
                    updateReplacementCompensation(written, enc, size, 1);
                    sourceFont = written;
                    sourceFontName = resName;
                }
            }
            List<PdfBase> operand = new ArrayList<>(1);
            operand.add(new PdfString(enc));
            ops.setAt(idx, new ShowText(operand));

            double size = governing != null ? governing.getSize()
                    : sourceTfSize > 0 ? sourceTfSize : getTextState().getFontSize();
            if (size <= 0) size = 1.0;
            if (governing != null) {
                String oldName = governing.getFontName();
                if (oldName != null) {
                    if (!oldName.equals(resName)) recordReplacedFont(oldName);
                    ops.addAt(idx + 1, new SelectFont(oldName, governing.getSize()));
                }
            }
            ops.addAt(idx, new SelectFont(resName, size));

            if (editOptions != null
                    && editOptions.getFontReplaceBehavior() == TextEditOptions.FontReplace.RemoveUnusedFonts) {
                removeUnusedFontResources(ops, resName);
            }

            if (sourceContentStream != null) {
                sourceContentStream.setDecodedData(serializeOperators(ops));
            } else {
                page.markContentsDirty();
            }
            if (page.getOwningDocument() != null) {
                page.getOwningDocument().requestFullRewrite();
            }
        } catch (Exception e) {
            LOG.warning("Failed to write Standard-14 font change back: " + e.getMessage());
        }
    }

    /**
     * Applies a simple font only to a verified substring of one show operator.
     * Retained TJ adjustments remain in their original order; adjustments within
     * the changed run belonged to the old font (ISO 32000-1, 9.4.3).
     */
    private boolean applySimpleFontToPartialRange(OperatorCollection ops, int idx, Font newFont) throws IOException {
        if (sourceFont == null || sourceFont.isComposite() || sourceTextStart < 0 || getText().isEmpty()
                || (lastSourceOperator != null && sourceOperator != lastSourceOperator)
                || (editOptions != null && editOptions.getFontReplaceBehavior()
                    == TextEditOptions.FontReplace.RemoveUnusedFonts)) return false;
        Operator original = ops.getAt(idx);
        byte[] raw = rawOpBytes(original);
        if (raw == null) return false;
        String decoded = sourceFont.decode(raw);
        if (decoded == null || decoded.length() != raw.length) return false;
        for (byte code : raw) if (sourceFont.decode(new byte[]{code}).length() != 1) return false;
        int start = findBestReplacementStart(decoded, getText());
        int end = start + getText().length();
        if (start < 0 || end > raw.length || (start == 0 && end == raw.length)) return false;
        for (int i = 0; i < getText().length(); i++) {
            char ch = getText().charAt(i);
            if (ch < 32 || ch > 126) return false;
        }
        SelectFont governing = findActiveFontBefore(ops, idx);
        if (governing == null || governing.getSize() <= 0) return false;
        PdfArray parts = new PdfArray();
        if (original instanceof ShowText) parts.add(new PdfString(raw));
        else if ("TJ".equals(original.getName()) && original.getOperands() != null
                && !original.getOperands().isEmpty() && original.getOperands().get(0) instanceof PdfArray)
            parts = (PdfArray) original.getOperands().get(0);
        else return false;
        PdfArray before = new PdfArray(), after = new PdfArray();
        int offset = 0;
        for (PdfBase part : parts) {
            if (part instanceof PdfString) {
                byte[] bytes = ((PdfString) part).getBytes();
                int left = Math.max(0, Math.min(bytes.length, start - offset));
                int right = Math.max(0, Math.min(bytes.length, end - offset));
                if (left > 0) before.add(new PdfString(java.util.Arrays.copyOfRange(bytes, 0, left)));
                if (right < bytes.length) after.add(new PdfString(java.util.Arrays.copyOfRange(bytes, right, bytes.length)));
                offset += bytes.length;
            } else if (part instanceof PdfFloat || part instanceof org.aspose.pdf.engine.pdfobjects.PdfInteger) {
                // Kerning within the changed range belongs to its original font.
                if (offset <= start) before.add(part);
                else if (offset >= end) after.add(part);
            } else return false;
        }
        String resource = registerSimpleFontOnResources(newFont);
        if (resource == null) return false;
        List<PdfBase> operands = new ArrayList<>();
        operands.add(before);
        ops.setAt(idx, new SetGlyphsPositionShowText(operands));
        ops.addAt(idx + 1, new SelectFont(resource, governing.getSize()));
        List<PdfBase> replacement = new ArrayList<>();
        replacement.add(new PdfString(encodeWinAnsi(getText())));
        ShowText newShow = new ShowText(replacement);
        ops.addAt(idx + 2, newShow);
        ops.addAt(idx + 3, new SelectFont(governing.getFontName(), governing.getSize()));
        List<PdfBase> tail = new ArrayList<>(); tail.add(after);
        ops.addAt(idx + 4, new SetGlyphsPositionShowText(tail));
        sourceOperator = newShow; lastSourceOperator = newShow;
        sourceOperatorIndex = idx + 2; lastSourceOperatorIndex = idx + 2;
        sourceTextStart = 0; sourceTextLength = getText().length();
        org.aspose.pdf.engine.pdfobjects.PdfDictionary resources = sourceResources != null
                ? sourceResources : page.getResources().getPdfDictionary();
        org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts = asDict(resources.get("Font"));
        org.aspose.pdf.engine.pdfobjects.PdfDictionary fd = fonts == null ? null : asDict(fonts.get(resource));
        if (fd != null) sourceFont = PdfFont.fromDictionary(fd,
                page.getOwningDocument() == null ? null : page.getOwningDocument().getParser());
        sourceFontName = resource; simpleReverseMap = null;
        if (sourceContentStream != null) sourceContentStream.setDecodedData(serializeOperators(ops));
        else if (page != null) page.markContentsDirty();
        if (page != null && page.getOwningDocument() != null) page.getOwningDocument().requestFullRewrite();
        return true;
    }

    /**
     * Embeds an existing (originally non-embedded) simple font in place: resolves
     * the font program (the font's own bytes, else the system face by name) and
     * injects it into the governing font's {@code /FontDescriptor} as
     * {@code /FontFile2}, leaving the font dictionary, subtype and encoding intact
     * so the already-drawn text is unaffected. The whole program is embedded (no
     * subsetting), so a reload reports {@code isEmbedded() == true} and
     * {@code isSubset() == false} (FontTests.Embed_ExistingFont1).
     *
     * @param font the existing font to embed
     */
    private void applyEmbedExistingToSource(org.aspose.pdf.text.Font font) {
        if (font == null || page == null) {
            return;
        }
        try {
            byte[] ttf = font.getFontData();
            if (ttf == null || ttf.length == 0) {
                ttf = org.aspose.pdf.engine.font.ttf.FontDiskLookup.loadByName(font.getName());
            }
            // Only a TrueType program embeds as /FontFile2; bail if unresolved or
            // an OpenType/CFF face (no simple-font FontFile3 path wired here).
            if (ttf == null || ttf.length == 0
                    || org.aspose.pdf.engine.font.ttf.Type0FontBuilder.isOpenTypeCff(ttf)) {
                LOG.fine(() -> "Embed-existing skipped: no TrueType program for " + font.getName());
                return;
            }

            // Governing font resource for this fragment: the name selected by the
            // active Tf in scope (walk back within the text object), else the
            // fragment's recorded source font name.
            OperatorCollection ops = sourceOperators != null ? sourceOperators : page.getContents();
            String resName = null;
            if (ops != null) {
                int idx = sourceOperatorIndex;
                if (sourceOperator != null) {
                    int refreshed = indexOfByIdentity(ops, sourceOperator);
                    if (refreshed >= 0) idx = refreshed;
                }
                for (int i = Math.min(idx, ops.size()) - 1; i >= 0; i--) {
                    Operator op = ops.getAt(i);
                    if (op instanceof SelectFont) { resName = ((SelectFont) op).getFontName(); break; }
                    if (op instanceof BT || op instanceof ET) break;
                }
            }
            if (resName == null) {
                resName = sourceFontName;
            }
            if (resName != null && resName.startsWith("/")) {
                resName = resName.substring(1);
            }

            org.aspose.pdf.engine.pdfobjects.PdfDictionary resDict = sourceResources;
            if (resDict == null) {
                org.aspose.pdf.Resources pr = page.getResources();
                if (pr == null) return;
                resDict = pr.getPdfDictionary();
            }
            org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts = asDict(resDict.get("Font"));
            if (fonts == null) return;
            org.aspose.pdf.engine.pdfobjects.PdfDictionary fontDict =
                    resName != null ? asDict(fonts.get(resName)) : null;
            if (fontDict == null) {
                // Fall back to the single font whose /BaseFont matches this font.
                String want = font.getName() != null ? font.getName().replace(" ", "") : null;
                for (PdfName key : fonts.keySet()) {
                    org.aspose.pdf.engine.pdfobjects.PdfDictionary fd = asDict(fonts.get(key));
                    if (fd == null || want == null) continue;
                    String base = fd.getNameAsString("BaseFont");
                    // Drop any "ABCDEF+" subset tag before comparing.
                    if (base != null && base.length() > 7 && base.charAt(6) == '+') {
                        base = base.substring(7);
                    }
                    if (want.equals(base)) {
                        fontDict = fd;
                        break;
                    }
                }
            }
            if (fontDict == null) return;

            // Obtain (or create) the descriptor and attach the embedded program.
            org.aspose.pdf.engine.pdfobjects.PdfDictionary descriptor =
                    asDict(fontDict.get("FontDescriptor"));
            if (descriptor == null) {
                descriptor = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
                descriptor.set(PdfName.of("Type"), PdfName.of("FontDescriptor"));
                descriptor.set(PdfName.of("FontName"),
                        PdfName.of(font.getName() != null ? font.getName().replace(" ", "") : "Font"));
                descriptor.set(PdfName.of("Flags"), org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(32));
                fontDict.set(PdfName.of("FontDescriptor"), descriptor);
            }
            org.aspose.pdf.engine.pdfobjects.PdfStream fontFile =
                    new org.aspose.pdf.engine.pdfobjects.PdfStream();
            fontFile.set(PdfName.of("Length1"),
                    org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(ttf.length));
            fontFile.setDecodedData(ttf);
            descriptor.set(PdfName.of("FontFile2"), fontFile);

            if (sourceContentStream == null) {
                page.markContentsDirty();
            }
            if (page.getOwningDocument() != null) {
                page.getOwningDocument().requestFullRewrite();
            }
        } catch (Exception e) {
            LOG.warning("Failed to embed existing font in place: " + e.getMessage());
        }
    }

    /**
     * Registers (or reuses) a non-embedded {@code /Type1} font resource for the
     * given Standard-14 font in the governing resource dictionary, returning its
     * resource name.
     *
     * @param newFont the Standard-14 font
     * @return the resource name, or null on failure
     */
    private String registerSimpleFontOnResources(org.aspose.pdf.text.Font newFont) {
        try {
            org.aspose.pdf.engine.pdfobjects.PdfDictionary resDict = sourceResources;
            if (resDict == null) {
                org.aspose.pdf.Resources pr = page.getResources();
                if (pr == null) return null;
                resDict = pr.getPdfDictionary();
            }
            org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts = asDict(resDict.get("Font"));
            if (fonts == null) {
                fonts = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
                resDict.set(PdfName.of("Font"), fonts);
            }
            String baseFont = newFont.getName() != null
                    ? newFont.getName().replaceAll("\\s+", "") : "Helvetica";
            // Reuse an already-registered simple copy of the same base font.
            for (PdfName key : fonts.keySet()) {
                org.aspose.pdf.engine.pdfobjects.PdfDictionary fd = asDict(fonts.get(key));
                if (fd != null && baseFont.equals(fd.getNameAsString("BaseFont"))
                        && "Type1".equals(fd.getNameAsString("Subtype"))
                        && fd.get("FontDescriptor") == null
                        && fd.get("ToUnicode") == null
                        && "WinAnsiEncoding".equals(fd.getNameAsString("Encoding"))) {
                    return key.getName();
                }
            }
            org.aspose.pdf.engine.pdfobjects.PdfDictionary fontDict =
                    new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            fontDict.set(PdfName.TYPE, PdfName.of("Font"));
            fontDict.set(PdfName.of("Subtype"), PdfName.of("Type1"));
            fontDict.set(PdfName.of("BaseFont"), PdfName.of(baseFont));
            fontDict.set(PdfName.of("Encoding"), PdfName.of("WinAnsiEncoding"));
            // Aspose names replacement fonts F0, F1, … — tests assert on "F0".
            String resName = freshSimpleFontResourceName(fonts);
            fonts.set(PdfName.of(resName), fontDict);
            return resName;
        } catch (Exception e) {
            LOG.warning("Failed to register simple font: " + e.getMessage());
            return null;
        }
    }

    /**
     * Removes {@code /Font} entries from the governing resources that are no longer
     * referenced by any {@code Tf} (SelectFont) operator in {@code ops}. Used for
     * {@link TextEditOptions.FontReplace#RemoveUnusedFonts}.
     *
     * @param ops the operator collection governing the edited stream
     */
    private void removeUnusedFontResources(OperatorCollection ops, String resName) {
        try {
            org.aspose.pdf.engine.pdfobjects.PdfDictionary resDict = sourceResources;
            if (resDict == null) {
                org.aspose.pdf.Resources pr = page.getResources();
                if (pr == null) return;
                resDict = pr.getPdfDictionary();
            }
            org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts = asDict(resDict.get("Font"));
            if (fonts == null) return;
            java.util.Set<String> replaced = replacedFontsFor(resDict);
            // RemoveUnusedFonts implies wholesale consolidation onto the
            // replacement font: treat every other /Font entry as replaced so text
            // the absorber did not surface as a fragment (e.g. whitespace-only or
            // skipped runs) does not keep an original font alive.
            for (PdfName key : fonts.keySet()) {
                if (!key.getName().equals(resName)) {
                    replaced.add(key.getName());
                }
            }
            // Retire any lingering Tf selections of a font that was replaced away
            // (e.g. a leading Tf that governed only empty runs) by repointing them
            // at the replacement resource, so the old font is truly unreferenced.
            for (int i = 0; i < ops.size(); i++) {
                if (ops.getAt(i) instanceof SelectFont) {
                    SelectFont sf = (SelectFont) ops.getAt(i);
                    String n = sf.getFontName();
                    String bare = n == null ? null : (n.startsWith("/") ? n.substring(1) : n);
                    if (bare != null && replaced.contains(bare) && !bare.equals(resName)) {
                        ops.setAt(i, new SelectFont(resName, sf.getSize()));
                    }
                }
            }
            // Compute the still-referenced set from the (repointed) operators.
            java.util.Set<String> used = new java.util.HashSet<>();
            for (int i = 0; i < ops.size(); i++) {
                if (ops.getAt(i) instanceof SelectFont) {
                    String n = ((SelectFont) ops.getAt(i)).getFontName();
                    if (n != null) used.add(n.startsWith("/") ? n.substring(1) : n);
                }
            }
            java.util.List<PdfName> toRemove = new ArrayList<>();
            for (PdfName key : fonts.keySet()) {
                if (!used.contains(key.getName())) {
                    toRemove.add(key);
                }
            }
            // Object subtrees reachable only from the removed fonts (their
            // FontDescriptor/FontFile programs) become orphans — collect them so
            // the writer drops the embedded bytes, then subtract anything still
            // reachable from a kept font to avoid deleting shared objects.
            java.util.Set<org.aspose.pdf.engine.pdfobjects.PdfObjectKey> orphanKeys = new java.util.HashSet<>();
            java.util.Set<org.aspose.pdf.engine.pdfobjects.PdfObjectKey> keptKeys = new java.util.HashSet<>();
            for (PdfName key : fonts.keySet()) {
                if (toRemove.contains(key)) {
                    collectSubtreeKeys(fonts.get(key), orphanKeys, new java.util.HashSet<>());
                } else {
                    collectSubtreeKeys(fonts.get(key), keptKeys, new java.util.HashSet<>());
                }
            }
            orphanKeys.removeAll(keptKeys);
            for (PdfName key : toRemove) {
                fonts.remove(key);
            }
            if (!orphanKeys.isEmpty() && page != null && page.getOwningDocument() != null) {
                page.getOwningDocument().removeParserObjects(orphanKeys);
            }
        } catch (Exception e) {
            LOG.warning("Failed to remove unused fonts: " + e.getMessage());
        }
    }

    /**
     * Collects the object keys of every indirect object reachable from {@code v}
     * (dictionaries, arrays, streams, references). Used to find the embedded-font
     * object subtree so it can be pruned when the font is removed.
     *
     * @param v    the value to walk
     * @param out  accumulates reachable object keys
     * @param seen guards against reference cycles
     */
    private static void collectSubtreeKeys(PdfBase v,
            java.util.Set<org.aspose.pdf.engine.pdfobjects.PdfObjectKey> out,
            java.util.Set<org.aspose.pdf.engine.pdfobjects.PdfObjectKey> seen) {
        if (v == null) return;
        if (v instanceof org.aspose.pdf.engine.pdfobjects.PdfObjectReference) {
            org.aspose.pdf.engine.pdfobjects.PdfObjectReference ref =
                    (org.aspose.pdf.engine.pdfobjects.PdfObjectReference) v;
            org.aspose.pdf.engine.pdfobjects.PdfObjectKey k = ref.getKey();
            if (k != null) {
                if (!seen.add(k)) return;
                out.add(k);
            }
            try { collectSubtreeKeys(ref.dereference(), out, seen); } catch (Exception ignore) {}
            return;
        }
        if (v instanceof org.aspose.pdf.engine.pdfobjects.PdfDictionary) {
            org.aspose.pdf.engine.pdfobjects.PdfDictionary d =
                    (org.aspose.pdf.engine.pdfobjects.PdfDictionary) v;
            for (PdfName key : d.keySet()) {
                collectSubtreeKeys(d.get(key), out, seen);
            }
        } else if (v instanceof org.aspose.pdf.engine.pdfobjects.PdfArray) {
            org.aspose.pdf.engine.pdfobjects.PdfArray a =
                    (org.aspose.pdf.engine.pdfobjects.PdfArray) v;
            for (int i = 0; i < a.size(); i++) {
                collectSubtreeKeys(a.get(i), out, seen);
            }
        }
    }

    /** Font resource names displaced by a Standard-14 replacement, per resource dict. */
    private static final java.util.Map<org.aspose.pdf.engine.pdfobjects.PdfDictionary,
            java.util.Set<String>> REPLACED_FONTS = new java.util.WeakHashMap<>();

    /** Records {@code oldName} (bare, no leading '/') as replaced in the governing resources. */
    private void recordReplacedFont(String oldName) {
        org.aspose.pdf.engine.pdfobjects.PdfDictionary resDict = sourceResources;
        if (resDict == null && page != null && page.getResources() != null) {
            resDict = page.getResources().getPdfDictionary();
        }
        if (resDict == null) return;
        String bare = oldName.startsWith("/") ? oldName.substring(1) : oldName;
        replacedFontsFor(resDict).add(bare);
    }

    /** Returns (creating if needed) the replaced-font-name set for {@code resDict}. */
    private static java.util.Set<String> replacedFontsFor(
            org.aspose.pdf.engine.pdfobjects.PdfDictionary resDict) {
        synchronized (REPLACED_FONTS) {
            return REPLACED_FONTS.computeIfAbsent(resDict, k -> new java.util.HashSet<>());
        }
    }

    /** True when {@code name} is one of the 14 standard PDF fonts (subset tag ignored). */
    private static boolean isStandard14(String name) {
        if (name == null) return false;
        String n = name.contains("+") ? name.substring(name.indexOf('+') + 1) : name;
        switch (n) {
            case "Courier": case "Courier-Bold": case "Courier-Oblique": case "Courier-BoldOblique":
            case "Helvetica": case "Helvetica-Bold": case "Helvetica-Oblique": case "Helvetica-BoldOblique":
            case "Times-Roman": case "Times-Bold": case "Times-Italic": case "Times-BoldItalic":
            case "Symbol": case "ZapfDingbats":
                return true;
            default:
                return false;
        }
    }

    /** Encodes {@code text} to WinAnsi single-byte codes (non-representable → '?'). */
    private static byte[] encodeWinAnsi(String text) {
        byte[] out = new byte[text.length()];
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            out[i] = (c > 0 && c < 0x100) ? (byte) c : (byte) '?';
        }
        return out;
    }

    /** Encodes {@code text} as big-endian 2-byte glyph indices via the font's cmap. */
    private static byte[] encodeAsGlyphIndices(String text,
            org.aspose.pdf.engine.font.ttf.TrueTypeReader reader) {
        byte[] out = new byte[text.length() * 2];
        for (int i = 0; i < text.length(); i++) {
            int gid = reader.getGlyphId(text.charAt(i));
            out[2 * i] = (byte) (gid >>> 8);
            out[2 * i + 1] = (byte) gid;
        }
        return out;
    }

    /**
     * Adds an embedded Type0 font built from {@code ttf} to this page's
     * {@code /Resources/Font}, returning its resource name. If a matching
     * embedded font (same {@code /BaseFont}) is already present it is reused so
     * repeated replacements do not bloat the resources.
     *
     * @return the resource name (e.g. {@code "FT0"}), or null on failure
     */
    private String registerEmbeddedFontOnPage(org.aspose.pdf.text.Font newFont, byte[] ttf) {
        try {
            // Register in the resources that govern the edited stream — a Form
            // XObject's own /Resources when the text lives inside a form, else
            // the page resources. Adding to the page would leave /FTn undefined
            // in the form and break both rendering and extraction.
            org.aspose.pdf.engine.pdfobjects.PdfDictionary resDict = sourceResources;
            if (resDict == null) {
                org.aspose.pdf.Resources pr = page.getResources();
                if (pr == null) return null;
                resDict = pr.getPdfDictionary();
            }
            org.aspose.pdf.engine.pdfobjects.PdfBase fb = resDict.get("Font");
            if (fb instanceof org.aspose.pdf.engine.pdfobjects.PdfObjectReference) {
                try { fb = ((org.aspose.pdf.engine.pdfobjects.PdfObjectReference) fb).dereference(); }
                catch (Exception ignore) { fb = null; }
            }
            org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts =
                    fb instanceof org.aspose.pdf.engine.pdfobjects.PdfDictionary
                            ? (org.aspose.pdf.engine.pdfobjects.PdfDictionary) fb : null;
            if (fonts == null) {
                fonts = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
                resDict.set(PdfName.of("Font"), fonts);
            }
            String rawName = newFont.getName() != null ? newFont.getName() : "EmbeddedFont";
            String baseName = rawName.replaceAll("\\s+", "");
            // A subset-marked font gets the conventional 6-letter "+"-suffixed tag
            // on its /BaseFont so a reload reports getFont().isSubset() == true
            // (Aspose subsets embedded fonts by default).
            if (newFont.isSubset()) {
                baseName = "AAAAAA+" + baseName;
            }

            // Reuse an already-registered embedded copy of the same font.
            for (PdfName key : fonts.keySet()) {
                PdfBase v = fonts.get(key);
                org.aspose.pdf.engine.pdfobjects.PdfDictionary fd = asDict(v);
                if (fd != null && baseName.equals(fd.getNameAsString("BaseFont"))
                        && "Type0".equals(fd.getNameAsString("Subtype"))) {
                    return key.getName();
                }
            }

            org.aspose.pdf.engine.font.ttf.Type0FontBuilder.Result built =
                    org.aspose.pdf.engine.font.ttf.Type0FontBuilder.buildLatin(baseName, ttf);
            String resName = freshFontResourceName(fonts);
            fonts.set(PdfName.of(resName), built.type0Font);
            return resName;
        } catch (Exception e) {
            LOG.warning("Failed to register embedded font on page: " + e.getMessage());
            return null;
        }
    }

    /** Dereferences {@code v} to a dictionary if possible, else null. */
    private static org.aspose.pdf.engine.pdfobjects.PdfDictionary asDict(PdfBase v) {
        if (v instanceof org.aspose.pdf.engine.pdfobjects.PdfObjectReference) {
            try { v = ((org.aspose.pdf.engine.pdfobjects.PdfObjectReference) v).dereference(); }
            catch (Exception e) { return null; }
        }
        return v instanceof org.aspose.pdf.engine.pdfobjects.PdfDictionary
                ? (org.aspose.pdf.engine.pdfobjects.PdfDictionary) v : null;
    }

    /** Returns a font resource name not already present in {@code fonts}. */
    private static String freshFontResourceName(org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts) {
        for (int i = 0; ; i++) {
            String name = "FT" + i;
            if (fonts.get(PdfName.of(name)) == null) {
                return name;
            }
        }
    }

    /** Returns a Standard-14 replacement resource name ({@code F0}, {@code F1}, …). */
    private static String freshSimpleFontResourceName(org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts) {
        for (int i = 0; ; i++) {
            String name = "F" + i;
            if (fonts.get(PdfName.of(name)) == null) {
                return name;
            }
        }
    }

    /** Returns the 0-based index of an operator or its current replacement, or -1. */
    private static int indexOfByIdentity(OperatorCollection ops, Operator op) {
        return ops.indexOfCurrentVersion(op);
    }

    /** Isolates a single-byte substring so its font size does not affect neighboring glyphs. */
    private boolean isolateSizedPartialReplacement(OperatorCollection ops, int idx, double newSize, double oldSize) throws IOException {
        if (sourceFont == null || sourceFont.isComposite() || oldSize <= 0 || getText().isEmpty()
                || (editOptions != null && editOptions.getFontReplaceBehavior()
                    == TextEditOptions.FontReplace.RemoveUnusedFonts)) return false;
        Operator op = ops.getAt(idx);
        byte[] raw = rawOpBytes(op);
        if (raw == null) return false;
        String decoded = sourceFont.decode(raw), text = getText();
        if (decoded == null || decoded.length() != raw.length) return false;
        for (byte code : raw) if (sourceFont.decode(new byte[]{code}).length() != 1) return false;
        int start = findBestReplacementStart(decoded, text), end = start + text.length();
        if (start < 0 || end > raw.length || (start == 0 && end == raw.length)) return false;
        PdfArray parts = new PdfArray();
        if (op instanceof ShowText) parts.add(new PdfString(raw));
        else if ("TJ".equals(op.getName()) && op.getOperands().get(0) instanceof PdfArray)
            parts = (PdfArray) op.getOperands().get(0);
        else return false;
        PdfArray before = new PdfArray(), after = new PdfArray();
        int offset = 0;
        for (PdfBase part : parts) {
            if (part instanceof PdfString) {
                byte[] bytes = ((PdfString) part).getBytes();
                int left = Math.max(0, Math.min(bytes.length, start - offset));
                int right = Math.max(0, Math.min(bytes.length, end - offset));
                if (left > 0) before.add(new PdfString(java.util.Arrays.copyOfRange(bytes, 0, left)));
                if (right < bytes.length) after.add(new PdfString(java.util.Arrays.copyOfRange(bytes, right, bytes.length)));
                offset += bytes.length;
            } else if (part instanceof PdfFloat || part instanceof org.aspose.pdf.engine.pdfobjects.PdfInteger) {
                if (offset <= start) before.add(part); else if (offset >= end) after.add(part);
                else return false;
            } else return false;
        }
        SelectFont governing = findActiveFontBefore(ops, idx);
        if (governing == null || governing.getSize() <= 0) return false;
        double newTf = governing.getSize() * newSize / oldSize;
        byte[] selected = java.util.Arrays.copyOfRange(raw, start, end);
        replacementTail = new PdfArray();
        replacementTail.add(new PdfFloat(0));
        for (PdfBase part : after) replacementTail.add(part);
        replacementTailTf = governing.getSize();
        updateReplacementCompensation(sourceFont, selected, newTf, 1);
        List<PdfBase> operand = new ArrayList<>(); operand.add(before);
        ops.setAt(idx, new SetGlyphsPositionShowText(operand));
        ops.addAt(idx + 1, new SelectFont(governing.getFontName(), newTf));
        List<PdfBase> shown = new ArrayList<>(); shown.add(new PdfString(selected));
        ShowText newShow = new ShowText(shown); ops.addAt(idx + 2, newShow);
        ops.addAt(idx + 3, new SelectFont(governing.getFontName(), governing.getSize()));
        List<PdfBase> tailOperand = new ArrayList<>(); tailOperand.add(replacementTail);
        ops.addAt(idx + 4, new SetGlyphsPositionShowText(tailOperand));
        sourceOperator = newShow; lastSourceOperator = newShow;
        sourceOperatorIndex = idx + 2; lastSourceOperatorIndex = idx + 2;
        sourceTextStart = 0; sourceTextLength = text.length(); sourceTfSize = newTf;
        if (sourceContentStream != null) sourceContentStream.setDecodedData(serializeOperators(ops));
        else page.markContentsDirty();
        if (page.getOwningDocument() != null) page.getOwningDocument().requestFullRewrite();
        return true;
    }

    /** Preserves the following text's advance using TJ text-space units (ISO 32000-1, 9.4.3). */
    private void updateReplacementCompensation(PdfFont font, byte[] bytes, double size, int stride) {
        if (replacementTail == null || font == null || bytes.length % stride != 0) return;
        double advance = 0;
        for (int i = 0; i < bytes.length; i += stride) {
            int code = bytes[i] & 255;
            if (stride == 2) code = (code << 8) | (bytes[i + 1] & 255);
            advance += font.getWidth(code) * font.getWidthUnitScale() * size + getTextState().getCharacterSpacing();
            if (stride == 1 && code == 32) advance += getTextState().getWordSpacing();
        }
        replacementTail.set(0, new PdfFloat((advance - originalReplacementAdvance) * 1000 / replacementTailTf));
    }

    /** Measures a verified one-byte range, including internal TJ adjustments. */
    private double measurePartialAdvance(OperatorCollection ops, int idx, String text) throws IOException {
        if (sourceFont == null || sourceFont.isComposite() || text == null || text.isEmpty()
                || (lastSourceOperator != null && sourceOperator != lastSourceOperator)) return Double.NaN;
        Operator op = ops.getAt(idx);
        byte[] raw = rawOpBytes(op);
        if (raw == null) return Double.NaN;
        String decoded = sourceFont.decode(raw);
        if (decoded == null || decoded.length() != raw.length) return Double.NaN;
        for (byte code : raw) if (sourceFont.decode(new byte[]{code}).length() != 1) return Double.NaN;
        int start = findBestReplacementStart(decoded, text), end = start + text.length();
        if (start < 0 || end > raw.length || (start == 0 && end == raw.length) || sourceTfSize <= 0) return Double.NaN;
        double advance = 0;
        for (int i = start; i < end; i++) {
            int code = raw[i] & 255;
            advance += sourceFont.getWidth(code) * sourceFont.getWidthUnitScale() * sourceTfSize
                    + getTextState().getCharacterSpacing();
            if (code == 32) advance += getTextState().getWordSpacing();
        }
        if ("TJ".equals(op.getName())) {
            if (!(op.getOperands().get(0) instanceof PdfArray)) return Double.NaN;
            int offset = 0;
            for (PdfBase part : (PdfArray) op.getOperands().get(0)) {
                if (part instanceof PdfString) offset += ((PdfString) part).getBytes().length;
                else if (offset > start && offset < end) {
                    double n;
                    if (part instanceof PdfFloat) n = ((PdfFloat) part).doubleValue();
                    else if (part instanceof org.aspose.pdf.engine.pdfobjects.PdfInteger)
                        n = ((org.aspose.pdf.engine.pdfobjects.PdfInteger) part).longValue();
                    else return Double.NaN;
                    advance -= n * sourceTfSize / 1000;
                }
            }
        }
        return advance;
    }

    /** Replaces a range missing from an explicitly declared Type 1 subset.
     * The retained TJ entries keep their original positioning (ISO 32000-1
     * 9.4.3); the removed advance is compensated after the replacement. */
    private boolean replaceSubsetRangeWithFallback(OperatorCollection ops, int idx,
                                                    String oldText, String newText) throws IOException {
        if (oldText == null || oldText.isEmpty() || newText == null || newText.isEmpty()
                || sourceTextStart < 0 || sourceTextLength != oldText.length()) return false;
        org.aspose.pdf.engine.pdfobjects.PdfDictionary dict = sourceFont.getFontDictionary();
        java.util.Set<String> glyphs = new java.util.HashSet<>();
        org.aspose.pdf.engine.font.TrueTypeFont trueType = null;
        if ("Type1".equals(dict.getNameAsString("Subtype"))) {
            org.aspose.pdf.engine.pdfobjects.PdfDictionary descriptor = asDict(dict.get("FontDescriptor"));
            if (descriptor == null || !(descriptor.get("CharSet") instanceof PdfString)) return false;
            String charset = ((PdfString) descriptor.get("CharSet")).getString();
            for (String glyph : charset.split("/")) if (!glyph.isEmpty()) glyphs.add(glyph);
            if (glyphs.isEmpty() || sourceFont.getEncoding() == null) return false;
        } else if (sourceFont instanceof org.aspose.pdf.engine.font.TrueTypeFont
                && ((org.aspose.pdf.engine.font.TrueTypeFont) sourceFont).getTrueTypeReader() != null) {
            trueType = (org.aspose.pdf.engine.font.TrueTypeFont) sourceFont;
        } else return false;
        java.util.Map<Character, Integer> reverse = buildSimpleReverseMap();
        boolean missing = false;
        for (int i = 0; i < newText.length(); i++) {
            char ch = newText.charAt(i);
            if (ch < 32 || ch > 126) return false;
            Integer code = reverse.get(ch);
            if (trueType != null) {
                if (code == null || trueType.resolveGlyphId(code) == 0) missing = true;
            } else {
                String name = code == null ? null : sourceFont.getEncoding().getGlyphName(code);
                if (name == null || !glyphs.contains(name)) missing = true;
            }
        }
        if (!missing) return false;
        Operator original = ops.getAt(idx);
        byte[] raw = rawOpBytes(original);
        if (raw == null) return false;
        String decoded = sourceFont.decode(raw);
        int start = findBestReplacementStart(decoded, oldText), end = start + sourceTextLength;
        if (start < 0 || end > raw.length) return false;
        if (decoded.length() != raw.length || !decoded.substring(start, end).equals(oldText)) return false;
        for (byte code : raw) if (sourceFont.decode(new byte[]{code}).length() != 1) return false;
        SelectFont governing = findActiveFontBefore(ops, idx);
        if (governing == null || governing.getSize() <= 0) return false;

        PdfArray before = new PdfArray(), after = new PdfArray();
        double removedAdjust = 0;
        PdfArray parts = new PdfArray();
        if (original instanceof ShowText) parts.add(new PdfString(raw));
        else if ("TJ".equals(original.getName()) && original.getOperands() != null
                && !original.getOperands().isEmpty() && original.getOperands().get(0) instanceof PdfArray)
            parts = (PdfArray) original.getOperands().get(0);
        else return false;
        int offset = 0;
        for (PdfBase part : parts) {
            if (part instanceof PdfString) {
                byte[] bytes = ((PdfString) part).getBytes();
                int left = Math.max(0, Math.min(bytes.length, start - offset));
                int right = Math.max(0, Math.min(bytes.length, end - offset));
                if (left > 0) before.add(new PdfString(java.util.Arrays.copyOfRange(bytes, 0, left)));
                if (right < bytes.length) after.add(new PdfString(java.util.Arrays.copyOfRange(bytes, right, bytes.length)));
                offset += bytes.length;
            } else if (part instanceof PdfFloat || part instanceof org.aspose.pdf.engine.pdfobjects.PdfInteger) {
                if (offset <= start) before.add(part);
                else if (offset >= end) after.add(part);
                else removedAdjust += part instanceof PdfFloat ? ((PdfFloat) part).doubleValue()
                        : ((org.aspose.pdf.engine.pdfobjects.PdfInteger) part).longValue();
            } else return false;
        }
        Font fallbackFont = trueType != null && getTextState().getFontName() != null
                ? FontRepository.findFont(getTextState().getFontName()) : FontRepository.findFont("Times New Roman");
        byte[] fontBytes = fallbackFont.getFontData();
        if (fontBytes == null || !fallbackFont.hasGlyphs(newText)) {
            fallbackFont = FontRepository.findFont("Times New Roman");
            fontBytes = fallbackFont.getFontData();
        }
        if (fontBytes == null || !fallbackFont.hasGlyphs(newText)) return false;
        if (trueType == null) fallbackFont.setName("TimesNewRoman");
        org.aspose.pdf.engine.font.ttf.TrueTypeReader reader = new org.aspose.pdf.engine.font.ttf.TrueTypeReader(fontBytes);
        String resource = registerEmbeddedFontOnPage(fallbackFont, fontBytes);
        if (resource == null) return false;
        org.aspose.pdf.engine.pdfobjects.PdfDictionary resources = sourceResources != null
                ? sourceResources : page.getResources().getPdfDictionary();
        org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts = asDict(resources.get("Font"));
        org.aspose.pdf.engine.pdfobjects.PdfDictionary fallbackDict = fonts == null ? null : asDict(fonts.get(resource));
        if (fallbackDict == null) return false;
        PdfFont fallback = PdfFont.fromDictionary(fallbackDict,
                page.getOwningDocument() == null ? null : page.getOwningDocument().getParser());
        double size = governing.getSize();
        TextState state = getTextState();
        double tc = state == null ? 0 : state.getCharacterSpacing();
        double tw = state == null ? 0 : state.getWordSpacing();
        double oldAdvance = -removedAdjust * size / 1000.0, newAdvance = 0;
        for (int i = start; i < end; i++) {
            int code = raw[i] & 255;
            oldAdvance += sourceFont.getWidth(code) * sourceFont.getWidthUnitScale() * size + tc;
            if (code == 32) oldAdvance += tw;
        }
        for (int i = 0; i < newText.length(); i++) {
            int gid = reader.getGlyphId(newText.charAt(i));
            newAdvance += fallback.getWidth(gid) * fallback.getWidthUnitScale() * size + tc;
        }
        if (trueType != null && rectangle != null && fallbackFont.hasGlyphs(oldText)
                && decoded.substring(end).trim().isEmpty()) {
            // Text in separately positioned BT/ET blocks does not inherit the
            // preceding text advance. If a longer replacement collides with
            // the next run on the same line, shift the contiguous following
            // runs by the change in advance (ISO 32000-1, 9.4.4).
            double oldFontAdvance = 0, newFontAdvance = 0;
            for (int i = 0; i < oldText.length(); i++)
                oldFontAdvance += reader.getAdvanceWidth(reader.getGlyphId(oldText.charAt(i)));
            for (int i = 0; i < newText.length(); i++)
                newFontAdvance += reader.getAdvanceWidth(reader.getGlyphId(newText.charAt(i)));
            double shift = (newFontAdvance - oldFontAdvance) * size / reader.getUnitsPerEm()
                    + (newText.length() - oldText.length()) * tc;
            shift *= getTextState().getHorizontalScaling() / 100.0;
            if (shift > 0) shiftAdjacentAbsoluteRuns(ops, shift, size);
        }
        double adjustment = (newAdvance - oldAdvance) * 1000.0 / size;
        List<PdfBase> operand = new ArrayList<>();
        operand.add(before);
        ops.setAt(idx, new SetGlyphsPositionShowText(operand));
        ops.addAt(idx + 1, new SelectFont(resource, size));
        List<PdfBase> replacement = new ArrayList<>();
        replacement.add(new PdfString(encodeAsGlyphIndices(newText, reader)));
        ShowText replacementOperator = new ShowText(replacement);
        ops.addAt(idx + 2, replacementOperator);
        ops.addAt(idx + 3, new SelectFont(governing.getFontName(), size));
        PdfArray tail = new PdfArray();
        if (Math.abs(adjustment) > 0.00001) tail.add(new PdfFloat(adjustment));
        for (PdfBase part : after) tail.add(part);
        List<PdfBase> tailOperand = new ArrayList<>();
        tailOperand.add(tail);
        ops.addAt(idx + 4, new SetGlyphsPositionShowText(tailOperand));
        sourceOperator = replacementOperator;
        lastSourceOperator = replacementOperator;
        sourceOperatorIndex = idx + 2;
        lastSourceOperatorIndex = idx + 2;
        sourceTextStart = 0;
        sourceTextLength = newText.length();
        sourceFont = fallback;
        sourceFontName = resource;
        simpleReverseMap = null;
        if (page.getOwningDocument() != null) page.getOwningDocument().requestFullRewrite();
        return true;
    }

    private void shiftAdjacentAbsoluteRuns(OperatorCollection ops, double shift, double fontSize) throws IOException {
        if (page == null || rectangle == null || !Double.isFinite(shift)) return;
        List<TextFragment> candidates = new ArrayList<>();
        for (TextFragment f : new TextExtractor(page.getOwningDocument() == null
                ? null : page.getOwningDocument().getParser()).extract(page)) {
            Rectangle r = f.getRectangle();
            if (r == null || f.getPosition() == null || f.getText() == null || f.getText().trim().isEmpty()
                    || f.getSourceOperators() != ops || f.getSourceContentStream() != sourceContentStream
                    || f.getSourceOperator() == sourceOperator || r.getLLX() < rectangle.getURX() - 0.1
                    || Math.abs(r.getLLY() - rectangle.getLLY()) > Math.max(0.1, fontSize * 0.05)) continue;
            candidates.add(f);
        }
        candidates.sort(java.util.Comparator.comparingDouble(f -> f.getRectangle().getLLX()));
        List<org.aspose.pdf.operators.SetTextMatrix> matrices = new ArrayList<>();
        double right = rectangle.getURX();
        for (TextFragment f : candidates) {
            Rectangle r = f.getRectangle();
            if (r.getLLX() - right > fontSize) break;
            int showIndex = indexOfByIdentity(ops, f.getSourceOperator());
            org.aspose.pdf.operators.SetTextMatrix found = null;
            for (int i = showIndex - 1; i >= 0; i--) {
                Operator op = ops.getAt(i);
                if (op instanceof org.aspose.pdf.operators.SetTextMatrix) {
                    found = (org.aspose.pdf.operators.SetTextMatrix) op;
                    break;
                }
                if ("BT".equals(op.getName()) || "ET".equals(op.getName())) break;
            }
            if (found == null) return;
            org.aspose.pdf.Matrix m = found.getMatrix();
            if (Math.abs(m.getA() - 1) > 1e-8 || Math.abs(m.getB()) > 1e-8
                    || Math.abs(m.getC()) > 1e-8 || Math.abs(m.getD() - 1) > 1e-8
                    || Math.abs(m.getE() - f.getPosition().getXIndent()) > 0.01
                    || Math.abs(m.getF() - f.getPosition().getYIndent()) > 0.01) return;
            if (!matrices.contains(found)) matrices.add(found);
            right = Math.max(right, r.getURX());
        }
        if (!matrices.isEmpty() && page.getRect() != null && right + shift > page.getRect().getURX()) return;
        for (org.aspose.pdf.operators.SetTextMatrix op : matrices) {
            int index = indexOfByIdentity(ops, op);
            if (index < 0) continue;
            org.aspose.pdf.Matrix m = op.getMatrix();
            ops.setAt(index, new org.aspose.pdf.operators.SetTextMatrix(new org.aspose.pdf.Matrix(
                    m.getA(), m.getB(), m.getC(), m.getD(), m.getE() + shift, m.getF())));
        }
    }

    /**
     * Replaces a suffix with a Standard-14 font when the original simple font
     * cannot encode the replacement. The source prefix and its TJ adjustments
     * remain in the original font; the fallback applies only to the new text.
     * The limited suffix case keeps source offsets and surrounding operators
     * unambiguous (ISO 32000-1 sections 9.4.3 and 9.6).
     */
    private boolean replaceSuffixWithFallbackFont(OperatorCollection ops, int idx,
                                                   String oldText, String newText) throws IOException {
        if (oldText == null || oldText.isEmpty() || newText == null || newText.isEmpty()
                || sourceTextStart < 0 || sourceTextLength != oldText.length()) {
            return false;
        }
        java.util.Map<Character, Integer> reverse = buildSimpleReverseMap();
        boolean missing = false;
        for (int i = 0; i < newText.length(); i++) {
            char ch = newText.charAt(i);
            if (ch < 32 || ch > 126) return false;
            if (!reverse.containsKey(ch)) missing = true;
        }
        if (!missing) return false;

        Operator original = ops.getAt(idx);
        byte[] raw = rawOpBytes(original);
        if (raw == null || sourceTextStart + sourceTextLength != raw.length) return false;
        String decoded = sourceFont.decode(raw);
        // Byte offsets are safe only for one-code-unit mappings.
        if (decoded.length() != raw.length || !decoded.substring(sourceTextStart).equals(oldText)) return false;
        for (byte code : raw) {
            if (sourceFont.decode(new byte[] {code}).length() != 1) return false;
        }
        SelectFont governing = findActiveFontBefore(ops, idx);
        if (governing == null || governing.getFontName() == null) return false;

        PdfArray prefix = new PdfArray();
        if ("TJ".equals(original.getName())) {
            List<PdfBase> operands = original.getOperands();
            if (operands == null || operands.isEmpty() || !(operands.get(0) instanceof PdfArray)) return false;
            int offset = 0;
            for (PdfBase part : (PdfArray) operands.get(0)) {
                if (part instanceof PdfString) {
                    byte[] bytes = ((PdfString) part).getBytes();
                    int remaining = sourceTextStart - offset;
                    if (remaining <= 0) break;
                    int keep = Math.min(remaining, bytes.length);
                    if (keep > 0) prefix.add(new PdfString(java.util.Arrays.copyOf(bytes, keep)));
                    offset += bytes.length;
                    if (keep < bytes.length) break;
                } else if (offset <= sourceTextStart) {
                    prefix.add(part);
                }
            }
        } else if (original instanceof ShowText) {
            prefix.add(new PdfString(java.util.Arrays.copyOf(raw, sourceTextStart)));
        } else {
            return false;
        }

        String base = sourceFont.getBaseFont();
        String lower = base == null ? "" : base.toLowerCase(java.util.Locale.ROOT);
        boolean bold = lower.contains("bold");
        boolean italic = lower.contains("italic") || lower.contains("oblique");
        String standard;
        if (lower.contains("times")) {
            standard = bold ? (italic ? "Times-BoldItalic" : "Times-Bold")
                    : (italic ? "Times-Italic" : "Times-Roman");
        } else if (lower.contains("courier")) {
            standard = bold ? (italic ? "Courier-BoldOblique" : "Courier-Bold")
                    : (italic ? "Courier-Oblique" : "Courier");
        } else {
            standard = bold ? (italic ? "Helvetica-BoldOblique" : "Helvetica-Bold")
                    : (italic ? "Helvetica-Oblique" : "Helvetica");
        }
        String resource = registerSimpleFontOnResources(new Font(standard));
        if (resource == null) return false;
        org.aspose.pdf.engine.pdfobjects.PdfDictionary resources = sourceResources != null
                ? sourceResources : page.getResources().getPdfDictionary();
        org.aspose.pdf.engine.pdfobjects.PdfDictionary fonts = asDict(resources.get("Font"));
        org.aspose.pdf.engine.pdfobjects.PdfDictionary fallbackDictionary = fonts == null ? null : asDict(fonts.get(resource));
        if (fallbackDictionary == null) return false;
        org.aspose.pdf.engine.font.PdfFont fallback = org.aspose.pdf.engine.font.PdfFont.fromDictionary(
                fallbackDictionary, page.getOwningDocument() == null ? null : page.getOwningDocument().getParser());

        List<PdfBase> prefixOperand = new ArrayList<>();
        prefixOperand.add(prefix);
        ops.setAt(idx, new SetGlyphsPositionShowText(prefixOperand));
        ops.addAt(idx + 1, new SelectFont(resource, governing.getSize()));
        List<PdfBase> replacement = new ArrayList<>();
        replacement.add(new PdfString(newText.getBytes(StandardCharsets.US_ASCII)));
        ShowText replacementOperator = new ShowText(replacement);
        ops.addAt(idx + 2, replacementOperator);
        ops.addAt(idx + 3, new SelectFont(governing.getFontName(), governing.getSize()));
        // The fragment now belongs to the new show operator and font. Retain its
        // identity so subsequent edits still target the replacement, not the prefix.
        sourceOperator = replacementOperator;
        lastSourceOperator = replacementOperator;
        sourceOperatorIndex = idx + 2;
        lastSourceOperatorIndex = idx + 2;
        sourceTextStart = 0;
        sourceTextLength = newText.length();
        sourceFont = fallback;
        sourceFontName = resource;
        simpleReverseMap = null;
        if (page.getOwningDocument() != null) page.getOwningDocument().requestFullRewrite();
        return true;
    }

    /**
     * Inserts a copy of the currently active {@code Tf} (font selection)
     * operator immediately after {@code textShowIdx}. Text-state parameters
     * persist across BT/ET, while q/Q save and restore them (ISO 32000-1
     * sections 8.4.2 and 9.3). No-op if no active font selection is found.
     */
    private static int insertFontRestoreAfter(OperatorCollection ops, int textShowIdx) {
        if (textShowIdx < 0 || textShowIdx + 1 > ops.size()) {
            return -1;
        }
        SelectFont src = findActiveFontBefore(ops, textShowIdx);
        if (src == null || src.getFontName() == null || src.getFontName().isEmpty()) return -1;
        ops.addAt(textShowIdx + 1, new SelectFont(src.getFontName(), src.getSize()));
        return textShowIdx + 1;
    }

    /** Finds the active font, skipping q/Q scopes that have already ended. */
    private static SelectFont findActiveFontBefore(OperatorCollection ops, int endExclusive) {
        int restoredScopes = 0;
        for (int i = endExclusive - 1; i >= 0; i--) {
            Operator op = ops.getAt(i);
            if ("Q".equals(op.getName())) {
                restoredScopes++;
            } else if ("q".equals(op.getName())) {
                if (restoredScopes > 0) restoredScopes--;
            } else if (restoredScopes == 0 && op instanceof SelectFont) {
                return (SelectFont) op;
            }
        }
        return null;
    }

    private static byte[] serializeOperators(OperatorCollection ops) {
        // Byte-level serialization (Sprint 30): op.toString()→US-ASCII would corrupt
        // PdfString operands with bytes >= 0x80 (CID/Identity-H, non-Latin literals).
        // ByteArrayOutputStream never actually throws IOException.
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        try {
            for (Operator op : ops) {
                op.writeTo(baos);
                baos.write('\n');
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Unexpected IO error serializing operators", e);
        }
        return baos.toByteArray();
    }

    private boolean replaceTextInSingleOp(OperatorCollection ops, int idx, String oldText, String newText) {
        String currentText = getOpText(ops.getAt(idx));
        if (currentText == null) {
            return false;
        }
        int start = findBestReplacementStart(currentText, oldText);
        if (start < 0) {
            return false;
        }
        String replaced = currentText.substring(0, start)
                + newText
                + currentText.substring(start + oldText.length());
        return replaceTextOp(ops, idx, replaced);
    }

    /** Replaces a decoded range while preserving other character codes and TJ adjustments. */
    private boolean replaceDecodedRangeInSingleOp(OperatorCollection ops, int idx, String oldText, String newText)
            throws IOException {
        return replaceDecodedRangeInSingleOp(ops, idx, oldText, newText, false);
    }

    private boolean replaceDecodedRangeInSingleOp(OperatorCollection ops, int idx, String oldText, String newText,
                                                   boolean preserveAdvance) throws IOException {
        if (oldText == null || oldText.isEmpty()) return false;
        Operator op = ops.getAt(idx);
        byte[] raw = rawOpBytes(op);
        if (raw == null || raw.length == 0) return false;
        int stride = 1;
        if (sourceFont.isComposite()) {
            if (!(sourceFont instanceof org.aspose.pdf.engine.font.Type0Font)) return false;
            String encoding = ((org.aspose.pdf.engine.font.Type0Font) sourceFont).getEncodingName();
            if (!"Identity-H".equals(encoding) && !"Identity-V".equals(encoding)
                    && (encoding == null || !encoding.matches("Uni(?:GB|CNS|JIS|KS)-UCS2-(?:HW-)?[HV]"))) return false;
            stride = 2;
        }
        if (raw.length % stride != 0) return false;
        StringBuilder decoded = new StringBuilder();
        int[] boundaries = new int[raw.length + 1];
        java.util.Arrays.fill(boundaries, -1);
        boundaries[0] = 0;
        for (int i = 0; i < raw.length; i += stride) {
            String glyph = sourceFont.decode(java.util.Arrays.copyOfRange(raw, i, i + stride));
            if (glyph == null || glyph.isEmpty()) return false;
            decoded.append(glyph);
            boundaries[i + stride] = decoded.length();
        }
        String sourceText = oldText;
        int decodedStart = findBestReplacementStart(decoded.toString(), sourceText);
        if (decodedStart < 0) {
            // Text search exposes RTL runs in logical order, whereas the PDF
            // text-show operator may contain their visual order (§9.4.3).
            // Resolve the corresponding raw code range before rewriting it.
            String visualText = TextAbsorber.reverseRtlRuns(sourceText);
            if (!visualText.equals(sourceText)) {
                int visualStart = findBestReplacementStart(decoded.toString(), visualText);
                if (visualStart >= 0) {
                    sourceText = visualText;
                    decodedStart = visualStart;
                }
            }
        }
        if (decodedStart < 0 && newText.isEmpty()) {
            // Extraction may append a synthetic space for a TJ positioning
            // gap. That space has no character code in the stream. Remove it
            // only when the remaining text matches exactly at the recorded
            // source offset; never clear the whole operator for this case.
            int end = sourceText.length();
            while (end > 0 && Character.isWhitespace(sourceText.charAt(end - 1))) {
                end--;
            }
            if (end > 0 && end < sourceText.length()) {
                String withoutSyntheticSpace = sourceText.substring(0, end);
                if (decoded.indexOf(withoutSyntheticSpace, sourceTextStart) == sourceTextStart) {
                    sourceText = withoutSyntheticSpace;
                    decodedStart = sourceTextStart;
                }
            }
        }
        if (decodedStart < 0) return false;
        int start = -1, end = -1;
        for (int i = 0; i < boundaries.length; i++) {
            if (boundaries[i] == decodedStart) start = i;
            if (boundaries[i] == decodedStart + sourceText.length()) end = i;
        }
        if (start < 0 || end <= start) return false;
        byte[] replacement = encodeReplacementText(newText).getBytes();
        if (!"TJ".equals(op.getName()) && !preserveAdvance) {
            java.io.ByteArrayOutputStream merged = new java.io.ByteArrayOutputStream();
            merged.write(raw, 0, start);
            merged.write(replacement, 0, replacement.length);
            merged.write(raw, end, raw.length - end);
            return setOpPayload(ops, idx, new PdfString(merged.toByteArray()));
        }
        List<PdfBase> operands = op.getOperands();
        if (operands == null || operands.isEmpty()) return false;
        PdfArray original;
        if (operands.get(0) instanceof PdfArray && "TJ".equals(op.getName())) {
            original = (PdfArray) operands.get(0);
        } else if (preserveAdvance && op instanceof ShowText && operands.get(0) instanceof PdfString) {
            original = new PdfArray();
            original.add(operands.get(0));
        } else {
            return false;
        }
        PdfArray updated = new PdfArray();
        int offset = 0;
        boolean inserted = false;
        for (int i = 0; i < original.size(); i++) {
            PdfBase item = original.get(i);
            if (!(item instanceof PdfString)) {
                if (preserveAdvance || offset <= start || offset >= end) updated.add(item);
                continue;
            }
            byte[] part = ((PdfString) item).getBytes();
            int from = Math.max(start, offset), to = Math.min(end, offset + part.length);
            if (from >= to) {
                updated.add(item);
            } else {
                java.io.ByteArrayOutputStream merged = new java.io.ByteArrayOutputStream();
                merged.write(part, 0, from - offset);
                if (!inserted) { merged.write(replacement, 0, replacement.length); inserted = true; }
                if (preserveAdvance) {
                    if (merged.size() > 0) updated.add(new PdfString(merged.toByteArray()));
                    merged.reset();
                    TextState state = getTextState();
                    double size = sourceTfSize > 0 ? sourceTfSize : state.getFontSize();
                    if (size <= 0) return false;
                    String removed = new String(part, from - offset, to - from, StandardCharsets.ISO_8859_1);
                    double advance = glyphAdvanceTextSpace(removed, size,
                            state.getCharacterSpacing(), state.getWordSpacing());
                    // ISO 32000-1, 9.4.3: a negative TJ number advances text.
                    updated.add(new PdfFloat(-advance * 1000.0 / size));
                }
                merged.write(part, to - offset, part.length - (to - offset));
                if (merged.size() > 0) updated.add(new PdfString(merged.toByteArray()));
            }
            offset += part.length;
        }
        if (!inserted) return false;
        List<PdfBase> newOperands = new ArrayList<>(operands);
        newOperands.set(0, updated);
        ops.setAt(idx, new SetGlyphsPositionShowText(newOperands));
        return true;
    }

    /**
     * Replaces the fragment's text when it spans several adjacent text-show
     * operators (kerning-split {@code Tj}/{@code TJ} interleaved with
     * {@code Tm}/{@code Tc}). Only the codes actually covered by the fragment —
     * the half-open code range {@code [sourceTextStart, sourceTextStart +
     * sourceTextLength)} measured over the concatenated raw payloads of the
     * text-show ops in {@code [first, last]} — are replaced. The insertion text
     * lands in the first covered op; codes before/after the fragment inside the
     * boundary ops (and any ops outside the covered range entirely) are kept
     * verbatim.
     * <p>
     * Restricted to simple (single-byte) fonts by the caller: their code space
     * is one byte per glyph, so char offsets align with raw payload byte
     * offsets. The raw code bytes of the kept prefix/suffix are spliced in
     * unchanged; only the replacement text is re-encoded through the font.
     */
    private boolean replaceAcrossOperators(OperatorCollection ops, int first, int last, String newText) {
        int fs = sourceTextStart;
        int fe = sourceTextStart + sourceTextLength;
        byte[] mid = encodeReplacementText(newText).getBytes();
        boolean insertedNew = false;
        boolean mutated = false;
        int cum = 0;
        for (int i = first; i <= last && i < ops.size(); i++) {
            byte[] raw = rawOpBytes(ops.getAt(i));
            if (raw == null) {
                // Non-text op (Tm/Tc/Tf/...): contributes no codes, keep as-is.
                continue;
            }
            int g0 = cum;
            int g1 = cum + raw.length;
            cum = g1;
            int os = Math.max(fs, g0);
            int oe = Math.min(fe, g1);
            if (os >= oe) {
                // This op lies wholly outside the fragment — leave untouched.
                continue;
            }
            java.io.ByteArrayOutputStream merged = new java.io.ByteArrayOutputStream();
            merged.write(raw, 0, os - g0);                 // prefix codes kept
            if (!insertedNew) {
                merged.write(mid, 0, mid.length);          // replacement once
                insertedNew = true;
            }
            merged.write(raw, oe - g0, raw.length - (oe - g0)); // suffix codes kept
            if (setOpPayload(ops, i, new PdfString(merged.toByteArray()))) {
                mutated = true;
            }
        }
        return mutated;
    }

    /**
     * Returns the concatenated raw code bytes of a text-show operator
     * ({@code Tj}, {@code TJ}, {@code '} or {@code "}), or {@code null} for any
     * other operator. Numeric kerning adjustments inside a {@code TJ} array are
     * skipped — only the string payloads contribute codes.
     */
    private static byte[] rawOpBytes(Operator op) {
        List<PdfBase> operands = op.getOperands();
        if (op instanceof ShowText) {
            if (operands != null && !operands.isEmpty()
                    && operands.get(0) instanceof PdfString) {
                return ((PdfString) operands.get(0)).getBytes();
            }
            return null;
        }
        String name = op.getName();
        if ("TJ".equals(name)) {
            if (operands != null && !operands.isEmpty()
                    && operands.get(0) instanceof PdfArray) {
                PdfArray arr = (PdfArray) operands.get(0);
                java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
                for (int i = 0; i < arr.size(); i++) {
                    if (arr.get(i) instanceof PdfString) {
                        byte[] s = ((PdfString) arr.get(i)).getBytes();
                        b.write(s, 0, s.length);
                    }
                }
                return b.toByteArray();
            }
            return null;
        }
        if ("'".equals(name) || "\"".equals(name)) {
            if (operands != null && !operands.isEmpty()
                    && operands.get(operands.size() - 1) instanceof PdfString) {
                return ((PdfString) operands.get(operands.size() - 1)).getBytes();
            }
        }
        return null;
    }

    /**
     * Sets the raw string payload of the text-show op at {@code idx} to
     * {@code payload}, preserving the operator subtype. Mirrors {@link
     * #replaceTextOp} but takes a pre-encoded {@link PdfString} instead of
     * re-encoding a decoded string.
     */
    private static boolean setOpPayload(OperatorCollection ops, int idx, PdfString payload) {
        Operator op = ops.getAt(idx);
        if (op instanceof ShowText) {
            List<PdfBase> operand = new ArrayList<>(1);
            operand.add(payload);
            ops.setAt(idx, new ShowText(operand));
            return true;
        }
        String name = op.getName();
        if ("TJ".equals(name)) {
            List<PdfBase> operands = op.getOperands();
            if (operands != null && !operands.isEmpty()
                    && operands.get(0) instanceof PdfArray) {
                PdfArray newArr = new PdfArray();
                newArr.add(payload);
                List<PdfBase> newOperands = new ArrayList<>(operands);
                newOperands.set(0, newArr);
                ops.setAt(idx, new SetGlyphsPositionShowText(newOperands));
                return true;
            }
        } else if ("'".equals(name) || "\"".equals(name)) {
            List<PdfBase> operands = op.getOperands();
            if (operands != null && !operands.isEmpty()) {
                List<PdfBase> newOperands = new ArrayList<>(operands);
                int textPos = newOperands.size() - 1;
                if (newOperands.get(textPos) instanceof PdfString) {
                    newOperands.set(textPos, payload);
                    Operator replacement = "'".equals(name)
                            ? new MoveToNextLineShowText(newOperands)
                            : new SetSpacingMoveToNextLineShowText(newOperands);
                    ops.setAt(idx, replacement);
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Replaces {@code oldText} with {@code newText} inside a single text-showing
     * operator while keeping any text that follows the replaced run on the same
     * line in its original position (TextReplaceOptions.AdjustSpaceWidth).
     * <p>
     * The operator is rewritten as a {@code TJ} array
     * {@code [(prefix+newText) adj (suffix)]} where {@code adj} is a numeric
     * displacement, in thousandths of a text-space unit, equal to the exact
     * glyph-advance difference between the old and new text measured in the
     * embedded font. Because the renderer applies the same glyph metrics, the
     * total advance of the operator is left unchanged, so the suffix — and every
     * operator positioned relative to the end of this one — stays put.
     * </p>
     *
     * @return {@code true} if the operator was rewritten
     */
    private boolean replaceTextInSingleOpAdjustSpace(OperatorCollection ops, int idx,
                                                     String oldText, String newText) {
        if (sourceFont == null) {
            return false;
        }
        // Composite (Type0/CID) fonts carry 2-byte codes; the byte-splicing
        // below would corrupt them. Fall through to replaceTextOp, which
        // re-encodes the whole payload through the font (RTL2/RTL3_changeText).
        if (sourceFont.isComposite()) {
            return false;
        }
        Operator op = ops.getAt(idx);
        // Only the plain text-showing operators carry a single replaceable
        // string payload; ', " and others mix in positioning we must not lose.
        if (!(op instanceof ShowText) && !"TJ".equals(op.getName())) {
            return false;
        }
        String currentText = getOpText(op);
        if (currentText == null) {
            return false;
        }
        int start = findBestReplacementStart(currentText, oldText);
        if (start < 0) {
            return false;
        }
        String prefix = currentText.substring(0, start);
        String suffix = currentText.substring(start + oldText.length());

        TextState st = getTextState();
        double tfs = sourceTfSize > 0 ? sourceTfSize
                : (st != null && st.getFontSize() > 0 ? st.getFontSize() : 1.0);
        double tc = st != null ? st.getCharacterSpacing() : 0;
        double tw = st != null ? st.getWordSpacing() : 0;
        // Exact text-space advance (per the Tf size) of the removed vs inserted
        // glyphs. Horizontal scaling cancels between advance and the TJ number,
        // so it is intentionally omitted here.
        double advOld = glyphAdvanceTextSpace(oldText, tfs, tc, tw);
        double advNew = glyphAdvanceTextSpace(newText, tfs, tc, tw);
        // TJ number n: rendered displacement = -n/1000 * Tfs. Choosing
        // n = (advNew - advOld) * 1000 / Tfs cancels the width change so the
        // suffix keeps its place.
        double n = (advNew - advOld) * 1000.0 / tfs;

        PdfArray arr = new PdfArray();
        arr.add(new PdfString((prefix + newText).getBytes(StandardCharsets.ISO_8859_1)));
        if (Math.abs(n) > 0.01) {
            arr.add(new PdfFloat(n));
        }
        if (!suffix.isEmpty()) {
            arr.add(new PdfString(suffix.getBytes(StandardCharsets.ISO_8859_1)));
        }
        List<PdfBase> newOperands = new ArrayList<>();
        newOperands.add(arr);
        ops.setAt(idx, new SetGlyphsPositionShowText(newOperands));
        return true;
    }

    /**
     * Sums the text-space glyph advances (in Tf-size units) of {@code text} in
     * {@link #sourceFont}, including character spacing and word spacing, using
     * the ISO-8859-1 byte codes that {@link #replaceTextOp} writes to the
     * content stream so the measurement matches what the renderer will consume.
     */
    private double glyphAdvanceTextSpace(String text, double tfs, double tc, double tw) {
        double total = 0;
        double unitScale = sourceFont.getWidthUnitScale();
        for (byte b : text.getBytes(StandardCharsets.ISO_8859_1)) {
            int code = b & 0xFF;
            total += sourceFont.getWidth(code) * unitScale * tfs + tc;
            if (code == 32) {
                total += tw;
            }
        }
        return total;
    }

    private int findBestReplacementStart(String currentText, String oldText) {
        if (oldText == null || oldText.isEmpty()) {
            return clampSourceTextStart(currentText.length());
        }
        int expected = clampSourceTextStart(currentText.length());
        int best = -1;
        int bestDistance = Integer.MAX_VALUE;
        int from = 0;
        while (from <= currentText.length() - oldText.length()) {
            int found = currentText.indexOf(oldText, from);
            if (found < 0) {
                break;
            }
            int distance = Math.abs(found - expected);
            if (distance < bestDistance) {
                best = found;
                bestDistance = distance;
                if (distance == 0) {
                    break;
                }
            }
            from = found + 1;
        }
        return best;
    }

    private int clampSourceTextStart(int currentLength) {
        if (sourceTextStart < 0) {
            return 0;
        }
        return Math.min(sourceTextStart, Math.max(0, currentLength));
    }

    private static String getOpText(Operator op) {
        if (op instanceof ShowText) {
            return ((ShowText) op).getText();
        }
        String name = op.getName();
        List<PdfBase> operands = op.getOperands();
        if ("TJ".equals(name)) {
            if (operands != null && !operands.isEmpty()
                    && operands.get(0) instanceof PdfArray) {
                StringBuilder sb = new StringBuilder();
                PdfArray arr = (PdfArray) operands.get(0);
                for (int i = 0; i < arr.size(); i++) {
                    PdfBase item = arr.get(i);
                    if (item instanceof PdfString) {
                        sb.append(((PdfString) item).getString());
                    }
                }
                return sb.toString();
            }
        } else if (("'".equals(name) || "\"".equals(name))
                && operands != null && !operands.isEmpty()) {
            PdfBase textOperand = operands.get(operands.size() - 1);
            if (textOperand instanceof PdfString) {
                return ((PdfString) textOperand).getString();
            }
        }
        return null;
    }

    /** Replaces the text payload of the op at {@code idx} with {@code newText}. */
    private boolean replaceTextOp(OperatorCollection ops, int idx, String newText) {
        Operator op = ops.getAt(idx);
        if (op instanceof ShowText) {
            List<PdfBase> operand = new ArrayList<>(1);
            operand.add(encodeReplacementText(newText));
            ops.setAt(idx, new ShowText(operand));
            return true;
        }
        String name = op.getName();
        if ("TJ".equals(name)) {
            // Collapse the whole TJ array to a single string. A partial
            // replacement (first PdfString only) would leave kerning-split
            // leftovers that re-assemble to the original phrase on reload.
            List<PdfBase> operands = op.getOperands();
            if (operands != null && !operands.isEmpty()
                    && operands.get(0) instanceof PdfArray) {
                PdfArray newArr = new PdfArray();
                newArr.add(encodeReplacementText(newText));
                List<PdfBase> newOperands = new ArrayList<>(operands);
                newOperands.set(0, newArr);
                // Sprint 35: preserve TextShowOperator subclass so downstream
                // `instanceof TextShowOperator` checks (used by extractor and
                // regression tests verifying operator sequences) keep working.
                ops.setAt(idx, new SetGlyphsPositionShowText(newOperands));
                return true;
            }
        } else if ("'".equals(name) || "\"".equals(name)) {
            // ' and " carry a text string as their final operand.
            List<PdfBase> operands = op.getOperands();
            if (operands != null && !operands.isEmpty()) {
                List<PdfBase> newOperands = new ArrayList<>(operands);
                int textPos = newOperands.size() - 1;
                if (newOperands.get(textPos) instanceof PdfString) {
                    newOperands.set(textPos, encodeReplacementText(newText));
                    Operator replacement = "'".equals(name)
                            ? new MoveToNextLineShowText(newOperands)
                            : new SetSpacingMoveToNextLineShowText(newOperands);
                    ops.setAt(idx, replacement);
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Encodes replacement text as the show-operator payload for this
     * fragment's source font.
     * <p>
     * Simple fonts keep the historical ISO-8859-1 byte mapping. Composite
     * (Type0/CID) fonts get the full RTL write pipeline
     * (RTL2/RTL3_changeText):
     * </p>
     * <ol>
     *   <li>contextually shape plain Arabic letters into presentation forms
     *       ({@link ArabicShaper}) — the form the surrounding document text
     *       is stored in;</li>
     *   <li>reverse strong-RTL runs into visual order, matching how RTL
     *       producers store glyphs in the content stream (the extractor
     *       applies the inverse via {@code TextAbsorber.reverseRtlRuns});</li>
     *   <li>map each character to a 2-byte code through the font's reverse
     *       ToUnicode CMap, falling back to the character's own codepoint as
     *       the CID — the decode pipeline mirrors that fallback, so the text
     *       round-trips even for glyphs absent from the subset.</li>
     * </ol>
     */
    private PdfString encodeReplacementText(String newText) {
        if (sourceFont == null) {
            return new PdfString(newText.getBytes(StandardCharsets.ISO_8859_1));
        }
        if (!sourceFont.isComposite()) {
            return encodeSimpleReplacementText(newText);
        }
        String visual = TextAbsorber.reverseRtlRuns(ArabicShaper.shape(newText));
        java.util.Map<Character, Integer> reverse = new java.util.HashMap<>();
        if (sourceFont.getToUnicode() != null) {
            for (java.util.Map.Entry<Integer, String> e
                    : sourceFont.getToUnicode().getMappings().entrySet()) {
                String value = e.getValue();
                if (value != null && value.length() == 1) {
                    // Keep the lowest code when several map to the same char.
                    reverse.merge(value.charAt(0), e.getKey(), Math::min);
                }
            }
        }
        byte[] bytes = new byte[visual.length() * 2];
        for (int i = 0; i < visual.length(); i++) {
            char c = visual.charAt(i);
            int code = reverse.getOrDefault(c, (int) c);
            bytes[2 * i] = (byte) (code >>> 8);
            bytes[2 * i + 1] = (byte) code;
        }
        return new PdfString(bytes);
    }

    /**
     * Encodes replacement text for a <em>simple</em> (single-byte) source
     * font. A subset TrueType/Type1 font typically re-numbers its glyphs, so
     * the byte code that draws (say) an {@code 'a'} is <em>not</em> the ASCII
     * {@code 0x61} — it is whatever code the subset assigned, discoverable
     * only by inverting the font's own decode pipeline (ToUnicode → Encoding →
     * identity). Blindly writing ISO-8859-1 bytes therefore renders and
     * extracts as garbage for subset fonts (e.g. {@code CAAAAA+ArialUnicodeMS}
     * where writing {@code 'C'} produced an {@code 'H'} glyph).
     * <p>
     * We build a char→code reverse map by running the font's {@link
     * org.aspose.pdf.engine.font.PdfFont#decode(byte[]) decode} over every code
     * in the 0..255 space, so the emitted byte is guaranteed to round-trip
     * back to the intended character. Characters absent from the subset fall
     * back to their ISO-8859-1 byte (best effort — the glyph is not in the
     * embedded program, so nothing better is possible without re-embedding).
     */
    private PdfString encodeSimpleReplacementText(String newText) {
        java.util.Map<Character, Integer> reverse = buildSimpleReverseMap();
        byte[] bytes = new byte[newText.length()];
        for (int i = 0; i < newText.length(); i++) {
            char c = newText.charAt(i);
            Integer code = reverse.get(c);
            bytes[i] = (byte) (code != null ? code : (c & 0xFF));
        }
        return new PdfString(bytes);
    }

    /**
     * Inverts the source simple font's decode pipeline into a char→code map
     * over the single-byte code space. Lower codes win on collision so the
     * result is deterministic. Cached per fragment via {@link #simpleReverseMap}.
     */
    private java.util.Map<Character, Integer> buildSimpleReverseMap() {
        if (simpleReverseMap != null) {
            return simpleReverseMap;
        }
        java.util.Map<Character, Integer> reverse = new java.util.HashMap<>();
        // Walk high→low so the lowest code overwrites and ends up winning.
        for (int code = 255; code >= 0; code--) {
            String decoded;
            try {
                decoded = sourceFont.decode(new byte[]{(byte) code});
            } catch (Exception e) {
                continue;
            }
            if (decoded != null && decoded.length() == 1) {
                reverse.put(decoded.charAt(0), code);
            }
        }
        simpleReverseMap = reverse;
        return reverse;
    }

    /** Clears the text payload of a text-showing op at {@code idx}. */
    private static boolean clearTextOp(OperatorCollection ops, int idx) {
        Operator op = ops.getAt(idx);
        if (op instanceof ShowText) {
            ops.setAt(idx, new ShowText(""));
            return true;
        }
        String name = op.getName();
        if ("TJ".equals(name)) {
            List<PdfBase> operands = op.getOperands();
            if (operands != null && !operands.isEmpty()
                    && operands.get(0) instanceof PdfArray) {
                PdfArray newArr = new PdfArray();
                newArr.add(new PdfString(new byte[0]));
                List<PdfBase> newOperands = new ArrayList<>(operands);
                newOperands.set(0, newArr);
                // Sprint 35: preserve TextShowOperator subclass (see replaceTextOp).
                ops.setAt(idx, new SetGlyphsPositionShowText(newOperands));
                return true;
            }
        } else if ("'".equals(name) || "\"".equals(name)) {
            List<PdfBase> operands = op.getOperands();
            if (operands != null && !operands.isEmpty()) {
                List<PdfBase> newOperands = new ArrayList<>(operands);
                int textPos = newOperands.size() - 1;
                if (newOperands.get(textPos) instanceof PdfString) {
                    newOperands.set(textPos, new PdfString(new byte[0]));
                    Operator replacement = "'".equals(name)
                            ? new MoveToNextLineShowText(newOperands)
                            : new SetSpacingMoveToNextLineShowText(newOperands);
                    ops.setAt(idx, replacement);
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns the list of text segments.
     *
     * @return the segments (mutable list, matching Aspose.PDF API)
     */
    public List<TextSegment> getSegments() {
        return segments;
    }

    /**
     * Returns the original fragment text state for inherited layout properties.
     * The state remains available when callers replace the initial segment.
     *
     * @return the original text state
     */
    public TextState getInitialTextState() {
        return initialTextState;
    }

    /**
     * Adds a text segment.
     *
     * @param segment the segment to add
     */
    public void addSegment(TextSegment segment) {
        if (segment != null) {
            segments.add(segment);
        }
    }

    /**
     * Returns the position on the page where this fragment begins.
     *
     * @return the position, or null
     */
    public Position getPosition() {
        return position;
    }

    /**
     * Sets the position.
     *
     * @param position the position
     */
    public void setPosition(Position position) {
        Position old = this.position;
        this.position = position;
        if (position == null) {
            return;
        }
        if (old != null) {
            // Aspose: moving the fragment translates the WHOLE fragment — every
            // segment shifts by the delta between the new and old origin, so
            // segments keep their relative offsets (repositioning after segments
            // were placed at their own positions).
            double dx = position.getXIndent() - old.getXIndent();
            double dy = position.getYIndent() - old.getYIndent();
            for (TextSegment seg : segments) {
                Position sp = seg.getPosition();
                if (sp != null) {
                    seg.setPosition(new Position(sp.getXIndent() + dx, sp.getYIndent() + dy));
                } else {
                    seg.setPosition(new Position(position.getXIndent(), position.getYIndent()));
                }
            }
        } else {
            // First placement: segments without their own position adopt it.
            for (TextSegment seg : segments) {
                if (seg.getPosition() == null) {
                    seg.setPosition(position);
                }
            }
        }
    }

    /**
     * Returns the bounding rectangle of this fragment on the page.
     *
     * @return the rectangle, or null
     */
    public Rectangle getRectangle() {
        if (rectangle != null) {
            return rectangle;
        }
        // Unplaced fragment (constructed via `new TextFragment(...)` and not yet
        // absorbed or laid out on a page): synthesize a measured bounding box from
        // the text and the TextState font metrics so geometric callers (e.g.
        // width-based stamp positioning) work instead of hitting an NPE on a null
        // rectangle. Aspose likewise returns a measured rectangle here. Origin is
        // (0,0) since the fragment has no page position yet.
        TextState ts = getTextState();
        double fontSize = (ts != null) ? ts.getFontSize() : 0;
        if (fontSize <= 0) {
            fontSize = 12;
        }
        String fontName = (ts != null && ts.getFont() != null) ? ts.getFont().getName() : null;
        String text = getText();
        double width = TextLayoutHelper.measureTextWidth(text == null ? "" : text, fontName, fontSize);
        return new Rectangle(0, 0, width, fontSize);
    }

    /**
     * Returns the text baseline rotation in device space, quantized to one of
     * {@code 0, 90, 180, 270}. {@code 0} is ordinary horizontal text.
     *
     * @return the rotation in degrees
     */
    public int getRotation() {
        return rotation;
    }

    /**
     * Sets the text baseline rotation (quantized to {@code 0/90/180/270}).
     *
     * @param rotation the rotation in degrees
     */
    public void setRotation(int rotation) {
        this.rotation = rotation;
    }

    /**
     * Returns the exact per-character X boundaries, or {@code null} if the
     * extractor could not provide them for this fragment.
     *
     * @return the character X positions, or {@code null}
     */
    public double[] getCharXPositions() {
        return charXPositions;
    }

    /**
     * Sets the exact per-character X boundaries (extractor use).
     *
     * @param charXPositions array of length {@code text.length()+1}, or {@code null}
     */
    public void setCharXPositions(double[] charXPositions) {
        this.charXPositions = charXPositions;
    }

    /** Returns verified ink bounds for each character, when available.
     * @return per-character minimum X, maximum X, minimum Y, maximum Y, or null
     */
    public double[][] getCharacterInkXBounds() {
        return characterInkXBounds;
    }

    /** Records verified ink bounds supplied by the extractor.
     * @param bounds per-character minimum X, maximum X, minimum Y, maximum Y, or null
     */
    public void setCharacterInkXBounds(double[][] bounds) {
        this.characterInkXBounds = bounds;
    }

    /**
     * Returns the engine font that rendered this fragment, or {@code null}.
     *
     * @return the source font, or {@code null}
     */
    public PdfFont getSourceFont() {
        return sourceFont;
    }

    /**
     * Sets the engine font that rendered this fragment (extractor use).
     *
     * @param sourceFont the source font
     */
    /**
     * Records the raw {@code /Tf} operand size of the source show operator
     * (internal, set by the extractor). See {@link #sourceTfSize}.
     *
     * @param tfSize the raw Tf size, or ≤0 when unknown
     */
    public void setSourceTfSize(double tfSize) {
        this.sourceTfSize = tfSize;
    }

    /**
     * Returns the raw {@code /Tf} operand size of the source show operator,
     * or ≤0 when unknown. See {@link #sourceTfSize}.
     *
     * @return the raw Tf size
     */
    public double getSourceTfSize() {
        return sourceTfSize;
    }

    public void setSourceFont(PdfFont sourceFont) {
        this.sourceFont = sourceFont;
    }

    /**
     * Sets the bounding rectangle.
     *
     * @param rectangle the rectangle
     */
    public void setRectangle(Rectangle rectangle) {
        this.rectangle = rectangle;
        // Propagate rectangle to segments that don't have their own
        for (TextSegment seg : segments) {
            if (seg.getRectangle() == null) {
                seg.setRectangle(rectangle);
            }
        }
    }

    /**
     * Returns the page this fragment was extracted from.
     *
     * @return the page, or null
     */
    public Page getPage() {
        return page;
    }

    /**
     * Sets the source page.
     *
     * @param page the page
     */
    public void setPage(Page page) {
        this.page = page;
    }

    /**
     * Returns the text state of the first segment (convenience accessor).
     *
     * @return the text state
     */
    public TextState getTextState() {
        if (!segments.isEmpty()) {
            return segments.get(0).getTextState();
        }
        return new TextState();
    }

    /**
     * Replaces the text state of the first segment (convenience setter).
     * <p>
     * Mirrors the Aspose.PDF C# API where {@code TextFragment.TextState = new TextState(...)}
     * applies to the first/primary segment of the fragment. If the fragment has
     * no segments yet, a default segment is created so the state can be stored.
     * </p>
     *
     * @param state the text state to apply (null is silently ignored)
     */
    public void setTextState(TextState state) {
        if (state == null) return;
        if (segments.isEmpty()) {
            segments.add(new TextSegment(this.text));
        }
        segments.get(0).setTextState(state);
    }

    /**
     * Returns the index of the content stream operator that produced this fragment.
     * A value of {@code -1} means no source is tracked.
     *
     * @return the operator index, or -1
     */
    public int getSourceOperatorIndex() {
        return sourceOperatorIndex;
    }

    /**
     * Sets the index of the content stream operator that produced this fragment.
     *
     * @param index the operator index
     */
    public void setSourceOperatorIndex(int index) {
        this.sourceOperatorIndex = index;
    }

    /**
     * Returns the last operator index in this fragment's source span.
     * <p>
     * A fragment may span multiple adjacent Tj/TJ operators within a single
     * BT..ET text object (e.g. letters split for kerning). The range
     * {@code [sourceOperatorIndex .. lastSourceOperatorIndex]} covers every
     * text-showing op whose strings concatenate to the fragment's text.
     * </p>
     *
     * @return the last operator index in the fragment's source span, or -1
     */
    public int getLastSourceOperatorIndex() {
        return lastSourceOperatorIndex;
    }

    /**
     * Sets the last operator index in this fragment's source span.
     *
     * @param index the last operator index
     */
    public void setLastSourceOperatorIndex(int index) {
        this.lastSourceOperatorIndex = index;
    }

    /**
     * Sprint 36: store source operator by identity. After a sibling fragment
     * mutates the shared {@link OperatorCollection} (e.g. inserts a
     * font-restore op), our cached {@code sourceOperatorIndex} would be stale;
     * the reference lets us re-derive the current index before each mutation.
     */
    public void setSourceOperator(Operator op) {
        this.sourceOperator = op;
    }

    public void setLastSourceOperator(Operator op) {
        this.lastSourceOperator = op;
    }

    public Operator getSourceOperator() {
        return sourceOperator;
    }

    public Operator getLastSourceOperator() {
        return lastSourceOperator;
    }

    /**
     * Returns the name of the font used to render this fragment.
     *
     * @return the font resource name, or null
     */
    public String getSourceFontName() {
        return sourceFontName;
    }

    /**
     * Sets the font resource name used to render this fragment.
     *
     * @param fontName the font name
     */
    public void setSourceFontName(String fontName) {
        this.sourceFontName = fontName;
    }

    /**
     * Returns the start offset of this fragment within the source text-showing operator text.
     *
     * @return the zero-based character offset
     */
    public int getSourceTextStart() {
        return sourceTextStart;
    }

    /**
     * Sets the start offset of this fragment within the source text-showing operator text.
     *
     * @param sourceTextStart the zero-based character offset
     */
    public void setSourceTextStart(int sourceTextStart) {
        this.sourceTextStart = Math.max(0, sourceTextStart);
    }

    /**
     * Returns the original length of this fragment inside the source text-showing operator text.
     *
     * @return the original source text length, or {@code -1} when unknown
     */
    public int getSourceTextLength() {
        return sourceTextLength;
    }

    /**
     * Sets the original length of this fragment inside the source text-showing operator text.
     *
     * @param sourceTextLength the original source text length
     */
    public void setSourceTextLength(int sourceTextLength) {
        this.sourceTextLength = sourceTextLength;
    }

    /**
     * Returns the operator collection that originally produced this fragment.
     *
     * @return the source operators, or null
     */
    public OperatorCollection getSourceOperators() {
        return sourceOperators;
    }

    /**
     * Sets the operator collection that originally produced this fragment.
     *
     * @param sourceOperators the source operators
     */
    public void setSourceOperators(OperatorCollection sourceOperators) {
        this.sourceOperators = sourceOperators;
    }


    /**
     * Associates a group of source content-stream operators that draw an underline
     * beneath this fragment, and arms the fragment so that turning the underline off
     * ({@code getTextState().setUnderline(false)}) removes those operators on save.
     * <p>Called by the text-extraction engine when underline detection is enabled
     * via {@code TextEditOptions.ToAttemptGetUnderlineFromSource}.</p>
     *
     * @param ops  the operators that draw the underline (re/m/l + paint operator)
     * @param coll the operator collection that owns {@code ops}
     */
    public void addSourceUnderline(java.util.List<Operator> ops, OperatorCollection coll) {
        if (ops == null || ops.isEmpty() || coll == null) {
            return;
        }
        if (sourceUnderlineOpGroups == null) {
            sourceUnderlineOpGroups = new java.util.ArrayList<>(1);
        }
        sourceUnderlineOpGroups.add(new java.util.ArrayList<>(ops));
        this.sourceUnderlineCollection = coll;
        // Arm the (possibly shared) TextState so a later setUnderline(false) edit
        // strips these operators. Captured `this` carries page/sourceContentStream.
        getTextState().addUnderlineRemovalHook(this::removeSourceUnderlineFromContent);
    }

    /**
     * Returns the underline operator groups associated with this fragment, or
     * {@code null} if none. Used to propagate underline linkage to match fragments.
     *
     * @return the underline operator groups, or {@code null}
     */
    java.util.List<java.util.List<Operator>> getSourceUnderlineOpGroups() {
        return sourceUnderlineOpGroups;
    }

    /**
     * Returns the operator collection that owns this fragment's underline operators.
     *
     * @return the collection, or {@code null}
     */
    OperatorCollection getSourceUnderlineCollection() {
        return sourceUnderlineCollection;
    }

    /**
     * Removes the previously {@linkplain #addSourceUnderline associated} underline
     * operators from the content stream and re-serialises so the change persists on
     * save. Idempotent: subsequent calls are no-ops.
     */
    void removeSourceUnderlineFromContent() {
        if (sourceUnderlineOpGroups == null || sourceUnderlineCollection == null) {
            return;
        }
        boolean mutated = false;
        for (java.util.List<Operator> group : sourceUnderlineOpGroups) {
            int before = sourceUnderlineCollection.size();
            sourceUnderlineCollection.delete(group);
            if (sourceUnderlineCollection.size() != before) {
                mutated = true;
            }
        }
        sourceUnderlineOpGroups = null; // avoid double-removal
        if (!mutated) {
            return;
        }
        if (sourceContentStream != null) {
            sourceContentStream.setDecodedData(serializeOperators(sourceUnderlineCollection));
        } else if (page != null) {
            page.markContentsDirty();
        }
    }

    /**
     * Returns the form/content stream that owns {@link #getSourceOperators()}.
     *
     * @return the source content stream, or null for page-level cached content
     */
    public PdfStream getSourceContentStream() {
        return sourceContentStream;
    }

    /**
     * Sets the form/content stream that owns {@link #getSourceOperators()}.
     *
     * @param sourceContentStream the source content stream
     */
    public void setSourceContentStream(PdfStream sourceContentStream) {
        this.sourceContentStream = sourceContentStream;
    }

    /**
     * Records the /Resources dictionary governing the source content stream
     * (page resources, or a Form XObject's own resources). Engine-internal;
     * used by {@link #applyFontToSource} to register a replacement font where
     * the edited stream can resolve it.
     *
     * @param sourceResources the governing resources dictionary, or null
     */
    public void setSourceResources(org.aspose.pdf.engine.pdfobjects.PdfDictionary sourceResources) {
        this.sourceResources = sourceResources;
    }

    /**
     * Returns the /Resources dictionary governing the source content stream, or null.
     *
     * @return the governing resources dictionary, or null
     */
    public org.aspose.pdf.engine.pdfobjects.PdfDictionary getSourceResources() {
        return sourceResources;
    }

    /**
     * Returns the text replacement options associated with this fragment.
     *
     * @return the replacement options, or {@code null}
     */
    public TextReplaceOptions getTextReplaceOptions() {
        return textReplaceOptions;
    }

    /**
     * Sets the text replacement options associated with this fragment.
     *
     * @param textReplaceOptions the replacement options
     */
    public void setTextReplaceOptions(TextReplaceOptions textReplaceOptions) {
        this.textReplaceOptions = textReplaceOptions;
    }

    /**
     * Associates the absorbing pass's edit options with this fragment. Used to
     * honour {@link TextEditOptions.FontReplace#RemoveUnusedFonts} when the
     * fragment's font is replaced via {@code getTextState().setFont(...)}.
     *
     * @param editOptions the edit options (may be null)
     */
    public void setEditOptions(TextEditOptions editOptions) {
        this.editOptions = editOptions;
    }

    /**
     * Gets the footnote associated with this text fragment.
     *
     * @return the footnote, or {@code null} if none
     */
    public org.aspose.pdf.Note getFootNote() {
        return footNote;
    }

    /**
     * Sets the footnote associated with this text fragment.
     *
     * @param footNote the footnote to associate
     */
    public void setFootNote(org.aspose.pdf.Note footNote) {
        this.footNote = footNote;
    }

    /**
     * Gets the endnote associated with this text fragment.
     *
     * @return the endnote, or {@code null} if none
     */
    public org.aspose.pdf.Note getEndNote() {
        return endNote;
    }

    /**
     * Sets the endnote associated with this text fragment.
     *
     * @param endNote the endnote to associate
     */
    public void setEndNote(org.aspose.pdf.Note endNote) {
        this.endNote = endNote;
    }

    @Override
    public String toString() {
        return text;
    }
}
