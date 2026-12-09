package org.aspose.pdf.html;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.logging.Logger;
import org.aspose.pdf.ImagePlacement;
import org.aspose.pdf.Matrix;
import org.aspose.pdf.Operator;
import org.aspose.pdf.Page;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;
import org.aspose.pdf.engine.pdfobjects.PdfStream;

/** Conservative merging of adjacent repeated image tiles for HTML output. */
final class HtmlAdjacentImageMerger {
    private static final Logger LOG = Logger.getLogger("org.aspose.pdf.html.HtmlAdjacentImageMerger");
    private static final double EPS = 1e-7;
    private static final long MAX_PIXELS = 16_000_000L;

    private HtmlAdjacentImageMerger() { }

    /**
     * Only straight page-level image paints are eligible. In particular, a
     * clipping path, ExtGState, form, inline image or intervening paint makes
     * the merge unsafe: the placement absorber does not expose that state.
     */
    static boolean safeImageOnlyPage(Page page, List<ImagePlacement> placements) throws IOException {
        PdfDictionary objects = page.getResources().getXObjects();
        if (objects == null || placements.size() < 2) return false;
        int depth = 0, imageIndex = 0;
        for (Operator op : page.getContents()) {
            String name = op.getName();
            if ("q".equals(name)) { depth++; continue; }
            if ("Q".equals(name)) { if (--depth < 0) return false; continue; }
            if ("cm".equals(name)) { if (depth == 0) return false; continue; }
            if (!"Do".equals(name) || depth == 0 || imageIndex >= placements.size()
                    || op.getOperands().size() != 1 || !(op.getOperands().get(0) instanceof PdfName)) return false;
            String resourceName = ((PdfName) op.getOperands().get(0)).getName();
            PdfBase object = objects.get(resourceName);
            if (object instanceof PdfObjectReference) object = ((PdfObjectReference) object).dereference();
            if (!(object instanceof PdfStream) || !"Image".equals(((PdfStream) object).getNameAsString("Subtype"))
                    || object != placements.get(imageIndex++).getImage().getPdfStream()) return false;
        }
        return depth == 0 && imageIndex == placements.size();
    }

    /** Returns the exclusive end of a strictly edge-adjacent repeated run. */
    static int runEnd(List<ImagePlacement> placements, int start, Rectangle crop) {
        ImagePlacement first = placements.get(start);
        if (!eligible(first, crop)) return start + 1;
        int orientation = 0, end = start + 1;
        while (end < placements.size() && end - start < 64) {
            ImagePlacement prev = placements.get(end - 1), next = placements.get(end);
            if (!eligible(next, crop) || next.getImage().getPdfStream() != first.getImage().getPdfStream()
                    || !same(first.getMatrix().getA(), next.getMatrix().getA())
                    || !same(first.getMatrix().getD(), next.getMatrix().getD())) break;
            Rectangle a = prev.getRectangle(), b = next.getRectangle();
            int step = same(a.getLLY(), b.getLLY()) && same(a.getURY(), b.getURY())
                    ? (same(a.getURX(), b.getLLX()) ? 1 : same(a.getLLX(), b.getURX()) ? -1 : 0)
                    : same(a.getLLX(), b.getLLX()) && same(a.getURX(), b.getURX())
                    ? (same(a.getURY(), b.getLLY()) ? 2 : same(a.getLLY(), b.getURY()) ? -2 : 0) : 0;
            if (step == 0 || orientation != 0 && step != orientation) break;
            orientation = step;
            end++;
        }
        return end;
    }

    private static boolean eligible(ImagePlacement placement, Rectangle crop) {
        Matrix m = placement.getMatrix();
        Rectangle r = placement.getRectangle();
        return m.getA() > 0 && m.getD() > 0 && same(m.getB(), 0) && same(m.getC(), 0)
                && r.getLLX() >= crop.getLLX() && r.getLLY() >= crop.getLLY()
                && r.getURX() <= crop.getURX() && r.getURY() <= crop.getURY();
    }

    private static boolean same(double a, double b) { return Math.abs(a - b) <= EPS; }

    /** Merges without resampling or alpha compositing; null means keep the originals. */
    static Merged merge(List<ImagePlacement> placements, int start, int end) throws IOException {
        BufferedImage tile = placements.get(start).getImage().toBufferedImage();
        if (tile == null) return null;
        Rectangle first = placements.get(start).getRectangle();
        Rectangle last = placements.get(end - 1).getRectangle();
        boolean horizontal = same(first.getLLY(), last.getLLY());
        int count = end - start;
        long width = (long) tile.getWidth() * (horizontal ? count : 1);
        long height = (long) tile.getHeight() * (horizontal ? 1 : count);
        if (!withinLimit(width, height)) {
            LOG.fine(() -> "Keeping image tiles separate: composite size " + width + "x" + height);
            return null;
        }
        BufferedImage combined = new BufferedImage((int) width, (int) height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = combined.createGraphics();
        try {
            g.setComposite(AlphaComposite.Src);
            boolean increasing = horizontal ? first.getLLX() < last.getLLX() : first.getLLY() < last.getLLY();
            for (int i = 0; i < count; i++) {
                int index = horizontal ? (increasing ? i : count - 1 - i) : (increasing ? count - 1 - i : i);
                g.drawImage(tile, horizontal ? index * tile.getWidth() : 0,
                        horizontal ? 0 : index * tile.getHeight(), null);
            }
        } finally { g.dispose(); }
        Rectangle bounds = new Rectangle(Math.min(first.getLLX(), last.getLLX()), Math.min(first.getLLY(), last.getLLY()),
                Math.max(first.getURX(), last.getURX()), Math.max(first.getURY(), last.getURY()));
        return new Merged(combined, bounds);
    }

    static boolean withinLimit(long width, long height) {
        return width > 0 && height > 0 && width <= Integer.MAX_VALUE && height <= Integer.MAX_VALUE
                && width * height <= MAX_PIXELS;
    }

    static final class Merged {
        final BufferedImage image;
        final Rectangle rectangle;
        Merged(BufferedImage image, Rectangle rectangle) { this.image = image; this.rectangle = rectangle; }
    }
}
