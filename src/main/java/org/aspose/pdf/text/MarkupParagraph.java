package org.aspose.pdf.text;

import org.aspose.pdf.Rectangle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A paragraph detected during markup analysis of a PDF page.
 * <p>
 * Groups text fragments that belong to the same logical paragraph based
 * on vertical proximity and reading order.
 * </p>
 */
public class MarkupParagraph {

    private final List<TextFragment> fragments = new ArrayList<>();
    private final java.util.Set<Integer> lineStarts = new java.util.HashSet<>();
    private final java.util.Set<Integer> trailingLineSpaces = new java.util.HashSet<>();
    private boolean hasDetectedLines;

    /**
     * Returns the text fragments in this paragraph.
     *
     * @return unmodifiable list of fragments
     */
    public List<TextFragment> getFragments() {
        return Collections.unmodifiableList(fragments);
    }

    /**
     * Adds a text fragment to this paragraph.
     *
     * @param fragment the fragment to add
     */
    public void addFragment(TextFragment fragment) {
        if (fragment != null) {
            fragments.add(fragment);
        }
    }

    /** Adds a detected line without changing the public fragment collection. */
    void addLine(List<TextFragment> line) {
        hasDetectedLines = true;
        if (!fragments.isEmpty()) lineStarts.add(fragments.size());
        int lastVisible = line.size() - 1;
        while (lastVisible >= 0) {
            String text = line.get(lastVisible).getText();
            if (text != null && !text.trim().isEmpty()) break;
            lastVisible--;
        }
        for (int i = 0; i < line.size(); i++) {
            if (i > lastVisible) trailingLineSpaces.add(fragments.size());
            addFragment(line.get(i));
        }
    }

    /**
     * Returns the concatenated text of all fragments, inserting spaces between
     * separate fragments when their geometry does not indicate a joined word.
     *
     * @return the paragraph text
     */
    public String getText() {
        StringBuilder sb = new StringBuilder();
        TextFragment previous = null;
        boolean pendingLineBreak = false;
        for (int i = 0; i < fragments.size(); i++) {
            if (lineStarts.contains(i)) pendingLineBreak = true;
            if (trailingLineSpaces.contains(i)) continue;
            TextFragment fragment = fragments.get(i);
            String text = fragment.getText();
            if (text == null || text.isEmpty()) continue;
            if (pendingLineBreak && sb.length() > 0) {
                sb.append(System.lineSeparator());
            } else if (sb.length() > 0 && !isSpacing(sb.charAt(sb.length() - 1))
                    && !isSpacing(text.charAt(0)) && !visiblyAdjacent(previous, fragment)) sb.append(' ');
            pendingLineBreak = false;
            sb.append(text);
            previous = fragment;
        }
        return hasDetectedLines ? sb.toString().trim() : sb.toString();
    }

    /** A near-zero horizontal gap can split one word across text operators. */
    private static boolean visiblyAdjacent(TextFragment previous, TextFragment current) {
        if (previous == null || previous.getPosition() == null || current.getPosition() == null
                || previous.getRotation() != 0 || current.getRotation() != 0) return false;
        Rectangle left = previous.getRectangle();
        Rectangle right = current.getRectangle();
        if (left == null || right == null || right.getLLX() < left.getLLX()) return false;
        double fontSize = Math.min(previous.getTextState().getFontSize(), current.getTextState().getFontSize());
        if (!Double.isFinite(fontSize) || fontSize <= 0) return false;
        if (Math.abs(previous.getPosition().getYIndent() - current.getPosition().getYIndent()) > 2.0) return false;
        double gap = right.getLLX() - left.getURX();
        return gap >= -fontSize * 0.1 && gap <= fontSize * 0.1;
    }

    private static boolean isSpacing(char c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c);
    }
}
