package org.aspose.pdf;

import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfFloat;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.aspose.pdf.engine.parser.ContentStreamParser;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Absorbs (finds) all image placements on PDF pages.
 * <p>
 * Processes the content stream to track the current transformation matrix (CTM),
 * and records each image XObject invocation (Do operator) with its CTM.
 * </p>
 * <p>Usage:
 * <pre>
 *   ImagePlacementAbsorber absorber = new ImagePlacementAbsorber();
 *   page.accept(absorber);
 *   List&lt;ImagePlacement&gt; placements = absorber.getImagePlacements();
 * </pre>
 * </p>
 */
public class ImagePlacementAbsorber {

    private static final Logger LOG = Logger.getLogger(ImagePlacementAbsorber.class.getName());

    private final List<ImagePlacement> placements = new ArrayList<>();

    /**
     * Visits a page and finds all image placements.
     *
     * @param page the PDF page to process
     * @throws IOException if content stream processing fails
     */
    public void visit(Page page) throws IOException {
        if (page == null) throw new IllegalArgumentException("Page must not be null");
        Resources res = page.getResources();
        PdfDictionary xobjects = res == null ? null : res.getXObjects();

        Set<PdfStream> activeForms = Collections.newSetFromMap(new IdentityHashMap<>());
        collect(page, page.getContents(), xobjects, new double[]{1, 0, 0, 1, 0, 0}, activeForms, true);
    }

    /**
     * Visits every page in a document and appends the image placements found.
     * @param document the document to process
     * @throws IllegalArgumentException if document is null
     * @throws IOException if a page content stream cannot be read
     */
    public void visit(Document document) throws IOException {
        if (document == null) throw new IllegalArgumentException("Document must not be null");
        for (Page page : document.getPages()) visit(page);
    }

    private void collect(Page page, Iterable<Operator> ops, PdfDictionary xobjects,
                         double[] initialCtm, Set<PdfStream> activeForms, boolean directPage) throws IOException {
        double[] ctm = initialCtm.clone();
        Deque<double[]> ctmStack = new ArrayDeque<>();

        int operatorIndex = -1;
        for (Operator op : ops) {
            operatorIndex++;
            String name = op.getName();
            List<PdfBase> operands = op.getOperands();
            switch (name) {
                case "q":
                    ctmStack.push(ctm.clone());
                    break;
                case "Q":
                    if (!ctmStack.isEmpty()) ctm = ctmStack.pop();
                    break;
                case "cm":
                    if (operands.size() >= 6) {
                        double[] m = extractMatrix(operands);
                        ctm = multiplyMatrix(m, ctm);
                    }
                    break;
                case "Do":
                    if (xobjects != null && operands.size() >= 1 && operands.get(0) instanceof PdfName) {
                        String xName = ((PdfName) operands.get(0)).getName();
                        PdfBase xobj = xobjects.get(xName);
                        xobj = resolveRef(xobj);
                        if (xobj instanceof PdfStream) {
                            PdfStream s = (PdfStream) xobj;
                            String subtype = s.getNameAsString("Subtype");
                            if ("Image".equals(subtype)) {
                                XImage img = new XImage(s, xName, null);
                                Matrix mat = new Matrix(ctm[0], ctm[1], ctm[2],
                                        ctm[3], ctm[4], ctm[5]);
                                placements.add(new ImagePlacement(img, mat, page, directPage ? operatorIndex : -1));
                            } else if ("Form".equals(subtype) && activeForms.size() < 64
                                    && activeForms.add(s)) {
                                try {
                                    // ISO 32000-1 §8.10: a form has its own graphics state,
                                    // resources and matrix, concatenated with the caller's CTM.
                                    PdfDictionary resources = s.getDictionary("Resources");
                                    PdfDictionary formXObjects = resources == null ? xobjects
                                            : resources.getDictionary("XObject");
                                    double[] formMatrix = {1, 0, 0, 1, 0, 0};
                                    PdfBase matrix = resolveRef(s.get("Matrix"));
                                    if (matrix instanceof PdfArray && ((PdfArray) matrix).size() >= 6) {
                                        for (int i = 0; i < 6; i++) {
                                            formMatrix[i] = getNumber(resolveRef(((PdfArray) matrix).get(i)));
                                        }
                                    }
                                    collect(page, ContentStreamParser.parseToCollection(s), formXObjects,
                                            multiplyMatrix(formMatrix, ctm), activeForms, false);
                                } finally {
                                    activeForms.remove(s);
                                }
                            }
                        }
                    }
                    break;
                case "BI":
                    if (operands.size() >= 2 && operands.get(0) instanceof PdfDictionary
                            && operands.get(1) instanceof org.aspose.pdf.engine.pdfobjects.PdfString) {
                        PdfStream inline = inlineImage((PdfDictionary) operands.get(0),
                                ((org.aspose.pdf.engine.pdfobjects.PdfString) operands.get(1)).getBytes());
                        Matrix mat = new Matrix(ctm[0], ctm[1], ctm[2], ctm[3], ctm[4], ctm[5]);
                        placements.add(new ImagePlacement(new XImage(inline, "inline", null), mat, page,
                                directPage ? operatorIndex : -1));
                    }
                    break;
                default:
                    break;
            }
        }
    }

    private static PdfStream inlineImage(PdfDictionary dictionary, byte[] data) {
        PdfStream image = new PdfStream(dictionary, data);
        // Inline image keys and values may be abbreviated (ISO 32000-1, 8.9.7).
        String[][] keys = {{"W", "Width"}, {"H", "Height"}, {"BPC", "BitsPerComponent"},
                {"CS", "ColorSpace"}, {"F", "Filter"}, {"DP", "DecodeParms"},
                {"IM", "ImageMask"}, {"D", "Decode"}, {"I", "Interpolate"}};
        for (String[] pair : keys) {
            if (image.get(pair[1]) == null && image.get(pair[0]) != null) image.set(pair[1], image.get(pair[0]));
        }
        image.set("ColorSpace", expandInlineName(image.get("ColorSpace")));
        image.set("Filter", expandInlineName(image.get("Filter")));
        return image;
    }

    private static PdfBase expandInlineName(PdfBase value) {
        if (value instanceof PdfArray) {
            PdfArray copy = new PdfArray();
            for (PdfBase entry : (PdfArray) value) copy.add(expandInlineName(entry));
            return copy;
        }
        if (!(value instanceof PdfName)) return value;
        switch (((PdfName) value).getName()) {
            case "G": return PdfName.of("DeviceGray");
            case "RGB": return PdfName.of("DeviceRGB");
            case "CMYK": return PdfName.of("DeviceCMYK");
            case "I": return PdfName.of("Indexed");
            case "AHx": return PdfName.of("ASCIIHexDecode");
            case "A85": return PdfName.of("ASCII85Decode");
            case "LZW": return PdfName.of("LZWDecode");
            case "Fl": return PdfName.of("FlateDecode");
            case "RL": return PdfName.of("RunLengthDecode");
            case "CCF": return PdfName.of("CCITTFaxDecode");
            case "DCT": return PdfName.of("DCTDecode");
            default: return value;
        }
    }

    /**
     * Returns the list of found image placements.
     *
     * @return unmodifiable list of placements
     */
    public List<ImagePlacement> getImagePlacements() {
        return Collections.unmodifiableList(placements);
    }

    /**
     * Clears previously found placements.
     */
    public void reset() {
        placements.clear();
    }

    private static double[] extractMatrix(List<PdfBase> operands) {
        double[] m = new double[6];
        for (int i = 0; i < 6 && i < operands.size(); i++) {
            m[i] = getNumber(operands.get(i));
        }
        return m;
    }

    private static double[] multiplyMatrix(double[] m1, double[] m2) {
        return new double[]{
            m1[0] * m2[0] + m1[1] * m2[2],
            m1[0] * m2[1] + m1[1] * m2[3],
            m1[2] * m2[0] + m1[3] * m2[2],
            m1[2] * m2[1] + m1[3] * m2[3],
            m1[4] * m2[0] + m1[5] * m2[2] + m2[4],
            m1[4] * m2[1] + m1[5] * m2[3] + m2[5]
        };
    }

    private static double getNumber(PdfBase val) {
        if (val instanceof PdfInteger) return ((PdfInteger) val).intValue();
        if (val instanceof PdfFloat) return ((PdfFloat) val).doubleValue();
        return 0;
    }

    private static PdfBase resolveRef(PdfBase val) {
        if (val instanceof PdfObjectReference) {
            try {
                return ((PdfObjectReference) val).dereference();
            } catch (IOException e) {
                LOG.warning(() -> "Failed to dereference: " + e.getMessage());
                return null;
            }
        }
        return val;
    }
}
