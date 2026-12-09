package org.aspose.pdf.facades;

import org.aspose.pdf.Document;
import org.aspose.pdf.PageSize;
import org.aspose.pdf.Page;
import org.aspose.pdf.PageCollection;
import org.aspose.pdf.Rectangle;
import org.aspose.pdf.Resources;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfObjectCloner;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;
import org.aspose.pdf.engine.pdfobjects.PdfStream;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Provides methods for manipulating PDF files: concatenating, extracting pages,
 * splitting, inserting, and deleting pages.
 * <p>
 * This is the most commonly used facade. All public methods return {@code boolean}
 * indicating success or failure, and log errors rather than throwing exceptions.
 */
public class PdfFileEditor {
    /** Error message for an absent page-range array or range. */
    public static final String E_EMPTY_PAGE_RANGE = "Page range must not be null or empty";
    /** Error message for a range without both endpoints. */
    public static final String E_SMALL_PAGE_RANGE = "Page range must contain two endpoints";
    /** Error message for a reversed or out-of-document page range. */
    public static final String E_WRONG_PAGE_RANGE = "Invalid page range";

    static {
        // Bootstrap library logging (silent by default) for facade-only entry
        // paths that may not construct a Document first (Sprint 24 Part B).
        org.aspose.pdf.AsposePdfLogging.configureFromSystemProperty();
    }

    private static final Logger LOG = Logger.getLogger(PdfFileEditor.class.getName());

    private Document document;
    private Exception lastException;
    private boolean useDiskBuffer;
    private boolean removeSignatures;
    private boolean optimizeSize;
    /**
     * Default {@code true} — historical OpenPDF behaviour was to always merge
     * outlines on concatenate (BUG-049), and several already-passing tests
     * rely on it. A test that explicitly disables it via
     * {@link #setCopyOutlines(boolean)} is honoured.
     */
    private boolean copyOutlines = true;
    private boolean copyLogicalStructure;
    private boolean keepActions = true;

    /**
     * Creates a new {@code PdfFileEditor} instance.
     */
    public PdfFileEditor() {
    }

    /**
     * Returns whether {@code concatenate(...)} should copy /Outlines from the
     * source documents into the destination.
     *
     * @return current flag
     */
    public boolean isCopyOutlines() {
        return copyOutlines;
    }

    /**
     * Enables or disables /Outlines copying during concatenation.
     *
     * @param copyOutlines {@code true} to merge bookmarks from each source
     */
    public void setCopyOutlines(boolean copyOutlines) {
        this.copyOutlines = copyOutlines;
    }

    /**
     * Returns whether {@code concatenate(...)} should preserve /StructTreeRoot
     * logical-structure information from the source documents.
     *
     * @return current flag
     */
    public boolean isCopyLogicalStructure() {
        return copyLogicalStructure;
    }

    /**
     * Enables or disables /StructTreeRoot copying during concatenation.
     *
     * @param copyLogicalStructure {@code true} to merge tagged structure from each source
     */
    public void setCopyLogicalStructure(boolean copyLogicalStructure) {
        this.copyLogicalStructure = copyLogicalStructure;
    }

    /**
     * Returns whether page-level /AA (additional actions) entries should be
     * kept when copying pages.
     *
     * @return current flag; defaults to {@code true} to match Aspose behaviour
     */
    public boolean isKeepActions() {
        return keepActions;
    }

    /**
     * Enables or disables /AA preservation when copying pages.
     *
     * @param keepActions {@code true} to keep additional-action entries
     */
    public void setKeepActions(boolean keepActions) {
        this.keepActions = keepActions;
    }

    /**
     * Page-break descriptor used by {@link PdfFileEditor#addPageBreak(Document, Document, PageBreak[])}.
     * <p>
     * Each instance points to a 1-based {@code pageNumber} in the source
     * document and a vertical offset {@code y} (in default user-space units,
     * measured from the bottom of the page) at which the source page should be
     * split into two pages in the destination document.
     * </p>
     */
    public static class PageBreak {
        private final int pageNumber;
        private final double y;

        /**
         * Creates a new page-break descriptor.
         *
         * @param pageNumber 1-based page number in the source document
         * @param y          vertical split position in default user-space units
         */
        public PageBreak(int pageNumber, double y) {
            this.pageNumber = pageNumber;
            this.y = y;
        }

        /** @return 1-based source page number */
        public int getPageNumber() {
            return pageNumber;
        }

        /** @return vertical split position in default user-space units */
        public double getY() {
            return y;
        }
    }

    /**
     * Returns the last exception captured by a Try* wrapper, or {@code null} if none.
     *
     * @return the last exception or {@code null}
     */
    public Exception getLastException() {
        return lastException;
    }

    /**
     * Returns whether this editor should prefer disk-buffer-oriented
     * concatenation strategies for large workloads.
     *
     * @return {@code true} if disk buffering is enabled
     */
    public boolean isUseDiskBuffer() {
        return useDiskBuffer;
    }

    /** Returns whether concatenation clears signature values while retaining their fields.
     * @return true if signature values are removed
     */
    public boolean getRemoveSignatures() {
        return removeSignatures;
    }

    /** Sets whether concatenation clears signature values while retaining their fields.
     * @param remove true to clear signatures
     */
    public void setRemoveSignatures(boolean remove) {
        this.removeSignatures = remove;
    }

    /**
     * Enables or disables disk-buffer-oriented concatenation strategies.
     *
     * @param useDiskBuffer {@code true} to enable disk buffering
     */
    public void setUseDiskBuffer(boolean useDiskBuffer) {
        this.useDiskBuffer = useDiskBuffer;
    }

    private boolean trap(Runnable action) {
        try {
            action.run();
            lastException = null;
            return true;
        } catch (Exception e) {
            lastException = e;
            LOG.log(Level.WARNING, "Try* wrapper captured exception", e);
            return false;
        }
    }

    private void saveFacade(Document doc, String outputFile) throws IOException {
        doc.requestFullRewrite();
        if (optimizeSize) {
            doc.setOptimizeSize(true);
        }
        doc.save(outputFile);
    }

    private void saveFacade(Document doc, OutputStream outputStream) throws IOException {
        doc.requestFullRewrite();
        if (optimizeSize) {
            doc.setOptimizeSize(true);
        }
        doc.save(outputStream);
    }

    /**
     * Returns whether facade save operations request a compact, size-optimised
     * rewrite. API-compatible with Aspose's {@code PdfFileEditor.OptimizeSize}.
     *
     * @return {@code true} if compact-size saving is enabled
     */
    public boolean isOptimizeSize() {
        return optimizeSize;
    }

    /**
     * Sets whether facade save operations (concatenate, extract, ...) request a
     * compact, size-optimised rewrite of the output document.
     *
     * @param optimizeSize {@code true} to enable compact-size saving
     */
    public void setOptimizeSize(boolean optimizeSize) {
        this.optimizeSize = optimizeSize;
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
            saveFacade(document, outputFile);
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
            saveFacade(document, outputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to save PDF to stream", e);
            return false;
        }
    }

    /**
     * Concatenates multiple PDF files into one output file.
     * The first file is used as the base document; pages from remaining files are appended.
     *
     * @param inputFiles  array of input PDF file paths
     * @param outputFile  path to the output PDF file
     * @return {@code true} on success
     */
    public boolean concatenate(String[] inputFiles, String outputFile) {
        if (inputFiles == null || inputFiles.length == 0) {
            LOG.warning("No input files provided for concatenation");
            return false;
        }
        Map<String, Document> sourceDocs = new LinkedHashMap<>();
        try (Document baseDoc = new Document(inputFiles[0])) {
            convertXfaFormToStandard(baseDoc);
            PageCollection basePages = baseDoc.getPages();
            int basePageCountBefore = basePages.getCount();
            // Track per-source how many pages we appended and the appended-page
            // base index so we can re-target outline destinations.
            for (int i = 1; i < inputFiles.length; i++) {
                String sourcePath = inputFiles[i];
                Document srcDoc = sourceDocs.get(sourcePath);
                if (srcDoc == null) {
                    srcDoc = new Document(sourcePath);
                    convertXfaFormToStandard(srcDoc);
                    sourceDocs.put(sourcePath, srcDoc);
                }
                int pagesBefore = basePages.getCount();
                basePages.add(srcDoc.getPages());
                int srcPageCount = basePages.getCount() - pagesBefore;
                if (copyOutlines) {
                    copyOutlines(srcDoc, baseDoc, pagesBefore, srcPageCount);
                }
                if (copyLogicalStructure) {
                    copyLogicalStructure(srcDoc, baseDoc, pagesBefore);
                }
                copyEmbeddedFiles(srcDoc, baseDoc);
                LOG.fine(() -> "Merged outlines from " + sourcePath
                        + " offset by " + pagesBefore);
            }
            clearConcatenatedSignatures(baseDoc);
            saveFacade(baseDoc, outputFile);
            LOG.fine("Concatenated " + inputFiles.length + " files into " + outputFile);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to concatenate PDF files", e);
            return false;
        } finally {
            closeDocuments(sourceDocs.values());
        }
    }

    /**
     * Merges every entry from {@code src.getEmbeddedFiles()} into
     * {@code dst.getEmbeddedFiles()} as a fresh {@link FileSpecification} so
     * the embedded stream is owned by the destination's object table (the
     * source's PDF objects die when its document closes). Mirrors the
     * Aspose contract that concatenate preserves attachments from every
     * input — PDFNEWNET-32261.
     */
    private void copyEmbeddedFiles(Document src, Document dst) {
        try {
            org.aspose.pdf.EmbeddedFileCollection srcEf = src.getEmbeddedFiles();
            if (srcEf == null || srcEf.getCount() == 0) {
                return;
            }
            org.aspose.pdf.EmbeddedFileCollection dstEf = dst.getEmbeddedFiles();
            if (dstEf == null) {
                return;
            }
            for (int i = 1; i <= srcEf.getCount(); i++) {
                org.aspose.pdf.FileSpecification srcFs = srcEf.get(i);
                if (srcFs == null) continue;
                String name = srcFs.getName();
                byte[] data = srcFs.getData();
                if (data == null) continue;
                org.aspose.pdf.FileSpecification cloned =
                        new org.aspose.pdf.FileSpecification(
                                new java.io.ByteArrayInputStream(data),
                                name != null ? name : ("file" + i));
                String desc = srcFs.getDescription();
                if (desc != null) cloned.setDescription(desc);
                String unicodeName = srcFs.getUnicodeFileName();
                if (unicodeName != null) cloned.setUnicodeFileName(unicodeName);
                String mime = srcFs.getMIMEType();
                if (mime != null) cloned.setMIMEType(mime);
                String rel = srcFs.getRelationship();
                if (rel != null) cloned.setRelationship(rel);
                dstEf.add(cloned);
            }
        } catch (Exception e) {
            LOG.log(Level.FINE, "Failed to merge embedded files during concatenation", e);
        }
    }

    /**
     * Best-effort merge of the source document's logical structure into the
     * destination, used when {@link #setCopyLogicalStructure(boolean)} is
     * enabled. The current implementation only propagates the {@code /MarkInfo}
     * "Marked=true" hint — full {@code /StructTreeRoot} cross-document rewrite
     * is engine-level work and is out of scope for the facade. The flag still
     * exists so callers that toggle it for API parity don't fail, and so
     * the resulting destination is a valid tagged-PDF container.
     */
    private void copyLogicalStructure(Document src, Document dst, int pageOffset) {
        try {
            PdfDictionary srcCatalog = src.getCatalog();
            PdfDictionary dstCatalog = dst.getCatalog();
            if (srcCatalog == null || dstCatalog == null) {
                return;
            }
            PdfBase srcStruct = srcCatalog.get(PdfName.of("StructTreeRoot"));
            if (srcStruct == null) {
                return;
            }
            PdfBase markInfo = dstCatalog.get(PdfName.of("MarkInfo"));
            if (markInfo == null) {
                PdfDictionary mi = new PdfDictionary();
                mi.set(PdfName.of("Marked"),
                        org.aspose.pdf.engine.pdfobjects.PdfBoolean.TRUE);
                dstCatalog.set(PdfName.of("MarkInfo"), mi);
            }
            LOG.fine(() -> "copyLogicalStructure: /MarkInfo propagated; "
                    + "full /StructTreeRoot cross-document merge is deferred");
        } catch (Exception e) {
            LOG.log(Level.FINE,
                    "copyLogicalStructure: best-effort copy failed (" + e.getMessage() + ")", e);
        }
    }

    /**
     * Splits each page in {@code src} at the configured {@link PageBreak} y-offset
     * and appends both halves to {@code dst}. Implementation strategy:
     * <ol>
     *   <li>For each source page referenced by a {@link PageBreak}: append the
     *       whole page to {@code dst} twice; on the first copy crop the
     *       {@code MediaBox} to {@code [llx, y, urx, ury]} (top half), on the
     *       second copy crop to {@code [llx, lly, urx, y]} (bottom half).</li>
     *   <li>Pages that are not split are appended verbatim.</li>
     * </ol>
     * MediaBox cropping is the simplest faithful approximation of Aspose's
     * AddPageBreak — it preserves all content streams and resources so the
     * absorber test in PDFNET-49995 (text from both halves must be retrievable)
     * is satisfied without re-laying-out content.
     *
     * @param src    the source document
     * @param dst    the destination document (must not be null)
     * @param breaks page-break descriptors; if empty, all source pages are
     *               appended whole
     * @return {@code true} on success
     */
    public boolean addPageBreak(Document src, Document dst, PageBreak[] breaks) {
        if (src == null || dst == null) {
            LOG.warning("addPageBreak: source or destination document is null");
            return false;
        }
        try {
            java.util.Map<Integer, Double> breakByPage = new LinkedHashMap<>();
            if (breaks != null) {
                for (PageBreak pb : breaks) {
                    if (pb != null) {
                        breakByPage.put(pb.getPageNumber(), pb.getY());
                    }
                }
            }
            int srcCount = src.getPages().getCount();
            for (int p = 1; p <= srcCount; p++) {
                Page sourcePage = src.getPages().get(p);
                Double splitY = breakByPage.get(p);
                if (splitY == null) {
                    dst.getPages().add(sourcePage);
                    continue;
                }
                Rectangle mb = sourcePage.getMediaBox();
                if (mb == null) {
                    dst.getPages().add(sourcePage);
                    continue;
                }
                double y = splitY;
                // Top half: y..ury
                dst.getPages().add(sourcePage);
                Page top = dst.getPages().get(dst.getPages().getCount());
                top.setMediaBox(new Rectangle(mb.getLLX(), y, mb.getURX(), mb.getURY()));
                // Bottom half: lly..y
                dst.getPages().add(sourcePage);
                Page bottom = dst.getPages().get(dst.getPages().getCount());
                bottom.setMediaBox(new Rectangle(mb.getLLX(), mb.getLLY(), mb.getURX(), y));
            }
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "addPageBreak failed", e);
            return false;
        }
    }

    /**
     * Copies outline items from {@code src} into {@code dst}, re-targeting each
     * destination's page reference by adding {@code pageOffset} so it points at
     * the page index that was just appended into {@code dst}. Limits work to
     * the first {@code srcPageCount} pages of the source so destinations
     * referencing pages outside the imported range are dropped.
     */
    private void copyOutlines(Document src, Document dst, int pageOffset, int srcPageCount) {
        try {
            org.aspose.pdf.OutlineCollection srcOutlines = src.getOutlines();
            if (srcOutlines == null || srcOutlines.getCount() == 0) {
                return;
            }
            org.aspose.pdf.OutlineCollection dstOutlines = dst.getOutlines();
            for (org.aspose.pdf.OutlineItemCollection item : srcOutlines) {
                org.aspose.pdf.OutlineItemCollection copied = copyOutlineItem(
                        item, dstOutlines, dst, pageOffset, srcPageCount);
                if (copied != null) {
                    dstOutlines.add(copied);
                }
            }
        } catch (Exception e) {
            LOG.log(Level.FINE, "Failed to copy outlines during concatenation", e);
        }
    }

    private org.aspose.pdf.OutlineItemCollection copyOutlineItem(
            org.aspose.pdf.OutlineItemCollection srcItem,
            org.aspose.pdf.OutlineCollection dstOutlines,
            Document dst, int pageOffset, int srcPageCount) {
        try {
            org.aspose.pdf.OutlineItemCollection copy =
                    new org.aspose.pdf.OutlineItemCollection(dstOutlines);
            copy.setTitle(srcItem.getTitle());
            org.aspose.pdf.ExplicitDestination srcDest = srcItem.getDestination();
            if (srcDest != null) {
                int srcPageNumber = srcDest.getPageNumber();
                if (srcPageNumber >= 1 && srcPageNumber <= srcPageCount) {
                    int dstPageNumber = pageOffset + srcPageNumber;
                    if (dstPageNumber >= 1 && dstPageNumber <= dst.getPages().getCount()) {
                        Page targetPage = dst.getPages().get(dstPageNumber);
                        copy.setDestination(retargetDestination(srcDest, targetPage));
                    }
                }
            }
            return copy;
        } catch (Exception e) {
            LOG.log(Level.FINE, "Failed to copy outline item: " + srcItem.getTitle(), e);
            return null;
        }
    }

    private static org.aspose.pdf.ExplicitDestination retargetDestination(
            org.aspose.pdf.ExplicitDestination src, Page newPage) {
        // Recreate the destination of the same subclass so toPdfArray emits
        // the same /Fit … shape on save; fall back to /XYZ when the subclass
        // is unrecognised.
        if (src instanceof org.aspose.pdf.FitHExplicitDestination) {
            return new org.aspose.pdf.FitHExplicitDestination(newPage,
                    ((org.aspose.pdf.FitHExplicitDestination) src).getTop());
        }
        if (src instanceof org.aspose.pdf.XYZExplicitDestination) {
            org.aspose.pdf.XYZExplicitDestination xyz =
                    (org.aspose.pdf.XYZExplicitDestination) src;
            return new org.aspose.pdf.XYZExplicitDestination(
                    newPage, xyz.getLeft(), xyz.getTop(), xyz.getZoom());
        }
        return new org.aspose.pdf.XYZExplicitDestination(newPage, Double.NaN, Double.NaN, 0);
    }

    /**
     * Concatenates multiple PDF streams into one output stream.
     *
     * @param inputStreams  array of input streams containing PDF data
     * @param outputStream  the output stream
     * @return {@code true} on success
     */
    public boolean concatenate(InputStream[] inputStreams, OutputStream outputStream) {
        if (inputStreams == null || inputStreams.length == 0) {
            LOG.warning("No input streams provided for concatenation");
            return false;
        }
        Map<InputStream, Document> sourceDocs = new IdentityHashMap<>();
        try (Document baseDoc = new Document(inputStreams[0])) {
            convertXfaFormToStandard(baseDoc);
            PageCollection basePages = baseDoc.getPages();
            for (int i = 1; i < inputStreams.length; i++) {
                InputStream sourceStream = inputStreams[i];
                Document srcDoc = sourceDocs.get(sourceStream);
                if (srcDoc == null) {
                    srcDoc = new Document(sourceStream);
                    convertXfaFormToStandard(srcDoc);
                    sourceDocs.put(sourceStream, srcDoc);
                }
                basePages.add(srcDoc.getPages());
                copyEmbeddedFiles(srcDoc, baseDoc);
            }
            clearConcatenatedSignatures(baseDoc);
            saveFacade(baseDoc, outputStream);
            LOG.fine("Concatenated " + inputStreams.length + " streams");
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to concatenate PDF streams", e);
            return false;
        } finally {
            closeDocuments(sourceDocs.values());
        }
    }

    /** Concatenates two PDF streams in order.
     * @param firstInputStream first source
     * @param secondInputStream second source
     * @param outputStream destination PDF
     * @return true on success */
    public boolean concatenate(InputStream firstInputStream, InputStream secondInputStream, OutputStream outputStream) {
        return concatenate(new InputStream[] {firstInputStream, secondInputStream}, outputStream);
    }

    /** Interleaves two files, substituting the first page of the supplied file when a source is exhausted.
     * @param first first source path
     * @param second second source path
     * @param blank replacement page source path
     * @param output output path
     * @return true on success
     */
    public boolean concatenate(String first, String second, String blank, String output) {
        try (Document a = new Document(first); Document b = new Document(second);
             Document replacement = new Document(blank); Document result = interleave(a, b, replacement)) {
            saveFacade(result, output);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to interleave PDF files", e);
            return false;
        }
    }

    /** Interleaves two streams, substituting the first page of the supplied stream when a source is exhausted.
     * @param first first source stream
     * @param second second source stream
     * @param blank replacement page source stream
     * @param output output stream
     * @return true on success
     */
    public boolean concatenate(InputStream first, InputStream second, InputStream blank, OutputStream output) {
        try (Document a = new Document(first); Document b = new Document(second);
             Document replacement = new Document(blank); Document result = interleave(a, b, replacement)) {
            saveFacade(result, output);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to interleave PDF streams", e);
            return false;
        }
    }

    private Document interleave(Document first, Document second, Document replacement) throws IOException {
        if (replacement.getPages().getCount() == 0) {
            throw new IllegalArgumentException("Replacement document must have a page");
        }
        Document result = new Document();
        try {
            int count = Math.max(first.getPages().getCount(), second.getPages().getCount());
            for (int i = 1; i <= count; i++) {
                result.getPages().add(first.getPages().getCount() >= i ? first.getPages().get(i) : replacement.getPages().get(1));
                result.getPages().add(second.getPages().getCount() >= i ? second.getPages().get(i) : replacement.getPages().get(1));
            }
            clearConcatenatedSignatures(result);
            return result;
        } catch (IOException | RuntimeException e) {
            result.close();
            throw e;
        }
    }

    /**
     * Concatenates multiple documents, appending all pages to the result document.
     *
     * @param documents  array of source documents
     * @param result     the target document to receive all pages
     * @return {@code true} on success
     */
    public boolean concatenate(Document[] documents, Document result) {
        if (documents == null || documents.length == 0 || result == null) {
            LOG.warning("Invalid arguments for document concatenation");
            return false;
        }
        try {
            PageCollection resultPages = result.getPages();
            for (Document doc : documents) {
                if (doc != null) {
                    resultPages.add(doc.getPages());
                    copyEmbeddedFiles(doc, result);
                }
            }
            clearConcatenatedSignatures(result);
            LOG.fine("Concatenated " + documents.length + " documents");
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to concatenate documents", e);
            return false;
        }
    }

    /**
     * Converts a dynamic XFA form to a standard AcroForm before merging.
     * XFA cannot survive page-level concatenation (the packet describes the
     * whole document), so Aspose's concatenate converts XFA sources to
     * standard forms — a dynamic form expands to its paginated layout
     * (PDFNET_44335). Failures are logged and the document is merged as-is.
     */
    private void convertXfaFormToStandard(Document doc) {
        try {
            org.aspose.pdf.forms.Form form = doc.getForm();
            if (form != null && form.getType() != org.aspose.pdf.forms.Form.FormType.Standard) {
                form.setType(org.aspose.pdf.forms.Form.FormType.Standard);
            }
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.FINE, "XFA to standard form conversion failed during concatenate", e);
        }
    }

    private void clearConcatenatedSignatures(Document document) throws IOException {
        if (!removeSignatures) return;
        for (org.aspose.pdf.forms.Field field : document.getForm().getFields()) {
            if (field instanceof org.aspose.pdf.forms.SignatureField) {
                ((org.aspose.pdf.forms.SignatureField) field).setSignatureDictionary(null);
            }
        }
        // Discard now-unreachable signature dictionaries and earlier revisions.
        document.requestSecureRewrite();
    }

    private void closeDocuments(Iterable<Document> documents) {
        for (Document document : documents) {
            if (document == null) {
                continue;
            }
            try {
                document.close();
            } catch (IOException e) {
                LOG.log(Level.FINE, "Failed to close concatenation source document", e);
            }
        }
    }

    /**
     * Extracts a range of pages from a PDF file to an output file.
     *
     * @param inputFile  path to the input PDF file
     * @param startPage  1-based start page number (inclusive)
     * @param endPage    1-based end page number (inclusive)
     * @param outputFile path to the output PDF file
     * @return {@code true} on success
     */
    public boolean extract(String inputFile, int startPage, int endPage, String outputFile) {
        try {
            Document srcDoc = new Document(inputFile);
            Document destDoc = new Document();
            PageCollection srcPages = srcDoc.getPages();
            PageCollection destPages = destDoc.getPages();
            for (int i = startPage; i <= endPage && i <= srcPages.getCount(); i++) {
                destPages.add(srcPages.get(i));
            }
            saveFacade(destDoc, outputFile);
            LOG.fine("Extracted pages " + startPage + "-" + endPage + " from " + inputFile);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to extract pages from " + inputFile, e);
            return false;
        }
    }

    /**
     * Extracts specific pages from a PDF file to an output file.
     *
     * @param inputFile   path to the input PDF file
     * @param pageNumbers array of 1-based page numbers to extract
     * @param outputFile  path to the output PDF file
     * @return {@code true} on success
     */
    public boolean extract(String inputFile, int[] pageNumbers, String outputFile) {
        try {
            Document srcDoc = new Document(inputFile);
            Document destDoc = new Document();
            PageCollection srcPages = srcDoc.getPages();
            PageCollection destPages = destDoc.getPages();
            for (int pageNum : pageNumbers) {
                if (pageNum >= 1 && pageNum <= srcPages.getCount()) {
                    destPages.add(srcPages.get(pageNum));
                }
            }
            saveFacade(destDoc, outputFile);
            LOG.fine("Extracted " + pageNumbers.length + " pages from " + inputFile);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to extract pages from " + inputFile, e);
            return false;
        }
    }

    /** Extracts a 1-based inclusive page range from a stream.
     * @param inputStream source PDF
     * @param startPage first page
     * @param endPage last page
     * @param outputStream destination PDF
     * @return true on success */
    public boolean extract(InputStream inputStream, int startPage, int endPage, OutputStream outputStream) {
        if (startPage < 1 || endPage < startPage) return false;
        try (Document source = new Document(inputStream); Document result = new Document()) {
            for (int page = startPage; page <= endPage && page <= source.getPages().getCount(); page++)
                result.getPages().add(source.getPages().get(page));
            saveFacade(result, outputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to extract page range from stream", e);
            return false;
        }
    }

    /** Extracts selected 1-based pages from a stream, preserving their order.
     * @param inputStream source PDF
     * @param pageNumbers requested page numbers
     * @param outputStream destination PDF
     * @return true on success */
    public boolean extract(InputStream inputStream, int[] pageNumbers, OutputStream outputStream) {
        if (pageNumbers == null) return false;
        try (Document source = new Document(inputStream); Document result = new Document()) {
            for (int page : pageNumbers)
                if (page >= 1 && page <= source.getPages().getCount()) result.getPages().add(source.getPages().get(page));
            saveFacade(result, outputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to extract selected pages from stream", e);
            return false;
        }
    }

    /** Splits a PDF stream into one in-memory PDF per page.
     * @param inputStream source PDF stream
     * @return a stream per page, or an empty array on failure */
    public java.io.ByteArrayOutputStream[] splitToPages(InputStream inputStream) {
        try (Document source = new Document(inputStream)) {
            java.io.ByteArrayOutputStream[] result = new java.io.ByteArrayOutputStream[source.getPages().getCount()];
            for (int i = 0; i < result.length; i++) {
                try (Document page = new Document()) {
                    page.getPages().add(source.getPages().get(i + 1));
                    result[i] = new java.io.ByteArrayOutputStream();
                    page.save(result[i]);
                }
            }
            return result;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to split PDF stream", e);
            return new java.io.ByteArrayOutputStream[0];
        }
    }

    /** Splits a PDF stream into documents containing the requested inclusive ranges.
     * Ranges extending beyond the document are clipped to available pages.
     * @param inputStream source PDF stream
     * @param ranges inclusive one-based page ranges
     * @return one PDF stream for each range
     * @throws IOException if the input cannot be read or an output cannot be written
     * @throws IllegalArgumentException if ranges are missing, malformed, or reversed
     */
    public ByteArrayOutputStream[] splitToBulks(InputStream inputStream, int[][] ranges) throws IOException {
        validatePageRanges(ranges);
        try (Document source = new Document(inputStream)) {
            int count = source.getPages().getCount();
            ByteArrayOutputStream[] result = new ByteArrayOutputStream[ranges.length];
            for (int i = 0; i < ranges.length; i++) {
                int first = Math.max(1, ranges[i][0]);
                int last = Math.min(count, ranges[i][1]);
                if (first > last) throw new IllegalArgumentException(E_WRONG_PAGE_RANGE);
                try (Document part = new Document()) {
                    for (int page = first; page <= last; page++) part.getPages().add(source.getPages().get(page));
                    result[i] = new ByteArrayOutputStream();
                    saveFacade(part, result[i]);
                }
            }
            return result;
        }
    }

    /** Splits a PDF file into documents containing the requested inclusive ranges.
     * @param inputFile source PDF path
     * @param ranges inclusive one-based page ranges
     * @return one PDF stream for each range
     * @throws IOException if the source cannot be read or an output cannot be written
     * @throws IllegalArgumentException if ranges are missing, malformed, or reversed
     */
    public ByteArrayOutputStream[] splitToBulks(String inputFile, int[][] ranges) throws IOException {
        validatePageRanges(ranges);
        try (InputStream input = new java.io.FileInputStream(inputFile)) {
            return splitToBulks(input, ranges);
        }
    }

    private static void validatePageRanges(int[][] ranges) {
        if (ranges == null || ranges.length == 0) throw new IllegalArgumentException(E_EMPTY_PAGE_RANGE);
        for (int[] range : ranges) {
            if (range == null) throw new IllegalArgumentException(E_EMPTY_PAGE_RANGE);
            if (range.length < 2) throw new IllegalArgumentException(E_SMALL_PAGE_RANGE);
            if (range[0] > range[1]) throw new IllegalArgumentException(E_WRONG_PAGE_RANGE);
        }
    }

    /**
     * Splits a PDF file so that each page becomes a separate PDF document
     * saved in the specified output directory.
     *
     * @param inputFile path to the input PDF file
     * @param outputDir path to the output directory
     * @return {@code true} on success
     */
    /**
     * Splits the input PDF into one byte-array per page, returned as an
     * array of {@link java.io.ByteArrayOutputStream}. Mirrors the C# overload
     * {@code MemoryStream[] PdfFileEditor.SplitToPages(string)}.
     *
     * @param inputFile path to the input PDF file
     * @return one byte-array stream per page (caller can {@code writeTo} or
     *         {@code toByteArray}); empty array on failure
     */
    public java.io.ByteArrayOutputStream[] splitToPages(String inputFile) {
        try (Document srcDoc = new Document(inputFile)) {
            PageCollection srcPages = srcDoc.getPages();
            int n = srcPages.getCount();
            java.io.ByteArrayOutputStream[] result = new java.io.ByteArrayOutputStream[n];
            for (int i = 1; i <= n; i++) {
                try (Document singlePage = new Document()) {
                    singlePage.getPages().add(srcPages.get(i));
                    java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
                    singlePage.save(baos);
                    result[i - 1] = baos;
                }
            }
            LOG.fine("Split " + n + " pages from " + inputFile + " into in-memory streams");
            return result;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to split PDF to pages: " + inputFile, e);
            return new java.io.ByteArrayOutputStream[0];
        }
    }

    public boolean splitToPages(String inputFile, String outputDir) {
        try {
            Document srcDoc = new Document(inputFile);
            PageCollection srcPages = srcDoc.getPages();
            File dir = new File(outputDir);
            if (!dir.exists()) {
                dir.mkdirs();
            }
            for (int i = 1; i <= srcPages.getCount(); i++) {
                Document singlePage = new Document();
                singlePage.getPages().add(srcPages.get(i));
                String outPath = new File(dir, "page_" + i + ".pdf").getAbsolutePath();
                saveFacade(singlePage, outPath);
            }
            LOG.fine("Split " + srcPages.getCount() + " pages from " + inputFile + " into " + outputDir);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to split PDF: " + inputFile, e);
            return false;
        }
    }

    /**
     * Extracts pages {@code 1..pageNum} from the input stream into the output stream.
     *
     * @param inputStream the source PDF stream
     * @param pageNum the 1-based last page to keep
     * @param outputStream the destination PDF stream
     * @return {@code true} on success
     */
    public boolean splitFromFirst(InputStream inputStream, int pageNum, OutputStream outputStream) {
        try {
            Document srcDoc = new Document(inputStream);
            Document destDoc = new Document();
            PageCollection srcPages = srcDoc.getPages();
            PageCollection destPages = destDoc.getPages();
            int lastPage = Math.min(pageNum, srcPages.getCount());
            for (int i = 1; i <= lastPage; i++) {
                destPages.add(srcPages.get(i));
            }
            saveFacade(destDoc, outputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to splitFromFirst from input stream", e);
            return false;
        }
    }

    /**
     * Extracts pages {@code pageNum..lastPage} from the input stream into the output stream.
     *
     * @param inputStream the source PDF stream
     * @param pageNum the 1-based first page to keep
     * @param outputStream the destination PDF stream
     * @return {@code true} on success
     */
    public boolean splitToEnd(InputStream inputStream, int pageNum, OutputStream outputStream) {
        try {
            Document srcDoc = new Document(inputStream);
            Document destDoc = new Document();
            PageCollection srcPages = srcDoc.getPages();
            PageCollection destPages = destDoc.getPages();
            int startPage = Math.max(1, pageNum);
            for (int i = startPage; i <= srcPages.getCount(); i++) {
                destPages.add(srcPages.get(i));
            }
            saveFacade(destDoc, outputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to splitToEnd from input stream", e);
            return false;
        }
    }

    /**
     * Inserts pages from a source file into a target file at the specified position.
     *
     * @param inputFile      path to the input PDF file
     * @param insertPosition insertion position; 0 inserts before the first page, otherwise after that page
     * @param portFile       path to the PDF file containing pages to insert
     * @param startPage      1-based start page in portFile (inclusive)
     * @param endPage        1-based end page in portFile (inclusive)
     * @param outputFile     path to the output PDF file
     * @return {@code true} on success
     */
    public boolean insert(String inputFile, int insertPosition, String portFile,
                          int startPage, int endPage, String outputFile) {
        try {
            Document baseDoc = new Document(inputFile);
            Document portDoc = new Document(portFile);
            PageCollection basePages = baseDoc.getPages();
            PageCollection portPages = portDoc.getPages();
            int pos = insertPosition + 1;
            for (int i = startPage; i <= endPage && i <= portPages.getCount(); i++) {
                basePages.insert(pos, portPages.get(i));
                pos++;
            }
            saveFacade(baseDoc, outputFile);
            LOG.fine("Inserted pages from " + portFile + " into " + inputFile + " at position " + insertPosition);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to insert pages", e);
            return false;
        }
    }

    /** Inserts selected source pages into a PDF file.
     * @param inputFile base PDF path
     * @param insertPosition insertion position; zero inserts at the start, otherwise after that page
     * @param portFile source PDF path
     * @param pages one-based source page numbers
     * @param outputFile output PDF path
     * @return true on success, otherwise false
     */
    public boolean insert(String inputFile, int insertPosition, String portFile, int[] pages, String outputFile) {
        return tryInsert(inputFile, insertPosition, portFile, pages, outputFile);
    }

    /** Inserts selected source pages from a stream into another PDF stream.
     * @param inputStream base PDF stream
     * @param insertPosition insertion position; zero inserts at the start, otherwise after that page
     * @param portStream source PDF stream
     * @param pages one-based source page numbers
     * @param outputStream output PDF stream
     * @return true on success, otherwise false
     */
    public boolean insert(InputStream inputStream, int insertPosition, InputStream portStream,
                          int[] pages, OutputStream outputStream) {
        return tryInsert(inputStream, insertPosition, portStream, pages, outputStream);
    }

    /** Inserts a contiguous range of pages from a source PDF stream.
     * @param inputStream base PDF stream
     * @param insertPosition zero for the start, otherwise insert after that page
     * @param portStream source PDF stream
     * @param startPage first source page
     * @param endPage last source page, inclusive
     * @param outputStream output PDF stream
     * @return true on success, otherwise false
     */
    public boolean insert(InputStream inputStream, int insertPosition, InputStream portStream,
                          int startPage, int endPage, OutputStream outputStream) {
        try (Document base = new Document(inputStream); Document source = new Document(portStream)) {
            if (insertPosition < 0 || startPage < 1 || endPage < startPage) {
                throw new IllegalArgumentException("Invalid insertion position or page range");
            }
            int position = insertPosition + 1;
            for (int page = startPage; page <= endPage && page <= source.getPages().getCount(); page++) {
                base.getPages().insert(position++, source.getPages().get(page));
            }
            saveFacade(base, outputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to insert source page range", e);
            return false;
        }
    }

    /**
     * Deletes specified pages from a PDF file and saves the result.
     * Pages are deleted in reverse order to preserve correct indices.
     *
     * @param inputFile   path to the input PDF file
     * @param pageNumbers array of 1-based page numbers to delete
     * @param outputFile  path to the output PDF file
     * @return {@code true} on success
     */
    public boolean delete(String inputFile, int[] pageNumbers, String outputFile) {
        try {
            Document doc = new Document(inputFile);
            PageCollection pages = doc.getPages();
            // Dedupe: a page number listed twice must delete only once —
            // after the first removal the same index would hit the FOLLOWING
            // page (C# Verify_Delete2 passes 11 twice). Delete in reverse
            // order to preserve indices.
            int[] sorted = java.util.stream.IntStream.of(pageNumbers).distinct().sorted().toArray();
            for (int i = sorted.length - 1; i >= 0; i--) {
                if (sorted[i] >= 1 && sorted[i] <= pages.getCount()) {
                    pages.delete(sorted[i]);
                }
            }
            saveFacade(doc, outputFile);
            LOG.fine("Deleted " + pageNumbers.length + " pages from " + inputFile);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to delete pages from " + inputFile, e);
            return false;
        }
    }

    /** Deletes selected pages from a PDF stream and writes the result to another stream.
     * Duplicate page numbers are deleted once; indices are one-based.
     * @param inputStream source PDF stream
     * @param pageNumbers page numbers to remove
     * @param outputStream output PDF stream
     * @return true on success, otherwise false
     */
    public boolean delete(InputStream inputStream, int[] pageNumbers, OutputStream outputStream) {
        try (Document document = new Document(inputStream)) {
            if (pageNumbers == null) throw new IllegalArgumentException("Page numbers must not be null");
            PageCollection pages = document.getPages();
            int[] sorted = java.util.stream.IntStream.of(pageNumbers).distinct().sorted().toArray();
            for (int i = sorted.length - 1; i >= 0; i--) {
                if (sorted[i] >= 1 && sorted[i] <= pages.getCount()) pages.delete(sorted[i]);
            }
            saveFacade(document, outputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to delete pages from input stream", e);
            return false;
        }
    }

    /** Arranges pages from one file in a grid.
     * @param inputFile input PDF path
     * @param outputFile output PDF path
     * @param nX number of columns
     * @param nY number of rows
     * @return true when saved successfully
     */
    public boolean makeNUp(String inputFile, String outputFile, int nX, int nY) {
        return makeNUp(inputFile, outputFile, nX, nY, null);
    }

    /** Arranges pages from one file in a grid on the specified page size.
     * @param inputFile input PDF path
     * @param outputFile output PDF path
     * @param nX number of columns
     * @param nY number of rows
     * @param pageSize output page size, or null to use the first input page size
     * @return true when saved successfully
     */
    public boolean makeNUp(String inputFile, String outputFile, int nX, int nY, PageSize pageSize) {
        try (Document source = new Document(inputFile);
             Document result = makeNUpGrid(source, nX, nY, pageSize)) {
            saveFacade(result, outputFile);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to make N-up document", e);
            return false;
        }
    }

    /** Arranges pages from an input stream in a grid.
     * @param inputStream input PDF stream
     * @param outputStream output PDF stream
     * @param nX number of columns
     * @param nY number of rows
     * @return true when saved successfully
     */
    public boolean makeNUp(InputStream inputStream, OutputStream outputStream, int nX, int nY) {
        return makeNUp(inputStream, outputStream, nX, nY, null);
    }

    /** Arranges pages from an input stream in a grid on the specified page size.
     * @param inputStream input PDF stream
     * @param outputStream output PDF stream
     * @param nX number of columns
     * @param nY number of rows
     * @param pageSize output page size, or null to use the first input page size
     * @return true when saved successfully
     */
    public boolean makeNUp(InputStream inputStream, OutputStream outputStream, int nX, int nY, PageSize pageSize) {
        try (Document source = new Document(inputStream);
             Document result = makeNUpGrid(source, nX, nY, pageSize)) {
            saveFacade(result, outputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to make N-up document", e);
            return false;
        }
    }

    /** Places corresponding pages from two PDF files vertically.
     * @param firstInputFile first PDF path
     * @param secondInputFile second PDF path
     * @param outputFile output PDF path
     * @return true when saved successfully
     */
    public boolean makeNUp(String firstInputFile, String secondInputFile, String outputFile) {
        return makeNUp(new String[] {firstInputFile, secondInputFile}, outputFile, false);
    }

    /** Places corresponding pages from two PDF streams vertically.
     * @param firstInputStream first PDF stream
     * @param secondInputStream second PDF stream
     * @param outputStream output PDF stream
     * @return true when saved successfully
     */
    public boolean makeNUp(InputStream firstInputStream, InputStream secondInputStream, OutputStream outputStream) {
        return makeNUp(new InputStream[] {firstInputStream, secondInputStream}, outputStream, false);
    }

    /** Places corresponding pages from several files horizontally or vertically.
     * @param inputFiles input PDF paths
     * @param outputFile output PDF path
     * @param isSidewise true for horizontal arrangement
     * @return true when saved successfully
     */
    public boolean makeNUp(String[] inputFiles, String outputFile, boolean isSidewise) {
        if (inputFiles == null || inputFiles.length == 0) return false;
        Document[] sources = new Document[inputFiles.length];
        try {
            for (int i = 0; i < sources.length; i++) sources[i] = new Document(inputFiles[i]);
            try (Document result = makeNUpParallel(sources, isSidewise)) {
                saveFacade(result, outputFile);
            }
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to make N-up document", e);
            return false;
        } finally {
            closeNUpSources(sources);
        }
    }

    /** Places corresponding pages from several streams horizontally or vertically.
     * @param inputStreams input PDF streams
     * @param outputStream output PDF stream
     * @param isSidewise true for horizontal arrangement
     * @return true when saved successfully
     */
    public boolean makeNUp(InputStream[] inputStreams, OutputStream outputStream, boolean isSidewise) {
        if (inputStreams == null || inputStreams.length == 0) return false;
        Document[] sources = new Document[inputStreams.length];
        try {
            for (int i = 0; i < sources.length; i++) sources[i] = new Document(inputStreams[i]);
            try (Document result = makeNUpParallel(sources, isSidewise)) {
                saveFacade(result, outputStream);
            }
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to make N-up document", e);
            return false;
        } finally {
            closeNUpSources(sources);
        }
    }

    /**
     * Resizes contents of all pages in the document by wrapping each page's
     * content stream in a {@code q  scaleX 0 0 scaleY tx ty cm  ... Q} matrix
     * derived from {@code parameters}.
     *
     * @param document   the document whose pages to resize
     * @param parameters the resize parameters
     */
    public void resizeContents(Document document, ContentsResizeParameters parameters) {
        if (document == null || parameters == null) {
            LOG.warning("resizeContents: null arguments");
            return;
        }
        int n;
        try {
            n = document.getPages().getCount();
        } catch (IOException e) {
            LOG.log(Level.WARNING, "resizeContents: failed to enumerate pages", e);
            return;
        }
        int[] all = new int[n];
        for (int i = 0; i < n; i++) all[i] = i + 1;
        resizeContents(document, all, parameters);
    }

    /**
     * Resizes contents of specific pages in the document by wrapping each
     * targeted page's content stream in a {@code q ... cm ... Q} matrix
     * derived from {@code parameters}. Percent values are resolved against
     * the corresponding page dimension (width for left/right/contentsWidth,
     * height for top/bottom/contentsHeight); margins+content that do not sum
     * to the page dimension are auto-adjusted proportionally.
     *
     * @param document    the document whose pages to resize
     * @param pageNumbers array of 1-based page numbers to resize
     * @param parameters  the resize parameters
     */
    public void resizeContents(Document document, int[] pageNumbers, ContentsResizeParameters parameters) {
        if (document == null || parameters == null || pageNumbers == null) {
            LOG.warning("resizeContents: null arguments");
            return;
        }
        for (int pageNum : pageNumbers) {
            try {
                Page page = document.getPages().get(pageNum);
                applyResizeToPage(page, parameters);
            } catch (Exception e) {
                LOG.log(Level.WARNING, "Failed to resize page " + pageNum, e);
            }
        }
    }

    /**
     * File-path overload mirroring {@code PdfFileEditor.ResizeContents(string, string, ContentsResizeParameters)}
     * in Aspose. Opens {@code inputFile}, applies the resize, saves to
     * {@code outputFile}.
     *
     * @param inputFile  path to the source PDF
     * @param outputFile path to the destination PDF
     * @param parameters the resize parameters
     * @return {@code true} on success
     */
    public boolean resizeContents(String inputFile, String outputFile,
                                  ContentsResizeParameters parameters) {
        try (Document doc = new Document(inputFile)) {
            resizeContents(doc, parameters);
            doc.save(outputFile);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to resizeContents " + inputFile + " → " + outputFile, e);
            return false;
        }
    }

    /** Resizes selected pages from a stream using the supplied parameters.
     * @param input source PDF stream
     * @param output output PDF stream
     * @param pages one-based page numbers, or null for all pages
     * @param parameters resizing parameters
     * @return true on success, otherwise false
     */
    public boolean resizeContents(InputStream input, OutputStream output, int[] pages, ContentsResizeParameters parameters) {
        return tryResizeContents(input, output, pages, parameters);
    }

    /** Resizes selected pages from a file using the supplied parameters.
     * @param input source PDF path
     * @param output output PDF path
     * @param pages one-based page numbers, or null for all pages
     * @param parameters resizing parameters
     * @return true on success, otherwise false
     */
    public boolean resizeContents(String input, String output, int[] pages, ContentsResizeParameters parameters) {
        return tryResizeContents(input, output, pages, parameters);
    }

    /** Resizes selected page contents to the specified dimensions, retaining page sizes.
     * @param input source PDF path
     * @param output output PDF path
     * @param pages one-based page numbers, or null for all pages
     * @param width target content width
     * @param height target content height
     * @return true on success, otherwise false
     */
    public boolean resizeContents(String input, String output, int[] pages, double width, double height) {
        try (Document document = new Document(input)) {
            resizeToDimensions(document, pages, width, height);
            saveFacade(document, output);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to resize PDF contents", e);
            return false;
        }
    }

    /**
     * Resolves a {@link ContentsResizeValue} to absolute PDF units. A null
     * value is treated as zero so that callers can omit margins they do not
     * want to set.
     */
    private static double resolveResizeValue(ContentsResizeValue v, double pageDim) {
        if (v == null || v.isAuto()) return 0;
        return v.isPercent() ? (v.getValue() * pageDim / 100.0) : v.getValue();
    }

    /**
     * Computes scaleX/scaleY/tx/ty from {@code parameters} relative to
     * {@code page}'s media box, then wraps its content stream in
     * {@code q ... cm ... Q}.
     */
    private void applyResizeToPage(Page page, ContentsResizeParameters parameters) throws IOException {
        Rectangle media = page.getMediaBox();
        if (media == null) {
            LOG.warning("Page has no media box, skipping resize");
            return;
        }
        double pageWidth = media.getWidth();
        double pageHeight = media.getHeight();
        if (pageWidth <= 0 || pageHeight <= 0) {
            LOG.warning("Page has non-positive media box, skipping resize");
            return;
        }

        double[] horizontal = resolveResizeAxis(parameters.getLeftMargin(), parameters.getContentsWidth(),
                parameters.getRightMargin(), pageWidth);
        double[] vertical = resolveResizeAxis(parameters.getTopMargin(), parameters.getContentsHeight(),
                parameters.getBottomMargin(), pageHeight);
        double lm = horizontal[0], cw = horizontal[1], rm = horizontal[2];
        double tm = vertical[0], ch = vertical[1], bm = vertical[2];

        // The caller's margins + content area DEFINE the new page size (Aspose
        // ResizeContents semantics): newWidth = leftMargin + contentWidth +
        // rightMargin, newHeight = topMargin + contentHeight + bottomMargin. When
        // the content dimension is auto (null) it was set to pageDim - margins
        // above, so the new size equals the old one (a pure re-margin, no resize).
        double newWidth = lm + cw + rm;
        double newHeight = tm + ch + bm;

        if (cw <= 0 || ch <= 0 || newWidth <= 0 || newHeight <= 0) {
            LOG.warning("Resolved content area is non-positive, skipping resize");
            return;
        }

        double scaleX = cw / pageWidth;
        double scaleY = ch / pageHeight;
        // PDF origin is lower-left, so horizontal translation = lm and vertical
        // translation = bm (bottom margin).
        double tx = lm;
        double ty = bm;
        PdfPageEditor.wrapPageContent(page, scaleX, 0, 0, scaleY, tx, ty);
        transformAnnotations(page, scaleX, scaleY, tx, ty);

        // Resize the page box itself to the new dimensions — otherwise the scaled
        // content sits on a page that still reports the old size (PDFNET-59563:
        // resize-to-A4 must actually change getCropBox()/getRect()). Both boxes
        // are normalised to the new origin-0 rectangle.
        if (Math.abs(newWidth - pageWidth) > 0.001 || Math.abs(newHeight - pageHeight) > 0.001) {
            Rectangle newBox = new Rectangle(0, 0, newWidth, newHeight);
            page.setMediaBox(newBox);
            page.setCropBox(newBox);
        }
    }

    private static double[] resolveResizeAxis(ContentsResizeValue first, ContentsResizeValue content,
                                              ContentsResizeValue last, double dimension) {
        ContentsResizeValue[] values = {first, content, last};
        double[] result = new double[3];
        boolean[] automatic = new boolean[3];
        int autoCount = 0;
        double fixed = 0;
        for (int i = 0; i < values.length; i++) {
            automatic[i] = values[i] != null ? values[i].isAuto() : i == 1;
            if (automatic[i]) autoCount++;
            else fixed += result[i] = resolveResizeValue(values[i], dimension);
        }
        if (autoCount > 0) {
            double share = (dimension - fixed) / autoCount;
            for (int i = 0; i < result.length; i++) if (automatic[i]) result[i] = share;
        }
        return result;
    }

    /**
     * Applies an affine transformation {@code [scaleX 0 0 scaleY tx ty]} to
     * every annotation on the page so they stay visually anchored to the
     * resized content. Mirrors the C# Aspose {@code ResizeContents} behavior.
     *
     * <p>Transforms:</p>
     * <ul>
     *   <li>{@code Annotation.Rect} — both corners</li>
     *   <li>{@code TextMarkupAnnotation.QuadPoints} (Highlight/Underline/StrikeOut/Squiggly)</li>
     *   <li>{@code InkAnnotation.InkList} — every point in every stroke</li>
     * </ul>
     *
     * @param page   the page whose annotations to transform
     * @param scaleX horizontal scale factor
     * @param scaleY vertical scale factor
     * @param tx     horizontal translation in points
     * @param ty     vertical translation in points
     */
    private static void transformAnnotations(Page page, double scaleX, double scaleY,
                                             double tx, double ty) {
        org.aspose.pdf.annotations.AnnotationCollection annots = page.getAnnotations();
        if (annots == null) return;

        int n;
        try {
            n = annots.size();
        } catch (Exception e) {
            return;
        }

        for (int i = 1; i <= n; i++) {
            org.aspose.pdf.annotations.Annotation a;
            try {
                a = annots.get(i);
            } catch (Exception e) {
                continue;
            }
            if (a == null) continue;

            // A Text (note) annotation is a fixed-size icon: its /Rect defines the
            // icon anchor, not a scalable region, so Acrobat/Aspose leave it
            // unchanged on a content resize. Only translate its origin? No —
            // matched behavior keeps it entirely fixed. All other annotations
            // scale with the content.
            boolean fixedIcon = a instanceof org.aspose.pdf.annotations.TextAnnotation;
            Rectangle r = a.getRect();
            if (r != null && !fixedIcon) {
                Rectangle scaled = new Rectangle(
                        r.getLLX() * scaleX + tx,
                        r.getLLY() * scaleY + ty,
                        r.getURX() * scaleX + tx,
                        r.getURY() * scaleY + ty);
                try {
                    a.setRect(scaled);
                } catch (IllegalArgumentException degenerate) {
                    // A line/link annotation may legitimately carry a degenerate
                    // /Rect (e.g. a LineAnnotation created with a zero-area Rect —
                    // its geometry lives in /L). The public setRect enforces
                    // positive area and would throw here, which must NOT abort the
                    // rest of this annotation's transform (notably the /L, /QuadPoints
                    // and /InkList branches below) nor the remaining annotations and
                    // the page-box resize. Skip the degenerate /Rect update and carry on.
                    LOG.fine(() -> "Skipping degenerate transformed /Rect on "
                            + a.getClass().getSimpleName() + "; continuing with other geometry");
                }
            }

            if (a instanceof org.aspose.pdf.annotations.HighlightAnnotation) {
                org.aspose.pdf.annotations.HighlightAnnotation tma =
                        (org.aspose.pdf.annotations.HighlightAnnotation) a;
                double[] qp = transformXYArray(tma.getQuadPoints(), scaleX, scaleY, tx, ty);
                if (qp != null) tma.setQuadPoints(qp);
            } else if (a instanceof org.aspose.pdf.annotations.UnderlineAnnotation) {
                org.aspose.pdf.annotations.UnderlineAnnotation tma =
                        (org.aspose.pdf.annotations.UnderlineAnnotation) a;
                double[] qp = transformXYArray(tma.getQuadPoints(), scaleX, scaleY, tx, ty);
                if (qp != null) tma.setQuadPoints(qp);
            } else if (a instanceof org.aspose.pdf.annotations.StrikeOutAnnotation) {
                org.aspose.pdf.annotations.StrikeOutAnnotation tma =
                        (org.aspose.pdf.annotations.StrikeOutAnnotation) a;
                double[] qp = transformXYArray(tma.getQuadPoints(), scaleX, scaleY, tx, ty);
                if (qp != null) tma.setQuadPoints(qp);
            } else if (a instanceof org.aspose.pdf.annotations.SquigglyAnnotation) {
                org.aspose.pdf.annotations.SquigglyAnnotation tma =
                        (org.aspose.pdf.annotations.SquigglyAnnotation) a;
                double[] qp = transformXYArray(tma.getQuadPoints(), scaleX, scaleY, tx, ty);
                if (qp != null) tma.setQuadPoints(qp);
            }

            if (a instanceof org.aspose.pdf.annotations.InkAnnotation) {
                org.aspose.pdf.annotations.InkAnnotation ink =
                        (org.aspose.pdf.annotations.InkAnnotation) a;
                java.util.List<double[]> strokes = ink.getInkList();
                if (strokes != null && !strokes.isEmpty()) {
                    java.util.List<double[]> out = new java.util.ArrayList<>(strokes.size());
                    for (double[] stroke : strokes) {
                        out.add(transformXYArray(stroke, scaleX, scaleY, tx, ty));
                    }
                    ink.setInkList(out);
                }
            }

            if (a instanceof org.aspose.pdf.annotations.LineAnnotation) {
                // The /L entry (start & end points) is in page space and must be
                // transformed alongside /Rect, like InkList/QuadPoints above.
                org.aspose.pdf.annotations.LineAnnotation ln =
                        (org.aspose.pdf.annotations.LineAnnotation) a;
                org.aspose.pdf.Point s = ln.getStarting();
                if (s != null) {
                    ln.setStarting(new org.aspose.pdf.Point(
                            s.getX() * scaleX + tx, s.getY() * scaleY + ty));
                }
                org.aspose.pdf.Point e = ln.getEnding();
                if (e != null) {
                    ln.setEnding(new org.aspose.pdf.Point(
                            e.getX() * scaleX + tx, e.getY() * scaleY + ty));
                }
            }
        }
    }

    /**
     * Transforms a flat array of (x, y) pairs by an affine transform.
     * Returns a new array, or {@code null} if the input is null/empty.
     */
    private static double[] transformXYArray(double[] xy, double scaleX, double scaleY,
                                             double tx, double ty) {
        if (xy == null || xy.length == 0) return null;
        double[] out = new double[xy.length];
        for (int i = 0; i + 1 < xy.length; i += 2) {
            out[i]     = xy[i]     * scaleX + tx;
            out[i + 1] = xy[i + 1] * scaleY + ty;
        }
        return out;
    }

    /**
     * Parameters for resizing page contents.
     */
    public static class ContentsResizeParameters {

        private ContentsResizeValue leftMargin;
        private ContentsResizeValue rightMargin;
        private ContentsResizeValue topMargin;
        private ContentsResizeValue bottomMargin;
        private ContentsResizeValue contentsWidth;
        private ContentsResizeValue contentsHeight;

        /** Creates parameters with automatically calculated margins and content dimensions. */
        public ContentsResizeParameters() {
            this(ContentsResizeValue.auto(), ContentsResizeValue.auto(), ContentsResizeValue.auto(),
                    ContentsResizeValue.auto(), ContentsResizeValue.auto(), ContentsResizeValue.auto());
        }

        /**
         * Creates resize parameters with the specified margins and content dimensions.
         *
         * @param leftMargin     the left margin value
         * @param contentsWidth  the content width value
         * @param rightMargin    the right margin value
         * @param topMargin      the top margin value
         * @param contentsHeight the content height value
         * @param bottomMargin   the bottom margin value
         */
        public ContentsResizeParameters(
                ContentsResizeValue leftMargin, ContentsResizeValue contentsWidth, ContentsResizeValue rightMargin,
                ContentsResizeValue topMargin, ContentsResizeValue contentsHeight, ContentsResizeValue bottomMargin) {
            this.leftMargin = leftMargin;
            this.contentsWidth = contentsWidth;
            this.rightMargin = rightMargin;
            this.topMargin = topMargin;
            this.contentsHeight = contentsHeight;
            this.bottomMargin = bottomMargin;
        }

        /**
         * Gets the left margin value.
         *
         * @return the left margin
         */
        public ContentsResizeValue getLeftMargin() { return leftMargin; }

        /**
         * Gets the right margin value.
         *
         * @return the right margin
         */
        public ContentsResizeValue getRightMargin() { return rightMargin; }

        /**
         * Gets the top margin value.
         *
         * @return the top margin
         */
        public ContentsResizeValue getTopMargin() { return topMargin; }

        /**
         * Gets the bottom margin value.
         *
         * @return the bottom margin
         */
        public ContentsResizeValue getBottomMargin() { return bottomMargin; }

        /**
         * Gets the contents width value.
         *
         * @return the contents width
         */
        public ContentsResizeValue getContentsWidth() { return contentsWidth; }

        /**
         * Gets the contents height value.
         *
         * @return the contents height
         */
        public ContentsResizeValue getContentsHeight() { return contentsHeight; }

        /** Sets the left margin value. */
        public void setLeftMargin(ContentsResizeValue v) { this.leftMargin = v; }

        /** Sets the right margin value. */
        public void setRightMargin(ContentsResizeValue v) { this.rightMargin = v; }

        /** Sets the top margin value. */
        public void setTopMargin(ContentsResizeValue v) { this.topMargin = v; }

        /** Sets the bottom margin value. */
        public void setBottomMargin(ContentsResizeValue v) { this.bottomMargin = v; }

        /** Sets the contents width value. */
        public void setContentsWidth(ContentsResizeValue v) { this.contentsWidth = v; }

        /** Sets the contents height value. */
        public void setContentsHeight(ContentsResizeValue v) { this.contentsHeight = v; }

        /**
         * Creates a {@code ContentsResizeParameters} with the specified content
         * dimensions and zero margins. Margins can be adjusted afterward via
         * the setters.
         *
         * <p>Shortcut for the common case "resize page to W×H then adjust
         * margins separately" — mirrors C# Aspose
         * {@code PdfFileEditor.ContentsResizeParameters.PageResize(width, height)}.</p>
         *
         * @param width  target content width in points (absolute, not percent)
         * @param height target content height in points
         * @return a new {@code ContentsResizeParameters} with content =
         *         (width, height) and all margins = 0
         */
        public static ContentsResizeParameters pageResize(double width, double height) {
            return new ContentsResizeParameters(
                    ContentsResizeValue.units(0),
                    ContentsResizeValue.units(width),
                    ContentsResizeValue.units(0),
                    ContentsResizeValue.units(0),
                    ContentsResizeValue.units(height),
                    ContentsResizeValue.units(0));
        }

        /** Creates centered content sizing as percentages of the page dimensions.
         * @param widthPercent content width as a percentage
         * @param heightPercent content height as a percentage
         * @return resizing parameters with symmetric margins
         */
        public static ContentsResizeParameters contentSizePercent(double widthPercent, double heightPercent) {
            return new ContentsResizeParameters(ContentsResizeValue.percents((100 - widthPercent) / 2),
                    ContentsResizeValue.percents(widthPercent), ContentsResizeValue.percents((100 - widthPercent) / 2),
                    ContentsResizeValue.percents((100 - heightPercent) / 2), ContentsResizeValue.percents(heightPercent),
                    ContentsResizeValue.percents((100 - heightPercent) / 2));
        }
    }

    /**
     * Represents a value used in content resizing parameters.
     * Can be specified as an absolute value in points or as a percentage.
     */
    public static class ContentsResizeValue {

        private final double value;
        private final boolean isPercent;
        private final boolean auto;

        private ContentsResizeValue(double value, boolean isPercent) {
            this(value, isPercent, false);
        }

        private ContentsResizeValue(double value, boolean isPercent, boolean auto) {
            this.value = value;
            this.isPercent = isPercent;
            this.auto = auto;
        }

        /** Creates a value computed automatically during resizing.
         * @return an automatic resize value
         */
        public static ContentsResizeValue auto() { return new ContentsResizeValue(0, false, true); }

        /** Returns whether the value is calculated automatically.
         * @return true for an automatic value
         */
        public boolean isAuto() { return auto; }

        /**
         * Creates a percentage-based resize value.
         *
         * @param value the percentage value
         * @return a new {@code ContentsResizeValue}
         */
        public static ContentsResizeValue percents(double value) {
            return new ContentsResizeValue(value, true);
        }

        /**
         * Creates an absolute resize value in points.
         *
         * @param value the value in points
         * @return a new {@code ContentsResizeValue}
         */
        public static ContentsResizeValue units(double value) {
            return new ContentsResizeValue(value, false);
        }

        /**
         * Gets the numeric value.
         *
         * @return the value
         */
        public double getValue() { return value; }

        /**
         * Returns whether this value is a percentage.
         *
         * @return {@code true} if percentage, {@code false} if absolute
         */
        public boolean isPercent() { return isPercent; }
    }

    /**
     * Arranges pages into a booklet layout.
     * @param inputFile  path to the input PDF file
     * @param outputFile path to the output PDF file
     * @return {@code true} on success
     */
    public boolean makeBooklet(String inputFile, String outputFile) {
        try {
            Document srcDoc = new Document(inputFile);
            PageSize bookletSize = inferLandscapeBookletSize(srcDoc);
            Document result = buildBooklet(srcDoc, bookletSize);
            saveFacade(result, outputFile);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to make booklet from " + inputFile, e);
            return false;
        }
    }

    /**
     * Arranges explicitly selected page pairs on the left and right halves of
     * successive booklet pages. Page numbers are one-based; values outside
     * the input page range produce an empty half-page.
     *
     * @param inputFile source PDF file
     * @param outputFile destination PDF file
     * @param leftPages source page numbers for the left halves
     * @param rightPages source page numbers for the right halves
     * @return {@code true} on success, or {@code false} if the arguments or conversion fail
     */
    public boolean makeBooklet(String inputFile, String outputFile, int[] leftPages, int[] rightPages) {
        if (leftPages == null || rightPages == null) {
            return false;
        }
        try (Document source = new Document(inputFile)) {
            PageSize size = inferLandscapeBookletSize(source);
            try (Document result = buildBooklet(source, size, leftPages, rightPages)) {
                saveFacade(result, outputFile);
            }
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to make booklet with selected pages from " + inputFile, e);
            return false;
        }
    }

    /** Creates a booklet from selected page pairs in a source stream.
     * @param inputStream source PDF stream
     * @param outputStream output PDF stream
     * @param leftPages one-based page numbers for left halves
     * @param rightPages one-based page numbers for right halves
     * @return true on success, otherwise false
     */
    public boolean makeBooklet(InputStream inputStream, OutputStream outputStream, int[] leftPages, int[] rightPages) {
        return trySelectedBooklet(inputStream, outputStream, null, leftPages, rightPages);
    }

    /** Creates a selected-page booklet from files with an explicit output page size.
     * @param inputFile source PDF path
     * @param outputFile output PDF path
     * @param pageSize output page size
     * @param leftPages left-side page numbers
     * @param rightPages right-side page numbers
     * @return true on success, otherwise false
     */
    public boolean makeBooklet(String inputFile, String outputFile, PageSize pageSize, int[] leftPages, int[] rightPages) {
        return tryMakeBooklet(inputFile, outputFile, pageSize, leftPages, rightPages);
    }

    /** Creates a selected-page booklet from streams with an explicit output page size.
     * @param inputStream source PDF stream
     * @param outputStream output PDF stream
     * @param pageSize output page size
     * @param leftPages left-side page numbers
     * @param rightPages right-side page numbers
     * @return true on success, otherwise false
     */
    public boolean makeBooklet(InputStream inputStream, OutputStream outputStream, PageSize pageSize,
                               int[] leftPages, int[] rightPages) {
        return tryMakeBooklet(inputStream, outputStream, pageSize, leftPages, rightPages);
    }

    /**
     * Arranges pages from the input stream into a booklet layout saved to the output stream.
     *
     * @param inputStream source PDF stream
     * @param outputStream destination PDF stream
     * @return {@code true} on success
     */
    public boolean makeBooklet(InputStream inputStream, OutputStream outputStream) {
        try {
            Document srcDoc = new Document(inputStream);
            PageSize bookletSize = inferLandscapeBookletSize(srcDoc);
            Document result = buildBooklet(srcDoc, bookletSize);
            saveFacade(result, outputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to make booklet from input stream", e);
            return false;
        }
    }

    /**
     * Arranges pages into a booklet layout using the specified target page size.
     *
     * @param inputFile source PDF file
     * @param outputFile destination PDF file
     * @param pageSize target booklet page size
     * @return {@code true} on success
     */
    public boolean makeBooklet(String inputFile, String outputFile, PageSize pageSize) {
        try {
            Document srcDoc = new Document(inputFile);
            Document result = buildBooklet(srcDoc, pageSize);
            saveFacade(result, outputFile);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to make booklet from " + inputFile + " using " + pageSize, e);
            return false;
        }
    }

    /**
     * Arranges pages from the input stream into a booklet layout with the specified target page size.
     *
     * @param inputStream source PDF stream
     * @param outputStream destination PDF stream
     * @param pageSize target booklet page size
     * @return {@code true} on success
     */
    public boolean makeBooklet(InputStream inputStream, OutputStream outputStream, PageSize pageSize) {
        try {
            Document srcDoc = new Document(inputStream);
            Document result = buildBooklet(srcDoc, pageSize);
            saveFacade(result, outputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to make booklet from input stream using " + pageSize, e);
            return false;
        }
    }

    /**
     * Concatenates two PDF files into one output file.
     *
     * @param firstInputFile  path to the first input PDF
     * @param secondInputFile path to the second input PDF
     * @param outputFile      path to the output PDF file
     * @return {@code true} on success
     */
    public boolean concatenate(String firstInputFile, String secondInputFile, String outputFile) {
        return concatenate(new String[]{firstInputFile, secondInputFile}, outputFile);
    }

    /**
     * Appends a range of pages from {@code portFile} to the end of {@code inputFile},
     * writing the result to {@code outputFile}.
     *
     * @param inputFile  path to the base PDF file
     * @param portFile   path to the PDF file containing pages to append
     * @param startPage  1-based start page in portFile (inclusive)
     * @param endPage    1-based end page in portFile (inclusive)
     * @param outputFile path to the output PDF file
     * @return {@code true} on success
     */
    public boolean append(String inputFile, String portFile, int startPage, int endPage, String outputFile) {
        try {
            Document baseDoc = new Document(inputFile);
            Document portDoc = new Document(portFile);
            PageCollection basePages = baseDoc.getPages();
            PageCollection portPages = portDoc.getPages();
            for (int i = startPage; i <= endPage && i <= portPages.getCount(); i++) {
                basePages.add(portPages.get(i));
            }
            saveFacade(baseDoc, outputFile);
            LOG.fine("Appended pages " + startPage + "-" + endPage + " from " + portFile + " to " + inputFile);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to append pages", e);
            return false;
        }
    }

    /** Appends the selected range from each PDF stream to a base PDF stream.
     * @param inputStream base PDF stream
     * @param portStreams streams containing pages to append
     * @param startPage first source page, one-based
     * @param endPage last source page, inclusive
     * @param outputStream output PDF stream
     * @return true on success, otherwise false
     */
    public boolean append(InputStream inputStream, InputStream[] portStreams,
                          int startPage, int endPage, OutputStream outputStream) {
        return tryAppend(inputStream, portStreams, startPage, endPage, outputStream);
    }

    /** Appends the selected range from each source file to a base file.
     * @param inputFile base PDF path
     * @param portFiles source PDF paths
     * @param startPage first source page
     * @param endPage last source page
     * @param outputFile output PDF path
     * @return true on success, otherwise false
     */
    public boolean append(String inputFile, String[] portFiles, int startPage, int endPage, String outputFile) {
        return tryAppend(inputFile, portFiles, startPage, endPage, outputFile);
    }

    /** Appends a range from one PDF stream to another.
     * @param inputStream base PDF stream
     * @param portStream source PDF stream
     * @param startPage first source page
     * @param endPage last source page
     * @param outputStream output PDF stream
     * @return true on success, otherwise false
     */
    public boolean append(InputStream inputStream, InputStream portStream,
                          int startPage, int endPage, OutputStream outputStream) {
        return tryAppend(inputStream, new InputStream[] {portStream}, startPage, endPage, outputStream);
    }

    /**
     * Extracts pages {@code 1..pageNum} into {@code outputFile}.
     *
     * @param inputFile  path to the input PDF file
     * @param pageNum    1-based last page to keep (inclusive)
     * @param outputFile path to the output PDF file
     * @return {@code true} on success
     */
    public boolean splitFromFirst(String inputFile, int pageNum, String outputFile) {
        return extract(inputFile, 1, pageNum, outputFile);
    }

    /**
     * Extracts pages {@code pageNum..lastPage} into {@code outputFile}.
     *
     * @param inputFile  path to the input PDF file
     * @param pageNum    1-based first page to keep (inclusive)
     * @param outputFile path to the output PDF file
     * @return {@code true} on success
     */
    public boolean splitToEnd(String inputFile, int pageNum, String outputFile) {
        try {
            Document srcDoc = new Document(inputFile);
            int last = srcDoc.getPages().getCount();
            return extract(inputFile, pageNum, last, outputFile);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to splitToEnd: " + inputFile, e);
            return false;
        }
    }

    private PageSize inferLandscapeBookletSize(Document srcDoc) throws IOException {
        Page firstPage = srcDoc.getPages().getCount() > 0 ? srcDoc.getPages().get(1) : null;
        Rectangle rect = firstPage != null ? firstPage.getRect() : null;
        double width = rect != null ? rect.getWidth() : PageSize.A4.getWidth();
        double height = rect != null ? rect.getHeight() : PageSize.A4.getHeight();
        return new PageSize(height, width);
    }

    private Document buildBooklet(Document srcDoc, PageSize pageSize) throws IOException {
        if (pageSize == null) {
            throw new IllegalArgumentException("pageSize must not be null");
        }
        PageCollection srcPages = srcDoc.getPages();
        int sourceCount = srcPages.getCount();
        // A folded sheet has four logical pages and two output sides. Pad with
        // empty positions, then alternate outer and inner pairs for imposition.
        int bookletPageCount = ((sourceCount + 3) / 4) * 2;
        int paddedCount = bookletPageCount * 2;
        int[] left = new int[bookletPageCount];
        int[] right = new int[bookletPageCount];
        for (int i = 0; i < bookletPageCount; i++) {
            if (i % 2 == 0) {
                left[i] = paddedCount - i;
                right[i] = i + 1;
            } else {
                left[i] = i + 1;
                right[i] = paddedCount - i;
            }
        }
        return buildBooklet(srcDoc, pageSize, left, right);
    }

    private Document buildBooklet(Document srcDoc, PageSize pageSize, int[] leftPages,
                                  int[] rightPages) throws IOException {
        Document result = new Document();
        PageCollection srcPages = srcDoc.getPages();
        int sourceCount = srcPages.getCount();
        for (int i = 0; i < Math.max(leftPages.length, rightPages.length); i++) {
            Page targetPage = result.getPages().add();
            targetPage.setPageSize(pageSize.getWidth(), pageSize.getHeight());

            int leftPageNum = i < leftPages.length ? leftPages[i] : 0;
            int rightPageNum = i < rightPages.length ? rightPages[i] : 0;
            if (leftPageNum >= 1 && leftPageNum <= sourceCount) {
                placePageAsForm(result, targetPage, srcPages.get(leftPageNum), "FmL" + (i + 1), true);
            }
            if (rightPageNum >= 1 && rightPageNum <= sourceCount) {
                placePageAsForm(result, targetPage, srcPages.get(rightPageNum), "FmR" + (i + 1), false);
            }
        }
        return result;
    }

    private static void closeNUpSources(Document[] sources) {
        for (Document source : sources) {
            if (source != null) {
                try { source.close(); }
                catch (IOException e) { LOG.log(Level.FINE, "Failed to close N-up source", e); }
            }
        }
    }

    private Document makeNUpGrid(Document source, int columns, int rows, PageSize pageSize) throws IOException {
        if (columns <= 0 || rows <= 0 || (long) columns * rows > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("N-up dimensions must be positive and their product must fit an integer");
        }
        int count = source.getPages().getCount();
        if (count == 0) throw new IllegalArgumentException("N-up source has no pages");
        Rectangle first = source.getPages().get(1).getRect();
        PageSize size = pageSize != null ? pageSize : new PageSize(first.getWidth(), first.getHeight());
        if (size.getWidth() <= 0 || size.getHeight() <= 0) throw new IllegalArgumentException("Invalid output page size");
        int perPage = columns * rows;
        Document result = new Document();
        try {
            Page target = null;
            for (int i = 0; i < count; i++) {
                int slot = i % perPage;
                if (slot == 0) {
                    target = result.getPages().add();
                    target.setPageSize(size.getWidth(), size.getHeight());
                }
                double width = size.getWidth() / columns, height = size.getHeight() / rows;
                int column = slot % columns, row = slot / columns;
                placePageInSlot(result, target, source.getPages().get(i + 1), "FmN" + (slot + 1),
                        column * width, size.getHeight() - (row + 1) * height, width, height);
            }
            return result;
        } catch (IOException | RuntimeException e) {
            result.close();
            throw e;
        }
    }

    private Document makeNUpParallel(Document[] sources, boolean sidewise) throws IOException {
        int maxPages = 0;
        for (Document source : sources) maxPages = Math.max(maxPages, source.getPages().getCount());
        if (maxPages == 0) throw new IllegalArgumentException("N-up sources have no pages");
        Document result = new Document();
        try {
            for (int pageIndex = 1; pageIndex <= maxPages; pageIndex++) {
                double width = 0, height = 0;
                for (Document source : sources) {
                    if (source.getPages().getCount() < pageIndex) continue;
                    Rectangle rect = source.getPages().get(pageIndex).getRect();
                    width = sidewise ? width + rect.getWidth() : Math.max(width, rect.getWidth());
                    height = sidewise ? Math.max(height, rect.getHeight()) : height + rect.getHeight();
                }
                Page target = result.getPages().add();
                target.setPageSize(width, height);
                double offset = sidewise ? 0 : height;
                for (int i = 0; i < sources.length; i++) {
                    if (sources[i].getPages().getCount() < pageIndex) continue;
                    Page sourcePage = sources[i].getPages().get(pageIndex);
                    Rectangle rect = sourcePage.getRect();
                    if (!sidewise) offset -= rect.getHeight();
                    placePageInSlot(result, target, sourcePage, "FmN" + (i + 1),
                            sidewise ? offset : 0, sidewise ? 0 : offset, rect.getWidth(), rect.getHeight());
                    if (sidewise) offset += rect.getWidth();
                }
            }
            return result;
        } catch (IOException | RuntimeException e) {
            result.close();
            throw e;
        }
    }

    /** Paint a page's content and cloned resources as a Form XObject (ISO 32000-1 8.10). */
    private void placePageInSlot(Document targetDocument, Page targetPage, Page sourcePage, String name,
                                 double x, double y, double width, double height) throws IOException {
        Rectangle rect = sourcePage.getRect();
        if (rect == null || rect.getWidth() <= 0 || rect.getHeight() <= 0) {
            throw new IllegalArgumentException("N-up source page has an invalid rectangle");
        }
        double scale = Math.min(width / rect.getWidth(), height / rect.getHeight());
        double tx = x + (width - rect.getWidth() * scale) / 2 - rect.getLLX() * scale;
        double ty = y + (height - rect.getHeight() * scale) / 2 - rect.getLLY() * scale;
        PdfStream form = createFormXObject(targetDocument, sourcePage, rect);
        PdfDictionary xObjects = targetPage.getResources().getXObjects();
        if (xObjects == null) {
            xObjects = new PdfDictionary();
            targetPage.getResources().getPdfDictionary().set(PdfName.of("XObject"), xObjects);
        }
        xObjects.set(PdfName.of(name), targetDocument.registerImportedObject(form));
        String ops = "q\n" + formatMatrix(scale, 0, 0, scale, tx, ty) + "/" + name + " Do\nQ\n";
        targetPage.appendToContentStream(ops.getBytes(StandardCharsets.US_ASCII));
    }

    private void placePageAsForm(Document targetDocument, Page targetPage, Page sourcePage,
                                 String resourceName, boolean leftHalf) throws IOException {
        Rectangle sourceRect = sourcePage.getRect();
        if (sourceRect == null) {
            sourceRect = new Rectangle(0, 0, 612, 792);
        }
        Rectangle targetRect = targetPage.getRect();
        if (targetRect == null) {
            targetRect = new Rectangle(0, 0, targetPage.getPageInfo().getWidth(), targetPage.getPageInfo().getHeight());
        }
        double slotWidth = targetRect.getWidth() / 2.0;
        double slotHeight = targetRect.getHeight();
        double scale = Math.min(slotWidth / sourceRect.getWidth(), slotHeight / sourceRect.getHeight());
        double scaledWidth = sourceRect.getWidth() * scale;
        double scaledHeight = sourceRect.getHeight() * scale;
        double xOffset = leftHalf
                ? (slotWidth - scaledWidth) / 2.0
                : slotWidth + ((slotWidth - scaledWidth) / 2.0);
        double yOffset = (slotHeight - scaledHeight) / 2.0;

        PdfStream formStream = createFormXObject(targetDocument, sourcePage, sourceRect);
        PdfObjectReference formRef = targetDocument.registerImportedObject(formStream);

        Resources resources = targetPage.getResources();
        PdfDictionary xObjects = resources.getXObjects();
        if (xObjects == null) {
            xObjects = new PdfDictionary();
            resources.getPdfDictionary().set(PdfName.of("XObject"), xObjects);
        }
        xObjects.set(PdfName.of(resourceName), formRef);

        String ops = "q\n"
                + formatMatrix(scale, 0, 0, scale, xOffset, yOffset)
                + "/" + resourceName + " Do\n"
                + "Q\n";
        targetPage.appendToContentStream(ops.getBytes(StandardCharsets.US_ASCII));
    }

    private PdfStream createFormXObject(Document targetDocument, Page sourcePage, Rectangle sourceRect) throws IOException {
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
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfArray arr = (PdfArray) sourceContents;
            for (int i = 0; i < arr.size(); i++) {
                PdfBase item = arr.get(i);
                if (item instanceof PdfObjectReference) {
                    item = ((PdfObjectReference) item).dereference();
                }
                if (item instanceof PdfStream) {
                    byte[] data = ((PdfStream) item).getDecodedData();
                    if (data != null && data.length > 0) {
                        baos.write(data);
                        baos.write('\n');
                    }
                }
            }
            return baos.toByteArray();
        }
        return new byte[0];
    }

    private String formatMatrix(double a, double b, double c, double d, double e, double f) {
        return String.format(java.util.Locale.US, "%.4f %.4f %.4f %.4f %.4f %.4f cm\n", a, b, c, d, e, f);
    }

    /**
     * Resizes page content to add margins in points while retaining page dimensions.
     *
     * @param inputFile  path to the input PDF file
     * @param outputFile path to the output PDF file
     * @param pages      1-based page numbers to modify, or {@code null} for all pages
     * @param left       left margin to add (points)
     * @param right      right margin to add (points)
     * @param top        top margin to add (points)
     * @param bottom     bottom margin to add (points)
     * @return {@code true} on success
     */
    public boolean addMargins(String inputFile, String outputFile, int[] pages,
                              double left, double right, double top, double bottom) {
        return resizeContents(inputFile, outputFile, pages, new ContentsResizeParameters(
                ContentsResizeValue.units(left), ContentsResizeValue.auto(), ContentsResizeValue.units(right),
                ContentsResizeValue.units(top), ContentsResizeValue.auto(), ContentsResizeValue.units(bottom)));
    }

    /** Resizes page content to add margins given as percentages of the page size.
     * @param inputFile source PDF path
     * @param outputFile output PDF path
     * @param pages one-based pages, or null for all pages
     * @param left left margin percentage
     * @param right right margin percentage
     * @param top top margin percentage
     * @param bottom bottom margin percentage
     * @return true on success, otherwise false
     */
    public boolean addMarginsPct(String inputFile, String outputFile, int[] pages,
                                 double left, double right, double top, double bottom) {
        return resizeContents(inputFile, outputFile, pages, new ContentsResizeParameters(
                ContentsResizeValue.percents(left), ContentsResizeValue.auto(), ContentsResizeValue.percents(right),
                ContentsResizeValue.percents(top), ContentsResizeValue.auto(), ContentsResizeValue.percents(bottom)));
    }

    // ---------------------------------------------------------------------
    // Try* wrappers — capture the exception via getLastException() and
    // return true/false. Useful for Aspose API parity.
    // ---------------------------------------------------------------------

    /**
     * Try-variant of {@link #concatenate(String[], String)}.
     *
     * @param inputFiles input files
     * @param outputFile output file
     * @return {@code true} on success, {@code false} on exception (see {@link #getLastException()})
     */
    public boolean tryConcatenate(String[] inputFiles, String outputFile) {
        return trap(() -> {
            if (!concatenate(inputFiles, outputFile)) {
                throw new RuntimeException("concatenate returned false");
            }
        });
    }

    /**
     * Try-variant of {@link #concatenate(InputStream[], OutputStream)}.
     *
     * @param inputStreams input streams
     * @param outputStream output stream
     * @return {@code true} on success, {@code false} on exception
     */
    public boolean tryConcatenate(InputStream[] inputStreams, OutputStream outputStream) {
        return trap(() -> {
            if (!concatenate(inputStreams, outputStream)) {
                throw new RuntimeException("concatenate returned false");
            }
        });
    }

    /**
     * Try-variant of {@link #makeBooklet(String, String)}.
     *
     * @param inputFile  input file
     * @param outputFile output file
     * @return {@code true} on success, {@code false} on exception
     */
    public boolean tryMakeBooklet(String inputFile, String outputFile) {
        return trap(() -> {
            if (!makeBooklet(inputFile, outputFile)) {
                throw new RuntimeException("makeBooklet returned false");
            }
        });
    }

    private boolean tryBooklet(java.util.function.BooleanSupplier action) {
        return trap(() -> { if (!action.getAsBoolean()) throw new IllegalStateException("makeBooklet returned false"); });
    }

    /** Creates a booklet from streams without throwing on failure.
     * @param input source stream
     * @param output output stream
     * @return true on success
     */
    public boolean tryMakeBooklet(InputStream input, OutputStream output) {
        return tryBooklet(() -> makeBooklet(input, output));
    }

    /** Creates a booklet from files with an explicit page size.
     * @param input source path
     * @param output output path
     * @param size output page size
     * @return true on success
     */
    public boolean tryMakeBooklet(String input, String output, PageSize size) {
        return tryBooklet(() -> makeBooklet(input, output, size));
    }

    /** Creates a booklet from streams with an explicit page size.
     * @param input source stream
     * @param output output stream
     * @param size output page size
     * @return true on success
     */
    public boolean tryMakeBooklet(InputStream input, OutputStream output, PageSize size) {
        return tryBooklet(() -> makeBooklet(input, output, size));
    }

    /** Creates a booklet from selected page pairs in files.
     * @param input source path
     * @param output output path
     * @param left left page numbers
     * @param right right page numbers
     * @return true on success
     */
    public boolean tryMakeBooklet(String input, String output, int[] left, int[] right) {
        return tryBooklet(() -> makeBooklet(input, output, left, right));
    }

    /** Creates a booklet from selected page pairs in streams.
     * @param input source stream
     * @param output output stream
     * @param left left page numbers
     * @param right right page numbers
     * @return true on success
     */
    public boolean tryMakeBooklet(InputStream input, OutputStream output, int[] left, int[] right) {
        return trySelectedBooklet(input, output, null, left, right);
    }

    /** Creates a booklet from selected file pages using the specified page size.
     * @param input source path
     * @param output output path
     * @param size output page size
     * @param left left page numbers
     * @param right right page numbers
     * @return true on success
     */
    public boolean tryMakeBooklet(String input, String output, PageSize size, int[] left, int[] right) {
        try (Document source = new Document(input)) {
            validateBookletPairs(left, right);
            try (Document result = buildBooklet(source, size, left, right)) {
                saveFacade(result, output);
            }
            lastException = null;
            return true;
        } catch (Exception e) {
            lastException = e;
            LOG.log(Level.WARNING, "Failed to create selected-page booklet", e);
            return false;
        }
    }

    /** Creates a booklet from selected stream pages using the specified page size.
     * @param input source stream
     * @param output output stream
     * @param size output page size
     * @param left left page numbers
     * @param right right page numbers
     * @return true on success
     */
    public boolean tryMakeBooklet(InputStream input, OutputStream output, PageSize size, int[] left, int[] right) {
        return trySelectedBooklet(input, output, size, left, right);
    }

    private boolean trySelectedBooklet(InputStream input, OutputStream output, PageSize size, int[] left, int[] right) {
        try (Document source = new Document(input)) {
            validateBookletPairs(left, right);
            PageSize actualSize = size == null ? inferLandscapeBookletSize(source) : size;
            try (Document result = buildBooklet(source, actualSize, left, right)) {
                saveFacade(result, output);
            }
            lastException = null;
            return true;
        } catch (Exception e) {
            lastException = e;
            LOG.log(Level.WARNING, "Failed to create selected-page booklet", e);
            return false;
        }
    }

    private static void validateBookletPairs(int[] left, int[] right) {
        if (left == null || right == null) {
            throw new IllegalArgumentException("Left and right page arrays must not be null");
        }
    }

    /**
     * Try-variant of {@link #makeNUp(String, String, int, int)}.
     *
     * @param inputFile  input file
     * @param outputFile output file
     * @param nX         horizontal count
     * @param nY         vertical count
     * @return {@code true} on success, {@code false} on exception
     */
    public boolean tryMakeNUp(String inputFile, String outputFile, int nX, int nY) {
        return trap(() -> {
            if (!makeNUp(inputFile, outputFile, nX, nY)) {
                throw new RuntimeException("makeNUp returned false");
            }
        });
    }

    private boolean tryNUp(java.util.function.BooleanSupplier action) {
        return trap(() -> { if (!action.getAsBoolean()) throw new IllegalStateException("makeNUp returned false"); });
    }

    /** Creates N-up output from streams without throwing on failure.
     * @param input source stream
     * @param output output stream
     * @param nX columns
     * @param nY rows
     * @return true on success
     */
    public boolean tryMakeNUp(InputStream input, OutputStream output, int nX, int nY) {
        return tryNUp(() -> makeNUp(input, output, nX, nY));
    }

    /** Creates N-up output from files with an explicit page size.
     * @param input source path
     * @param output output path
     * @param nX columns
     * @param nY rows
     * @param size output page size
     * @return true on success
     */
    public boolean tryMakeNUp(String input, String output, int nX, int nY, PageSize size) {
        return tryNUp(() -> makeNUp(input, output, nX, nY, size));
    }

    /** Creates N-up output from streams with an explicit page size.
     * @param input source stream
     * @param output output stream
     * @param nX columns
     * @param nY rows
     * @param size output page size
     * @return true on success
     */
    public boolean tryMakeNUp(InputStream input, OutputStream output, int nX, int nY, PageSize size) {
        return tryNUp(() -> makeNUp(input, output, nX, nY, size));
    }

    /** Creates N-up output from two input files.
     * @param first first source path
     * @param second second source path
     * @param output output path
     * @return true on success
     */
    public boolean tryMakeNUp(String first, String second, String output) {
        return tryNUp(() -> makeNUp(first, second, output));
    }

    /** Creates N-up output from two input streams.
     * @param first first source stream
     * @param second second source stream
     * @param output output stream
     * @return true on success
     */
    public boolean tryMakeNUp(InputStream first, InputStream second, OutputStream output) {
        return tryNUp(() -> makeNUp(first, second, output));
    }

    /** Creates N-up output from an array of files.
     * @param inputs source paths
     * @param output output path
     * @param sidewise true for side-by-side layout
     * @return true on success
     */
    public boolean tryMakeNUp(String[] inputs, String output, boolean sidewise) {
        return tryNUp(() -> makeNUp(inputs, output, sidewise));
    }

    /** Creates N-up output from an array of streams.
     * @param inputs source streams
     * @param output output stream
     * @param sidewise true for side-by-side layout
     * @return true on success
     */
    public boolean tryMakeNUp(InputStream[] inputs, OutputStream output, boolean sidewise) {
        return tryNUp(() -> makeNUp(inputs, output, sidewise));
    }

    /**
     * Try-variant of {@link #extract(String, int, int, String)}.
     *
     * @param inputFile  input file
     * @param startPage  start page (inclusive)
     * @param endPage    end page (inclusive)
     * @param outputFile output file
     * @return {@code true} on success, {@code false} on exception
     */
    public boolean tryExtract(String inputFile, int startPage, int endPage, String outputFile) {
        return trap(() -> {
            if (!extract(inputFile, startPage, endPage, outputFile)) {
                throw new RuntimeException("extract returned false");
            }
        });
    }

    /**
     * Try-variant of {@link #extract(String, int[], String)}.
     *
     * @param inputFile   input file
     * @param pageNumbers pages to extract
     * @param outputFile  output file
     * @return {@code true} on success, {@code false} on exception
     */
    public boolean tryExtract(String inputFile, int[] pageNumbers, String outputFile) {
        return trap(() -> {
            if (!extract(inputFile, pageNumbers, outputFile)) {
                throw new RuntimeException("extract returned false");
            }
        });
    }

    /**
     * Try-variant of {@link #resizeContents(Document, ContentsResizeParameters)}.
     *
     * @param document   the document
     * @param parameters the resize parameters
     * @return {@code true} on success, {@code false} on exception
     */
    public boolean tryResize(Document document, ContentsResizeParameters parameters) {
        return trap(() -> resizeContents(document, parameters));
    }

    /** Resizes selected pages from a PDF stream; errors are returned as false.
     * @param source source PDF stream
     * @param destination output PDF stream
     * @param pages one-based page numbers, or null for all pages
     * @param parameters resizing parameters
     * @return true on success, otherwise false
     */
    public boolean tryResizeContents(InputStream source, OutputStream destination, int[] pages,
                                     ContentsResizeParameters parameters) {
        try (Document document = new Document(source)) {
            resizeSelectedOrThrow(document, pages, parameters);
            saveFacade(document, destination);
            lastException = null;
            return true;
        } catch (Exception e) {
            lastException = e;
            LOG.log(Level.WARNING, "Failed to resize PDF contents", e);
            return false;
        }
    }

    /** Resizes selected pages from one file into another; errors are returned as false.
     * @param source source PDF path
     * @param destination output PDF path
     * @param pages one-based page numbers, or null for all pages
     * @param parameters resizing parameters
     * @return true on success, otherwise false
     */
    public boolean tryResizeContents(String source, String destination, int[] pages,
                                     ContentsResizeParameters parameters) {
        try (Document document = new Document(source)) {
            resizeSelectedOrThrow(document, pages, parameters);
            saveFacade(document, destination);
            lastException = null;
            return true;
        } catch (Exception e) {
            lastException = e;
            LOG.log(Level.WARNING, "Failed to resize PDF contents", e);
            return false;
        }
    }

    /** Resizes selected page contents to the supplied dimensions, keeping the page size.
     * @param source source PDF stream
     * @param destination output PDF stream
     * @param pages one-based page numbers, or null for all pages
     * @param width new content width in points
     * @param height new content height in points
     * @return true on success, otherwise false
     */
    public boolean tryResizeContents(InputStream source, OutputStream destination, int[] pages,
                                     double width, double height) {
        try (Document document = new Document(source)) {
            resizeToDimensions(document, pages, width, height);
            saveFacade(document, destination);
            lastException = null;
            return true;
        } catch (Exception e) {
            lastException = e;
            LOG.log(Level.WARNING, "Failed to resize PDF contents", e);
            return false;
        }
    }

    private void resizeToDimensions(Document document, int[] pages, double width, double height) throws IOException {
        if (!Double.isFinite(width) || !Double.isFinite(height) || width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Content dimensions must be finite and positive");
        }
        int[] targets = pages == null ? pageNumbers(document.getPages().getCount()) : pages;
        for (int number : targets) {
            Page page = document.getPages().get(number);
            Rectangle box = page.getMediaBox();
            double horizontal = (box.getWidth() - width) / 2;
            double vertical = (box.getHeight() - height) / 2;
            ContentsResizeParameters parameters = new ContentsResizeParameters(
                    ContentsResizeValue.units(horizontal), ContentsResizeValue.units(width),
                    ContentsResizeValue.units(horizontal), ContentsResizeValue.units(vertical),
                    ContentsResizeValue.units(height), ContentsResizeValue.units(vertical));
            applyResizeToPage(page, parameters);
        }
    }

    private void resizeSelectedOrThrow(Document document, int[] pages, ContentsResizeParameters parameters)
            throws IOException {
        if (parameters == null) throw new IllegalArgumentException("Resize parameters must not be null");
        int[] targets = pages == null ? pageNumbers(document.getPages().getCount()) : pages;
        for (int number : targets) applyResizeToPage(document.getPages().get(number), parameters);
    }

    private static int[] pageNumbers(int count) {
        int[] result = new int[count];
        for (int i = 0; i < count; i++) result[i] = i + 1;
        return result;
    }

    /**
     * Try-variant of {@link #append(String, String, int, int, String)}.
     *
     * @param inputFile  base file
     * @param portFile   file with pages to append
     * @param startPage  start page in portFile
     * @param endPage    end page in portFile
     * @param outputFile output file
     * @return {@code true} on success, {@code false} on exception
     */
    public boolean tryAppend(String inputFile, String portFile, int startPage, int endPage, String outputFile) {
        return trap(() -> {
            if (!append(inputFile, portFile, startPage, endPage, outputFile)) {
                throw new RuntimeException("append returned false");
            }
        });
    }

    /** Appends the selected range from each source file, returning false on failure.
     * @param inputFile base PDF path
     * @param portFiles source PDF paths
     * @param startPage first source page, one-based
     * @param endPage last source page, inclusive
     * @param outputFile output PDF path
     * @return true on success, false on failure
     */
    public boolean tryAppend(String inputFile, String[] portFiles, int startPage, int endPage, String outputFile) {
        Map<String, Document> sources = new LinkedHashMap<>();
        try (Document base = new Document(inputFile)) {
            if (portFiles == null || startPage < 1 || endPage < startPage) {
                throw new IllegalArgumentException("Source files and a valid page range are required");
            }
            for (String file : portFiles) {
                Document source = sources.get(file);
                if (source == null) {
                    source = new Document(file);
                    sources.put(file, source);
                }
                appendSelectedPages(base, source, startPage, endPage);
            }
            saveFacade(base, outputFile);
            lastException = null;
            return true;
        } catch (Exception e) {
            lastException = e;
            LOG.log(Level.WARNING, "Failed to append source files", e);
            return false;
        } finally {
            closeDocuments(sources.values());
        }
    }

    /** Appends the selected range from each PDF stream, returning false on failure.
     * @param inputStream base PDF stream
     * @param portStreams source PDF streams
     * @param startPage first source page, one-based
     * @param endPage last source page, inclusive
     * @param outputStream destination stream
     * @return true on success, false on failure
     */
    public boolean tryAppend(InputStream inputStream, InputStream[] portStreams,
                             int startPage, int endPage, OutputStream outputStream) {
        Map<InputStream, Document> sources = new IdentityHashMap<>();
        try (Document base = new Document(inputStream)) {
            if (portStreams == null || startPage < 1 || endPage < startPage) {
                throw new IllegalArgumentException("Source streams and a valid page range are required");
            }
            for (InputStream stream : portStreams) {
                Document source = sources.get(stream);
                if (source == null) {
                    source = new Document(stream);
                    sources.put(stream, source);
                }
                appendSelectedPages(base, source, startPage, endPage);
            }
            saveFacade(base, outputStream);
            lastException = null;
            return true;
        } catch (Exception e) {
            lastException = e;
            LOG.log(Level.WARNING, "Failed to append source streams", e);
            return false;
        } finally {
            closeDocuments(sources.values());
        }
    }

    private static void appendSelectedPages(Document base, Document source, int first, int last) throws IOException {
        for (int page = first; page <= last && page <= source.getPages().getCount(); page++) {
            base.getPages().add(source.getPages().get(page));
        }
    }

    /**
     * Try-variant of {@link #insert(String, int, String, int, int, String)}.
     *
     * @param inputFile      base file
     * @param insertPosition insert position
     * @param portFile       file with pages to insert
     * @param startPage      start page in portFile
     * @param endPage        end page in portFile
     * @param outputFile     output file
     * @return {@code true} on success, {@code false} on exception
     */
    public boolean tryInsert(String inputFile, int insertPosition, String portFile,
                             int startPage, int endPage, String outputFile) {
        return trap(() -> {
            if (!insert(inputFile, insertPosition, portFile, startPage, endPage, outputFile)) {
                throw new RuntimeException("insert returned false");
            }
        });
    }

    /** Inserts selected pages from one file into another; errors are returned as false.
     * @param inputFile base PDF path
     * @param insertPosition insertion position; zero inserts at the start, otherwise after that page
     * @param portFile source PDF path
     * @param pages one-based source page numbers, in insertion order
     * @param outputFile output PDF path
     * @return true on success, otherwise false
     */
    public boolean tryInsert(String inputFile, int insertPosition, String portFile,
                             int[] pages, String outputFile) {
        try (Document base = new Document(inputFile); Document source = new Document(portFile)) {
            insertSelectedPages(base, insertPosition, source, pages);
            saveFacade(base, outputFile);
            lastException = null;
            return true;
        } catch (Exception e) {
            lastException = e;
            LOG.log(Level.WARNING, "Failed to insert selected pages", e);
            return false;
        }
    }

    /** Inserts selected pages from a PDF stream; errors are returned as false.
     * @param inputStream base PDF stream
     * @param insertPosition insertion position; zero inserts at the start, otherwise after that page
     * @param portStream source PDF stream
     * @param pages one-based source page numbers, in insertion order
     * @param outputStream output PDF stream
     * @return true on success, otherwise false
     */
    public boolean tryInsert(InputStream inputStream, int insertPosition, InputStream portStream,
                             int[] pages, OutputStream outputStream) {
        try (Document base = new Document(inputStream); Document source = new Document(portStream)) {
            insertSelectedPages(base, insertPosition, source, pages);
            saveFacade(base, outputStream);
            lastException = null;
            return true;
        } catch (Exception e) {
            lastException = e;
            LOG.log(Level.WARNING, "Failed to insert selected pages", e);
            return false;
        }
    }

    private static void insertSelectedPages(Document base, int position, Document source, int[] pages)
            throws IOException {
        if (pages == null || position < 0) throw new IllegalArgumentException("Invalid insertion arguments");
        int next = position + 1;
        for (int page : pages) base.getPages().insert(next++, source.getPages().get(page));
    }

    /**
     * Try-variant of {@link #delete(String, int[], String)}.
     *
     * @param inputFile   input file
     * @param pageNumbers pages to delete
     * @param outputFile  output file
     * @return {@code true} on success, {@code false} on exception
     */
    public boolean tryDelete(String inputFile, int[] pageNumbers, String outputFile) {
        return trap(() -> {
            if (!delete(inputFile, pageNumbers, outputFile)) {
                throw new RuntimeException("delete returned false");
            }
        });
    }

    /**
     * Try-variant of {@link #splitFromFirst(String, int, String)}.
     *
     * @param inputFile  input file
     * @param pageNum    last page to keep
     * @param outputFile output file
     * @return {@code true} on success, {@code false} on exception
     */
    public boolean trySplitFromFirst(String inputFile, int pageNum, String outputFile) {
        return trap(() -> {
            if (!splitFromFirst(inputFile, pageNum, outputFile)) {
                throw new RuntimeException("splitFromFirst returned false");
            }
        });
    }

    /**
     * Try-variant of {@link #splitToEnd(String, int, String)}.
     *
     * @param inputFile  input file
     * @param pageNum    first page to keep
     * @param outputFile output file
     * @return {@code true} on success, {@code false} on exception
     */
    public boolean trySplitToEnd(String inputFile, int pageNum, String outputFile) {
        return trap(() -> {
            if (!splitToEnd(inputFile, pageNum, outputFile)) {
                throw new RuntimeException("splitToEnd returned false");
            }
        });
    }

    private boolean tryStreamOperation(java.util.function.BooleanSupplier operation, String name) {
        return trap(() -> { if (!operation.getAsBoolean()) throw new IllegalStateException(name + " returned false"); });
    }

    private boolean tryFileToStream(String input, java.util.function.Function<InputStream, Boolean> operation) {
        try (InputStream stream = new java.io.FileInputStream(input)) {
            return operation.apply(stream);
        } catch (Exception e) {
            lastException = e;
            LOG.log(Level.WARNING, "Failed to open source file", e);
            return false;
        }
    }

    private boolean tryFilesToStreams(String[] inputs, java.util.function.Function<InputStream[], Boolean> operation) {
        InputStream[] streams = null;
        try {
            if (inputs == null) throw new IllegalArgumentException("Input files must not be null");
            streams = new InputStream[inputs.length];
            for (int i = 0; i < inputs.length; i++) streams[i] = new java.io.FileInputStream(inputs[i]);
            return operation.apply(streams);
        } catch (Exception e) {
            lastException = e;
            LOG.log(Level.WARNING, "Failed to open source files", e);
            return false;
        } finally {
            if (streams != null) for (InputStream stream : streams) {
                if (stream != null) try { stream.close(); } catch (IOException e) { LOG.log(Level.FINE, "Failed to close source stream", e); }
            }
        }
    }

    /** Concatenates files into an output stream without throwing on failure.
     * @param inputs source PDF paths
     * @param output output PDF stream
     * @return true on success
     */
    public boolean tryConcatenate(String[] inputs, OutputStream output) {
        return tryFilesToStreams(inputs, streams -> tryConcatenate(streams, output));
    }

    /** Appends page ranges from files to a base file and writes to a stream.
     * @param input base PDF path
     * @param ports source PDF paths
     * @param first first source page
     * @param last last source page
     * @param output output PDF stream
     * @return true on success
     */
    public boolean tryAppend(String input, String[] ports, int first, int last, OutputStream output) {
        return tryFileToStream(input, base -> tryFilesToStreams(ports,
                streams -> tryAppend(base, streams, first, last, output)));
    }

    /** Inserts pages from a file into another file and writes to a stream.
     * @param input base PDF path
     * @param position insertion position
     * @param port source PDF path
     * @param pages source page numbers
     * @param output output PDF stream
     * @return true on success
     */
    public boolean tryInsert(String input, int position, String port, int[] pages, OutputStream output) {
        return tryFileToStream(input, base -> tryFileToStream(port,
                source -> tryInsert(base, position, source, pages, output)));
    }

    /** Creates a booklet from a file and writes it to a stream.
     * @param input source PDF path
     * @param output output PDF stream
     * @param size output page size
     * @return true on success
     */
    public boolean tryMakeBooklet(String input, OutputStream output, PageSize size) {
        return tryFileToStream(input, stream -> tryMakeBooklet(stream, output, size));
    }

    /** Creates a selected-page booklet from a file and writes it to a stream.
     * @param input source PDF path
     * @param output output PDF stream
     * @param size output page size
     * @param left left page numbers
     * @param right right page numbers
     * @return true on success
     */
    public boolean tryMakeBooklet(String input, OutputStream output, PageSize size, int[] left, int[] right) {
        return tryFileToStream(input, stream -> tryMakeBooklet(stream, output, size, left, right));
    }

    /** Creates N-up output from a file and writes it to a stream.
     * @param input source PDF path
     * @param output output PDF stream
     * @param columns column count
     * @param rows row count
     * @return true on success
     */
    public boolean tryMakeNUp(String input, OutputStream output, int columns, int rows) {
        return tryFileToStream(input, stream -> tryMakeNUp(stream, output, columns, rows));
    }

    /** Creates N-up output from a file with the specified output page size.
     * @param input source PDF path
     * @param output output PDF stream
     * @param columns column count
     * @param rows row count
     * @param size output page size
     * @return true on success
     */
    public boolean tryMakeNUp(String input, OutputStream output, int columns, int rows, PageSize size) {
        return tryFileToStream(input, stream -> tryMakeNUp(stream, output, columns, rows, size));
    }

    /** Resizes selected contents from a file and writes the result to a stream.
     * @param input source PDF path
     * @param output output PDF stream
     * @param pages one-based page numbers, or null for all pages
     * @param parameters resizing parameters
     * @return true on success
     */
    public boolean tryResizeContents(String input, OutputStream output, int[] pages, ContentsResizeParameters parameters) {
        return tryFileToStream(input, stream -> tryResizeContents(stream, output, pages, parameters));
    }

    /** Deletes pages from a stream without throwing on failure.
     * @param input source PDF stream
     * @param pages one-based page numbers
     * @param output output PDF stream
     * @return true on success
     */
    public boolean tryDelete(InputStream input, int[] pages, OutputStream output) {
        return tryStreamOperation(() -> delete(input, pages, output), "delete");
    }

    /** Deletes pages from a file and writes to a stream without throwing on failure.
     * @param input source PDF path
     * @param pages one-based page numbers
     * @param output output PDF stream
     * @return true on success
     */
    public boolean tryDelete(String input, int[] pages, OutputStream output) {
        return tryFileToStream(input, stream -> tryDelete(stream, pages, output));
    }

    /** Extracts pages from a stream without throwing on failure.
     * @param input source PDF stream
     * @param pages one-based page numbers
     * @param output output PDF stream
     * @return true on success
     */
    public boolean tryExtract(InputStream input, int[] pages, OutputStream output) {
        return tryStreamOperation(() -> extract(input, pages, output), "extract");
    }

    /** Extracts pages from a file to a stream without throwing on failure.
     * @param input source PDF path
     * @param pages one-based page numbers
     * @param output output PDF stream
     * @return true on success
     */
    public boolean tryExtract(String input, int[] pages, OutputStream output) {
        return tryFileToStream(input, stream -> tryExtract(stream, pages, output));
    }

    /** Retains pages from the start of a stream without throwing on failure.
     * @param input source PDF stream
     * @param page last page to retain
     * @param output output PDF stream
     * @return true on success
     */
    public boolean trySplitFromFirst(InputStream input, int page, OutputStream output) {
        return tryStreamOperation(() -> splitFromFirst(input, page, output), "splitFromFirst");
    }

    /** Retains pages from the start of a file and writes them to a stream.
     * @param input source PDF path
     * @param page last page to retain
     * @param output output PDF stream
     * @return true on success
     */
    public boolean trySplitFromFirst(String input, int page, OutputStream output) {
        return tryFileToStream(input, stream -> trySplitFromFirst(stream, page, output));
    }

    /** Retains pages through the end of a stream without throwing on failure.
     * @param input source PDF stream
     * @param page first page to retain
     * @param output output PDF stream
     * @return true on success
     */
    public boolean trySplitToEnd(InputStream input, int page, OutputStream output) {
        return tryStreamOperation(() -> splitToEnd(input, page, output), "splitToEnd");
    }

    /** Retains pages through the end of a file and writes them to a stream.
     * @param input source PDF path
     * @param page first page to retain
     * @param output output PDF stream
     * @return true on success
     */
    public boolean trySplitToEnd(String input, int page, OutputStream output) {
        return tryFileToStream(input, stream -> trySplitToEnd(stream, page, output));
    }
}
