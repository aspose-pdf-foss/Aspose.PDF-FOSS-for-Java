package org.aspose.pdf.facades;

import org.aspose.pdf.Document;
import org.aspose.pdf.Page;
import org.aspose.pdf.PageCollection;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfString;
import org.aspose.pdf.text.TextFragment;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.aspose.pdf.text.TextFragmentCollection;
import org.aspose.pdf.text.TextReplaceOptions;
import org.aspose.pdf.text.TextSearchOptions;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Provides methods for editing PDF content, primarily text replacement operations.
 * <p>
 * Usage pattern: create an instance, bind a PDF via {@link #bindPdf(String)},
 * perform operations, then {@link #save(String)}.
 */
public class PdfContentEditor implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(PdfContentEditor.class.getName());

    private Document document;
    private TextReplaceOptions textReplaceOptions;
    private final ReplaceTextStrategy replaceTextStrategy = new ReplaceTextStrategy();

    /**
     * Creates a new {@code PdfContentEditor} instance.
     */
    public PdfContentEditor() {
    }

    /**
     * Returns the text replace options used by this editor.
     *
     * @return the text replace options, or null
     */
    public TextReplaceOptions getTextReplaceOptions() {
        return textReplaceOptions;
    }

    /**
     * Sets the text replace options.
     *
     * @param options the text replace options
     */
    public void setTextReplaceOptions(TextReplaceOptions options) {
        this.textReplaceOptions = options;
    }

    /**
     * Returns text-replacement strategy settings.
     *
     * @return replacement strategy configuration
     */
    public ReplaceTextStrategy getReplaceTextStrategy() {
        return replaceTextStrategy;
    }

    /**
     * Binds a PDF file to this editor.
     *
     * @param inputFile path to the PDF file
     * @return {@code true} on success
     */
    public boolean bindPdf(String inputFile) {
        try {
            this.document = new Document(inputFile);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to bind PDF from file: " + inputFile, e);
            return false;
        }
    }

    /**
     * Binds a PDF from an input stream.
     *
     * @param inputStream the input stream containing PDF data
     * @return {@code true} on success
     */
    public boolean bindPdf(InputStream inputStream) {
        try {
            this.document = new Document(inputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to bind PDF from stream", e);
            return false;
        }
    }

    /**
     * Binds an existing {@link Document} to this editor.
     *
     * @param document the document to bind
     * @return {@code true} on success
     */
    public boolean bindPdf(Document document) {
        if (document == null) {
            LOG.warning("Cannot bind null document");
            return false;
        }
        this.document = document;
        return true;
    }

    /**
     * Saves the bound document to a file.
     *
     * @param outputFile path to the output file
     * @return {@code true} on success
     */
    public boolean save(String outputFile) {
        try {
            document.requestFullRewrite();
            document.save(outputFile);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to save PDF to file: " + outputFile, e);
            return false;
        }
    }

    /**
     * Saves the bound document to an output stream.
     *
     * @param outputStream the output stream
     * @return {@code true} on success
     */
    public boolean save(OutputStream outputStream) {
        try {
            document.requestFullRewrite();
            document.save(outputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to save PDF to stream", e);
            return false;
        }
    }

    /**
     * Replaces all occurrences of the specified text throughout the entire document.
     *
     * @param searchText  the text to find
     * @param replaceText the replacement text
     * @return {@code true} if at least one replacement was made
     */
    public boolean replaceText(String searchText, String replaceText) {
        try {
            TextFragmentAbsorber absorber = createAbsorber(searchText);
            PageCollection pages = document.getPages();
            boolean replaced = false;
            for (int i = 1; i <= pages.getCount(); i++) {
                Page page = pages.get(i);
                page.accept(absorber);
            }
            TextFragmentCollection fragments = absorber.getTextFragments();
            int limit = replacementLimit(fragments);
            for (int i = 1; i <= limit; i++) {
                TextFragment fragment = fragments.get(i);
                fragment.setText(replaceText);
                replaced = true;
            }
            LOG.fine("Replaced text '" + searchText + "' with '" + replaceText + "' in document");
            return replaced;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to replace text", e);
            return false;
        }
    }

    /**
     * Replaces text throughout the document using the specified font size.
     *
     * @param searchText text to find
     * @param replaceText replacement text
     * @param fontSize replacement font size in points, which must be positive
     * @return {@code true} if at least one occurrence was replaced
     */
    public boolean replaceText(String searchText, String replaceText, int fontSize) {
        if (fontSize <= 0) throw new IllegalArgumentException("fontSize must be positive");
        if (document == null) return false;
        try {
            TextFragmentAbsorber absorber = createAbsorber(searchText);
            for (Page page : document.getPages()) page.accept(absorber);
            TextFragmentCollection fragments = absorber.getTextFragments();
            int limit = replacementLimit(fragments);
            for (int i = 1; i <= limit; i++) {
                TextFragment fragment = fragments.get(i);
                fragment.getTextState().setFontSize(fontSize);
                fragment.setText(replaceText);
            }
            return limit > 0;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to replace text with font size", e);
            return false;
        }
    }

    /**
     * Replaces all occurrences of the specified text on a specific page.
     *
     * @param searchText  the text to find
     * @param pageNumber  1-based page number
     * @param replaceText the replacement text
     * @return {@code true} if at least one replacement was made
     */
    public boolean replaceText(String searchText, int pageNumber, String replaceText) {
        try {
            PageCollection pages = document.getPages();
            if (pageNumber < 1 || pageNumber > pages.getCount()) {
                LOG.warning("Page number " + pageNumber + " is out of range");
                return false;
            }
            TextFragmentAbsorber absorber = createAbsorber(searchText);
            Page page = pages.get(pageNumber);
            page.accept(absorber);
            boolean replaced = false;
            TextFragmentCollection fragments = absorber.getTextFragments();
            int limit = replacementLimit(fragments);
            for (int i = 1; i <= limit; i++) {
                TextFragment fragment = fragments.get(i);
                fragment.setText(replaceText);
                replaced = true;
            }
            LOG.fine("Replaced text on page " + pageNumber);
            return replaced;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to replace text on page " + pageNumber, e);
            return false;
        }
    }

    /**
     * Returns the bound document.
     *
     * @return the document, or {@code null} if no document is bound
     */
    public Document getDocument() {
        return document;
    }

    /**
     * Returns stamp metadata stored on a page.
     *
     * @param pageNumber 1-based page number
     * @return an array of stamp info records
     */
    public StampInfo[] getStamps(int pageNumber) {
        if (document == null) {
            return new StampInfo[0];
        }
        try {
            PageCollection pages = document.getPages();
            if (pageNumber < 1 || pageNumber > pages.getCount()) {
                return new StampInfo[0];
            }
            PdfArray records = pages.get(pageNumber).getStampInfoRecords();
            java.util.List<StampInfo> infos = new java.util.ArrayList<>();
            for (int i = 0; i < records.size(); i++) {
                PdfBase item = records.get(i);
                if (!(item instanceof PdfDictionary)) {
                    continue;
                }
                PdfDictionary dict = (PdfDictionary) item;
                String type = null;
                PdfBase typeBase = dict.get("Type");
                if (typeBase instanceof PdfString) {
                    type = ((PdfString) typeBase).getString();
                }
                String text = null;
                PdfBase textBase = dict.get("Text");
                if (textBase instanceof PdfString) {
                    text = ((PdfString) textBase).getString();
                }
                int stampId = dict.getInt("StampId", 0);
                double x = dict.getFloat("X", 0);
                double y = dict.getFloat("Y", 0);
                double width = dict.getFloat("Width", 0);
                double height = dict.getFloat("Height", 0);
                infos.add(new StampInfo(stampId, type, text, new Rectangle(x, y, x + width, y + height)));
            }
            return infos.toArray(new StampInfo[0]);
        } catch (IOException e) {
            LOG.log(Level.FINE, "Failed to enumerate stamps", e);
            return new StampInfo[0];
        }
    }

    /**
     * Deletes a stamp metadata entry by stamp id.
     *
     * @param pageNumber 1-based page number
     * @param stampId stamp identifier
     * @return {@code true} if a metadata entry was removed
     */
    public boolean deleteStampById(int pageNumber, int stampId) {
        if (document == null) {
            return false;
        }
        try {
            PageCollection pages = document.getPages();
            if (pageNumber < 1 || pageNumber > pages.getCount()) {
                return false;
            }
            boolean removed = pages.get(pageNumber).removeStampById(stampId);
            if (removed) {
                document.requestFullRewrite();
            }
            return removed;
        } catch (IOException e) {
            LOG.log(Level.FINE, "Failed to delete stamp metadata", e);
        }
        return false;
    }

    /**
     * Deletes stamp metadata entries by stamp id from all pages.
     *
     * @param stampId stamp identifier
     * @return {@code true} if at least one metadata entry was removed
     */
    public boolean deleteStampById(int stampId) {
        if (document == null) {
            return false;
        }
        boolean removed = false;
        try {
            PageCollection pages = document.getPages();
            for (int i = 1; i <= pages.getCount(); i++) {
                removed |= deleteStampById(i, stampId);
            }
        } catch (IOException e) {
            LOG.log(Level.FINE, "Failed to delete stamp metadata", e);
        }
        return removed;
    }

    /**
     * Creates a {@link org.aspose.pdf.annotations.TextAnnotation} on
     * the given page at the given rectangle. Mirrors C#
     * {@code PdfContentEditor.CreateText(Rectangle, string, string, bool, string, int)}.
     */
    public boolean createText(org.aspose.pdf.Rectangle rect, String title,
                              String contents, boolean open, String icon, int pageNumber) {
        if (document == null) {
            LOG.warning("createText requires a bound document");
            return false;
        }
        try {
            org.aspose.pdf.PageCollection pages = document.getPages();
            if (pageNumber < 1 || pageNumber > pages.getCount()) return false;
            org.aspose.pdf.Page page = pages.get(pageNumber);
            org.aspose.pdf.annotations.TextAnnotation a =
                    new org.aspose.pdf.annotations.TextAnnotation(page, rect);
            if (title != null) a.setTitle(title);
            if (contents != null) a.setContents(contents);
            a.setOpen(open);
            if (icon != null) a.setIcon(icon);
            page.getAnnotations().add(a);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "createText failed", e);
            return false;
        }
    }

    /** Creates a line annotation with endpoints and border settings.
     * @param rect annotation rectangle
     * @param contents annotation text
     * @param x1 first endpoint x coordinate
     * @param y1 first endpoint y coordinate
     * @param x2 second endpoint x coordinate
     * @param y2 second endpoint y coordinate
     * @param pageNumber 1-based page number
     * @param borderWidth border width in points
     * @param color line color
     * @param borderStyle PDF border style name
     * @param dashArray dash pattern, or null
     * @param lineEndings endpoint style names, or null
     * @return true on success */
    public boolean createLine(Rectangle rect, String contents, double x1, double y1, double x2, double y2,
                              int pageNumber, int borderWidth, org.aspose.pdf.Color color, String borderStyle,
                              int[] dashArray, String[] lineEndings) {
        if (document == null || rect == null || pageNumber < 1 || borderWidth < 0) return false;
        try {
            if (pageNumber > document.getPages().getCount()) return false;
            Page page = document.getPages().get(pageNumber);
            org.aspose.pdf.annotations.LineAnnotation line = new org.aspose.pdf.annotations.LineAnnotation(page, rect, x1, y1, x2, y2);
            if (contents != null) line.setContents(contents);
            if (color != null) line.setColor(color);
            org.aspose.pdf.annotations.Border border = new org.aspose.pdf.annotations.Border(line);
            border.setWidth(borderWidth);
            if ("D".equals(borderStyle)) {
                border.setStyle(org.aspose.pdf.annotations.BorderStyle.Dashed);
                if (dashArray != null) border.setDash(dashArray);
            } else if ("B".equals(borderStyle)) border.setStyle(org.aspose.pdf.annotations.BorderStyle.Beveled);
            else if ("I".equals(borderStyle)) border.setStyle(org.aspose.pdf.annotations.BorderStyle.Inset);
            else if ("U".equals(borderStyle)) border.setStyle(org.aspose.pdf.annotations.BorderStyle.Underline);
            if (lineEndings != null) {
                if (lineEndings.length > 0) line.setStartingStyle(parseLineEnding(lineEndings[0]));
                if (lineEndings.length > 1) line.setEndingStyle(parseLineEnding(lineEndings[1]));
            }
            page.getAnnotations().add(line);
            return true;
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Failed to create line annotation", e);
            return false;
        }
    }

    /**
     * Creates a curve annotation from alternating x/y vertices.
     *
     * @param lineInfo line appearance and vertices
     * @param pageNumber one-based page number
     * @param annotRect annotation bounds
     * @param contents descriptive annotation text
     * @return true if the annotation was created
     */
    public boolean drawCurve(LineInfo lineInfo, int pageNumber, Rectangle annotRect, String contents) {
        if (document == null || lineInfo == null || annotRect == null || pageNumber < 1) return false;
        float[] coords = lineInfo.getVerticeCoordinate();
        if (coords == null || coords.length < 4 || (coords.length & 1) != 0) return false;
        for (float value : coords) if (!Float.isFinite(value)) return false;
        try {
            if (pageNumber > document.getPages().getCount()) return false;
            Page page = document.getPages().get(pageNumber);
            org.aspose.pdf.annotations.PolylineAnnotation annotation =
                    new org.aspose.pdf.annotations.PolylineAnnotation(page, annotRect);
            org.aspose.pdf.engine.pdfobjects.PdfArray vertices = new org.aspose.pdf.engine.pdfobjects.PdfArray();
            for (float value : coords) vertices.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(value));
            annotation.getPdfDictionary().set(org.aspose.pdf.engine.pdfobjects.PdfName.of("Vertices"), vertices);
            annotation.setContents(contents);
            java.awt.Color color = lineInfo.getLineColor();
            annotation.setColor(org.aspose.pdf.Color.fromArgb(color.getRed(), color.getGreen(), color.getBlue()));
            org.aspose.pdf.annotations.Border border = new org.aspose.pdf.annotations.Border(annotation);
            border.setWidth(lineInfo.getLineWidth());
            org.aspose.pdf.annotations.BorderStyle[] styles = {
                    org.aspose.pdf.annotations.BorderStyle.Solid, org.aspose.pdf.annotations.BorderStyle.Dashed,
                    org.aspose.pdf.annotations.BorderStyle.Beveled, org.aspose.pdf.annotations.BorderStyle.Inset,
                    org.aspose.pdf.annotations.BorderStyle.Underline};
            border.setStyle(styles[lineInfo.getBorderStyle()]);
            if (lineInfo.getLineDashPattern() != null) border.setDash(lineInfo.getLineDashPattern());
            org.aspose.pdf.engine.pdfobjects.PdfDictionary bs = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
            bs.set(org.aspose.pdf.engine.pdfobjects.PdfName.of("W"),
                    org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(lineInfo.getLineWidth()));
            String[] styleNames = {"S", "D", "B", "I", "U"};
            bs.set(org.aspose.pdf.engine.pdfobjects.PdfName.of("S"),
                    org.aspose.pdf.engine.pdfobjects.PdfName.of(styleNames[lineInfo.getBorderStyle()]));
            if (lineInfo.getLineDashPattern() != null) {
                org.aspose.pdf.engine.pdfobjects.PdfArray dash = new org.aspose.pdf.engine.pdfobjects.PdfArray();
                for (int value : lineInfo.getLineDashPattern()) dash.add(org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(value));
                bs.set(org.aspose.pdf.engine.pdfobjects.PdfName.of("D"), dash);
            }
            annotation.getPdfDictionary().set(org.aspose.pdf.engine.pdfobjects.PdfName.of("BS"), bs);
            if (annotRect.getWidth() > 0 && annotRect.getHeight() > 0) {
                // ISO 32000-1 12.5.5: the appearance is a Form XObject in
                // annotation-local coordinates; viewers can paint it directly.
                StringBuilder content = new StringBuilder();
                content.append(String.format(java.util.Locale.ROOT, "q %.6f %.6f %.6f RG %d w ",
                        color.getRed() / 255.0, color.getGreen() / 255.0, color.getBlue() / 255.0,
                        lineInfo.getLineWidth()));
                int[] pattern = lineInfo.getLineDashPattern();
                if (lineInfo.getBorderStyle() == 1) {
                    content.append('[');
                    if (pattern == null || pattern.length == 0) content.append("3 ");
                    else for (int dash : pattern) content.append(Math.max(0, dash)).append(' ');
                    content.append("] 0 d ");
                }
                for (int i = 0; i < coords.length; i += 2) {
                    content.append(String.format(java.util.Locale.ROOT, "%.6f %.6f %s ",
                            coords[i] - annotRect.getLLX(), coords[i + 1] - annotRect.getLLY(), i == 0 ? "m" : "l"));
                }
                content.append("S Q\n");
                org.aspose.pdf.engine.pdfobjects.PdfStream appearance = new org.aspose.pdf.engine.pdfobjects.PdfStream();
                appearance.setDecodedData(content.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                appearance.set(org.aspose.pdf.engine.pdfobjects.PdfName.TYPE, org.aspose.pdf.engine.pdfobjects.PdfName.of("XObject"));
                appearance.set(org.aspose.pdf.engine.pdfobjects.PdfName.SUBTYPE, org.aspose.pdf.engine.pdfobjects.PdfName.of("Form"));
                org.aspose.pdf.engine.pdfobjects.PdfArray bbox = new org.aspose.pdf.engine.pdfobjects.PdfArray();
                bbox.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(0));
                bbox.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(0));
                bbox.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(annotRect.getWidth()));
                bbox.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(annotRect.getHeight()));
                appearance.set(org.aspose.pdf.engine.pdfobjects.PdfName.BBOX, bbox);
                org.aspose.pdf.engine.pdfobjects.PdfDictionary ap = new org.aspose.pdf.engine.pdfobjects.PdfDictionary();
                ap.set(org.aspose.pdf.engine.pdfobjects.PdfName.of("N"), document.registerImportedObject(appearance));
                annotation.getPdfDictionary().set(org.aspose.pdf.engine.pdfobjects.PdfName.of("AP"), ap);
            }
            if (!lineInfo.getVisibility()) annotation.setFlags(org.aspose.pdf.annotations.AnnotationFlags.Hidden);
            page.getAnnotations().add(annotation);
            return true;
        } catch (IOException | IllegalArgumentException e) {
            LOG.log(Level.WARNING, "Failed to create curve annotation", e);
            return false;
        }
    }

    /**
     * Creates a curve annotation from an AWT rectangle.
     * @param lineInfo line appearance and vertices
     * @param pageNumber one-based page number
     * @param annotRect annotation rectangle in PDF coordinates
     * @param contents descriptive annotation text
     * @return true if the annotation was created
     */
    public boolean drawCurve(LineInfo lineInfo, int pageNumber, java.awt.Rectangle annotRect, String contents) {
        if (annotRect == null) return false;
        return drawCurve(lineInfo, pageNumber, new Rectangle(annotRect.getMinX(), annotRect.getMinY(),
                annotRect.getMaxX(), annotRect.getMaxY()), contents);
    }

    /**
     * Adds an embedded-file annotation to a page.
     *
     * @param rect annotation rectangle in PDF coordinates
     * @param contents annotation text
     * @param filePath path of the file to embed
     * @param pageNumber one-based page number
     * @param icon standard file-attachment icon name, or null for the default
     * @return true when the attachment was added
     */
    public boolean createFileAttachment(Rectangle rect, String contents, String filePath,
                                        int pageNumber, String icon) {
        if (document == null || rect == null || filePath == null || pageNumber < 1) return false;
        try {
            java.nio.file.Path path = java.nio.file.Paths.get(filePath);
            if (!java.nio.file.Files.isRegularFile(path) || pageNumber > document.getPages().getCount()) return false;
            Page page = document.getPages().get(pageNumber);
            // ISO 32000-1 12.5.6.15: /FS is a file specification containing
            // the embedded file stream; the icon belongs to the annotation.
            org.aspose.pdf.FileSpecification file = new org.aspose.pdf.FileSpecification(filePath);
            org.aspose.pdf.annotations.FileAttachmentAnnotation annotation =
                    new org.aspose.pdf.annotations.FileAttachmentAnnotation(page, rect);
            annotation.setContents(contents);
            annotation.setIcon(icon);
            annotation.getPdfDictionary().set(org.aspose.pdf.engine.pdfobjects.PdfName.of("FS"),
                    document.registerImportedObject(file.getPdfDictionary()));
            page.getAnnotations().add(annotation);
            return true;
        } catch (IOException | java.nio.file.InvalidPathException e) {
            LOG.log(Level.WARNING, "Failed to create file attachment", e);
            return false;
        }
    }

    /**
     * Removes embedded files and file-attachment annotations from the bound document.
     *
     * @return true when a document was bound and its attachments were removed
     */
    public boolean deleteAttachments() {
        if (document == null) return false;
        try {
            for (Page page : document.getPages()) {
                org.aspose.pdf.annotations.AnnotationCollection annotations = page.getAnnotations();
                for (int i = annotations.size(); i >= 1; i--) {
                    if (annotations.get(i) instanceof org.aspose.pdf.annotations.FileAttachmentAnnotation) {
                        annotations.delete(i);
                    }
                }
            }
            document.getEmbeddedFiles().delete();
            return true;
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Failed to delete attachments", e);
            return false;
        }
    }

    private static org.aspose.pdf.annotations.LineEnding parseLineEnding(String value) {
        try { return org.aspose.pdf.annotations.LineEnding.valueOf(value); }
        catch (IllegalArgumentException | NullPointerException e) { return org.aspose.pdf.annotations.LineEnding.None; }
    }

    /** Creates a web link annotation.
     * @param rect link rectangle
     * @param url URI to open
     * @param pageNumber 1-based page number
     * @return true if the annotation was added */
    public boolean createWebLink(org.aspose.pdf.Rectangle rect, String url, int pageNumber) {
        return createWebLink(rect, url, pageNumber, null);
    }

    /** Creates a web link annotation with an optional border color.
     * @param rect link rectangle
     * @param url URI to open
     * @param pageNumber 1-based page number
     * @param color annotation color, or null for the default
     * @return true if the annotation was added */
    public boolean createWebLink(org.aspose.pdf.Rectangle rect, String url, int pageNumber, org.aspose.pdf.Color color) {
        if (document == null || rect == null || url == null || pageNumber < 1) return false;
        try {
            if (pageNumber > document.getPages().getCount()) return false;
            org.aspose.pdf.Page page = document.getPages().get(pageNumber);
            org.aspose.pdf.annotations.LinkAnnotation link = new org.aspose.pdf.annotations.LinkAnnotation(page, rect);
            link.setAction(new org.aspose.pdf.GoToURIAction(url));
            if (color != null) link.setColor(color);
            page.getAnnotations().add(link);
            return true;
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Failed to create web link", e);
            return false;
        }
    }

    /** Creates a link to another page of the bound document.
     * @param rect link rectangle
     * @param destinationPage 1-based destination page
     * @param sourcePage 1-based source page
     * @return true if the annotation was added */
    public boolean createLocalLink(Rectangle rect, int destinationPage, int sourcePage) {
        return createLocalLink(rect, destinationPage, sourcePage, null);
    }

    /** Creates a colored link to another page of the bound document.
     * @param rect link rectangle
     * @param destinationPage 1-based destination page
     * @param sourcePage 1-based source page
     * @param color annotation color, or null
     * @return true if the annotation was added */
    public boolean createLocalLink(Rectangle rect, int destinationPage, int sourcePage, org.aspose.pdf.Color color) {
        if (document == null || rect == null || sourcePage < 1 || destinationPage < 1) return false;
        try {
            PageCollection pages = document.getPages();
            if (sourcePage > pages.getCount() || destinationPage > pages.getCount()) return false;
            org.aspose.pdf.annotations.LinkAnnotation link = new org.aspose.pdf.annotations.LinkAnnotation(pages.get(sourcePage), rect);
            link.setAction(new org.aspose.pdf.GoToAction(pages.get(destinationPage)));
            if (color != null) link.setColor(color);
            pages.get(sourcePage).getAnnotations().add(link);
            return true;
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Failed to create local link", e);
            return false;
        }
    }

    /** Extracts link annotations from every page of the bound document.
     * @return links in page order
     * @throws IOException if document pages cannot be read */
    public java.util.List<org.aspose.pdf.annotations.LinkAnnotation> extractLink() throws IOException {
        if (document == null) throw new IllegalStateException("No PDF document bound");
        java.util.List<org.aspose.pdf.annotations.LinkAnnotation> links = new java.util.ArrayList<>();
        for (Page page : document.getPages()) {
            for (org.aspose.pdf.annotations.Annotation annotation : page.getAnnotations())
                if (annotation instanceof org.aspose.pdf.annotations.LinkAnnotation)
                    links.add((org.aspose.pdf.annotations.LinkAnnotation) annotation);
        }
        return links;
    }

    /**
     * Closes the editor and releases the bound document.
     */
    public void close() {
        if (document != null) {
            try {
                document.close();
            } catch (IOException e) {
                LOG.log(Level.FINE, "Error closing document", e);
            }
            document = null;
        }
    }

    private int replacementLimit(TextFragmentCollection fragments) {
        // textReplaceOptions takes precedence when explicitly set: the C# usage
        // pattern is to mutate that property without touching the (legacy)
        // ReplaceTextStrategy, and expect REPLACE_ALL to override the default
        // REPLACE_FIRST scope on ReplaceTextStrategy.
        if (textReplaceOptions != null) {
            return textReplaceOptions.getReplaceScope() == TextReplaceOptions.Scope.REPLACE_FIRST
                    ? Math.min(1, fragments.getCount())
                    : fragments.getCount();
        }
        if (replaceTextStrategy.getReplaceScope() == ReplaceTextStrategy.Scope.REPLACE_FIRST) {
            return Math.min(1, fragments.getCount());
        }
        return fragments.getCount();
    }

    private TextFragmentAbsorber createAbsorber(String searchText) {
        TextFragmentAbsorber absorber;
        if (replaceTextStrategy.isRegularExpressionUsed()) {
            absorber = new TextFragmentAbsorber(searchText, new TextSearchOptions(true));
        } else {
            absorber = new TextFragmentAbsorber(searchText);
        }
        if (textReplaceOptions != null) absorber.setTextReplaceOptions(textReplaceOptions);
        return absorber;
    }
}
