package org.aspose.pdf.facades;

import org.aspose.pdf.Document;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;
import org.aspose.pdf.engine.pdfobjects.PdfString;
import org.aspose.pdf.engine.io.RandomAccessReader;
import org.aspose.pdf.engine.parser.PDFParser;
import org.aspose.pdf.forms.ButtonField;
import org.aspose.pdf.forms.CheckboxField;
import org.aspose.pdf.forms.ComboBoxField;
import org.aspose.pdf.forms.Field;
import org.aspose.pdf.forms.ListBoxField;
import org.aspose.pdf.forms.Option;
import org.aspose.pdf.forms.OptionCollection;
import org.aspose.pdf.forms.RadioButtonField;
import org.aspose.pdf.forms.SignatureField;
import org.aspose.pdf.forms.TextBoxField;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * A convenience facade for working with PDF interactive forms (AcroForms).
 * This wraps {@link org.aspose.pdf.forms.Form} to provide a simpler API
 * for common form operations.
 * <p>
 * Not to be confused with {@link org.aspose.pdf.forms.Form}, which is the
 * core form model class.
 */
public class Form implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(Form.class.getName());

    private Document document;
    private boolean autoRestoreForm = true;

    /** Where to send {@link #save()} output when the (input,output) ctor is used. */
    private String pendingOutputFile;
    private OutputStream pendingOutputStream;

    /**
     * Creates a new facade {@code Form} instance.
     */
    public Form() {
    }

    /**
     * Creates a new facade {@code Form} instance bound to the specified PDF file.
     *
     * @param inputFile path to the PDF file
     */
    public Form(String inputFile) {
        bindPdf(inputFile);
    }

    /**
     * Creates a {@code Form} bound to {@code inputFile}, remembering
     * {@code outputFile} for {@link #save()} (legacy Aspose convention).
     *
     * @param inputFile  path to the source PDF
     * @param outputFile path the no-arg {@link #save()} writes to
     */
    public Form(String inputFile, String outputFile) {
        bindPdf(inputFile);
        this.pendingOutputFile = outputFile;
    }

    /**
     * Creates a new facade {@code Form} instance bound to the specified PDF stream.
     *
     * @param inputStream the stream containing PDF data
     */
    public Form(InputStream inputStream) {
        bindPdf(inputStream);
    }

    /**
     * Creates a {@code Form} bound to {@code inputStream}, remembering
     * {@code outputStream} for {@link #save()}. The input stream is fully
     * read during construction; the caller may close it. Output is flushed
     * but not closed by {@link #save()}/{@link #close()}.
     */
    public Form(InputStream inputStream, OutputStream outputStream) {
        bindPdf(inputStream);
        this.pendingOutputStream = outputStream;
    }

    /** Creates a form from a file and saves to a caller-owned stream.
     * @param inputFile source PDF path
     * @param outputStream output destination */
    public Form(String inputFile, OutputStream outputStream) {
        bindPdf(inputFile);
        this.pendingOutputStream = outputStream;
    }

    /** Creates a form from a stream and saves to a file.
     * @param inputStream source PDF stream
     * @param outputFile output destination */
    public Form(InputStream inputStream, String outputFile) {
        bindPdf(inputStream);
        this.pendingOutputFile = outputFile;
    }

    /**
     * Creates a new facade {@code Form} instance bound to an existing document.
     *
     * @param document the document to bind
     */
    public Form(Document document) {
        bindPdf(document);
    }

    /**
     * Binds a PDF file to this form facade.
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
     * Binds an existing {@link Document} to this form facade.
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
     * Returns the currently bound document.
     *
     * @return the bound document, or {@code null} if none is bound
     */
    public Document getDocument() {
        return document;
    }

    /**
     * Returns the names of all form fields in the document.
     *
     * @return array of field names, or an empty array on error
     */
    public String[] getFieldNames() {
        try {
            org.aspose.pdf.forms.Form form = document.getForm();
            if (form == null) {
                return new String[0];
            }
            Field[] fields = form.getFields();
            if (fields == null) {
                return new String[0];
            }
            // Aspose omits fields without a usable name (a widget with no /T
            // yields an empty full name — PDFNEWNET-34179 counts 81, not 82).
            java.util.List<String> names = new java.util.ArrayList<>(fields.length);
            for (Field field : fields) {
                String name = field.getFullName();
                if (name != null && !name.isEmpty()) {
                    names.add(name);
                }
            }
            return names.toArray(new String[0]);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to get field names", e);
            return new String[0];
        }
    }

    /**
     * Resolves a field's full name from its full or unambiguous short name.
     * @param fieldName field name to resolve
     * @return full name, or null if there is no unique match
     */
    public String getFullFieldName(String fieldName) {
        if (fieldName == null || fieldName.isEmpty()) return null;
        org.aspose.pdf.forms.Form form = requireBoundForm();
        if (form == null) return null;
        Field field = form.get(fieldName);
        if (field == null) field = findUniqueFieldByPartialName(form, fieldName);
        if (field == null && fieldName.indexOf('.') < 0) field = findUniqueFieldByShortName(form, fieldName);
        return field != null ? field.getFullName() : null;
    }

    /**
     * Fills a form field with the specified value.
     *
     * @param fieldName the full name of the field
     * @param value     the value to set
     * @return {@code true} on success
     */
    public boolean fillField(String fieldName, String value) {
        try {
            org.aspose.pdf.forms.Form form = requireBoundForm();
            if (form == null) {
                return false;
            }
            Field field = form.get(fieldName);
            if (field == null && fieldName != null && fieldName.indexOf('.') < 0) {
                field = findUniqueFieldByShortName(form, fieldName);
            }
            if (field == null) {
                // Dynamic XFA forms may have a datasets value without an AcroForm widget.
                // Only update an existing node so an unknown name is still rejected.
                org.aspose.pdf.forms.xfa.XfaForm xfa = form.getXFA();
                if (xfa != null && xfa.get(fieldName) != null) {
                    xfa.set(fieldName, value);
                    return true;
                }
                LOG.warning("Field not found: " + fieldName);
                return false;
            }
            // Aspose semantics: a non-editable choice field rejects a value that is
            // not one of its options — FillField returns false and the field keeps
            // its old value (PDFNEWNET_34300).
            if (field instanceof ComboBoxField && !((ComboBoxField) field).isEditable()
                    && !isChoiceOption(((ComboBoxField) field).getOptions(), value)) {
                LOG.fine("Rejected non-option value '" + value + "' for combo box '" + fieldName + "'");
                return false;
            }
            if (field instanceof ListBoxField
                    && !isChoiceOption(((ListBoxField) field).getOptions(), value)) {
                LOG.fine("Rejected non-option value '" + value + "' for list box '" + fieldName + "'");
                return false;
            }
            field.setValue(value);
            // Hybrid XFA forms carry both widget values and a datasets packet.
            // Update an existing data node as well, without creating arbitrary
            // XFA paths for fields that have no matching binding.
            org.aspose.pdf.forms.xfa.XfaForm xfa = form.getXFA();
            if (xfa != null && xfa.get(fieldName) != null) {
                xfa.set(fieldName, value);
            }
            LOG.fine("Set field '" + fieldName + "' to '" + value + "'");
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to fill field: " + fieldName, e);
            return false;
        }
    }

    /**
     * Replaces the appearance of all widgets of a field with an image.
     *
     * @param fieldName full field name, or an unambiguous short name
     * @param imageFile image file supported by ImageIO
     * @return true if at least one widget was filled
     */
    public boolean fillImageField(String fieldName, String imageFile) {
        if (imageFile == null || imageFile.isEmpty()) return false;
        try (InputStream in = java.nio.file.Files.newInputStream(java.nio.file.Paths.get(imageFile))) {
            return fillImageField(fieldName, in);
        } catch (IOException | java.nio.file.InvalidPathException ex) {
            LOG.log(Level.WARNING, "Failed to read image for field " + fieldName, ex);
            return false;
        }
    }

    /**
     * Replaces the appearance of all widgets of a field with an image.
     * The caller retains ownership of the input stream.
     *
     * @param fieldName full field name, or an unambiguous short name
     * @param imageStream image bytes
     * @return true if at least one widget was filled
     */
    public boolean fillImageField(String fieldName, InputStream imageStream) {
        if (fieldName == null || fieldName.isEmpty() || imageStream == null) return false;
        try {
            org.aspose.pdf.forms.Form form = requireBoundForm();
            if (form == null) return false;
            Field selected = form.get(fieldName);
            if (selected == null && fieldName.indexOf('.') < 0) selected = findUniqueFieldByShortName(form, fieldName);
            if (selected == null) return false;

            java.util.List<PdfDictionary> widgets = new java.util.ArrayList<>();
            java.util.Set<PdfDictionary> visited = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            for (Field field : form.getFields()) {
                if (selected.getFullName().equals(field.getFullName())) {
                    collectImageWidgets(field.getPdfDictionary(), widgets, visited);
                }
            }
            if (widgets.isEmpty()) return false;
            org.aspose.pdf.engine.pdfobjects.PdfStream image = org.aspose.pdf.XImage.createImageStream(imageStream.readAllBytes());
            int imageWidth = image.getInt("Width", 0), imageHeight = image.getInt("Height", 0);
            if (imageWidth <= 0 || imageHeight <= 0) return false;
            PdfBase mask = image.get("SMask");
            if (mask instanceof org.aspose.pdf.engine.pdfobjects.PdfStream) {
                image.set(PdfName.of("SMask"), document.registerImportedObject(mask));
            }
            PdfObjectReference imageRef = document.registerImportedObject(image);
            for (PdfDictionary widget : widgets) {
                PdfArray rect = widget.getArray("Rect");
                double width = Math.abs(rect.getFloat(2, 0) - rect.getFloat(0, 0));
                double height = Math.abs(rect.getFloat(3, 0) - rect.getFloat(1, 0));
                double scale = Math.min(width / imageWidth, height / imageHeight);
                double w = imageWidth * scale, h = imageHeight * scale;
                String content = String.format(java.util.Locale.ROOT, "q %.5f 0 0 %.5f %.5f %.5f cm /Im0 Do Q\n",
                        w, h, (width - w) / 2, (height - h) / 2);
                // ISO 32000-1 12.5.5: a normal appearance is a Form XObject
                // in widget-local coordinates, with the image in its resources.
                org.aspose.pdf.engine.pdfobjects.PdfStream appearance = new org.aspose.pdf.engine.pdfobjects.PdfStream();
                appearance.setDecodedData(content.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                appearance.set(PdfName.TYPE, PdfName.of("XObject"));
                appearance.set(PdfName.SUBTYPE, PdfName.of("Form"));
                PdfArray bbox = new PdfArray();
                bbox.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(0));
                bbox.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(0));
                bbox.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(width));
                bbox.add(new org.aspose.pdf.engine.pdfobjects.PdfFloat(height));
                appearance.set(PdfName.BBOX, bbox);
                PdfDictionary xobjects = new PdfDictionary();
                xobjects.set(PdfName.of("Im0"), imageRef);
                PdfDictionary resources = new PdfDictionary();
                resources.set(PdfName.of("XObject"), xobjects);
                appearance.set(PdfName.RESOURCES, resources);
                PdfDictionary ap = new PdfDictionary();
                ap.set(PdfName.of("N"), document.registerImportedObject(appearance));
                widget.set(PdfName.of("AP"), ap);
            }
            return true;
        } catch (IOException | RuntimeException ex) {
            LOG.log(Level.WARNING, "Failed to fill field with image: " + fieldName, ex);
            return false;
        }
    }

    private static void collectImageWidgets(PdfDictionary dict, java.util.List<PdfDictionary> widgets,
                                            java.util.Set<PdfDictionary> visited) throws IOException {
        if (!visited.add(dict)) return;
        PdfArray rect = dict.getArray("Rect");
        if (rect != null && rect.size() == 4 && rect.getFloat(0, 0) != rect.getFloat(2, 0)
                && rect.getFloat(1, 0) != rect.getFloat(3, 0)) widgets.add(dict);
        PdfArray kids = dict.getArray("Kids");
        if (kids == null) return;
        for (PdfBase item : kids) {
            PdfBase resolved = item instanceof PdfObjectReference ? ((PdfObjectReference) item).dereference() : item;
            if (resolved instanceof PdfDictionary) collectImageWidgets((PdfDictionary) resolved, widgets, visited);
        }
    }

    /**
     * Selects multiple values in a multi-select list box.
     * @param fieldName full field name
     * @param values option display names or export values
     * @return true when all requested options were found and selected
     */
    public boolean fillField(String fieldName, String[] values) {
        if (fieldName == null || values == null) return false;
        org.aspose.pdf.forms.Form form = requireBoundForm();
        Field field = form != null ? form.get(fieldName) : null;
        if (!(field instanceof ListBoxField) || !((ListBoxField) field).isMultiSelect()) return false;
        OptionCollection options = ((ListBoxField) field).getOptions();
        java.util.SortedSet<Integer> selected = new java.util.TreeSet<>();
        for (String value : values) {
            int found = -1;
            for (int i = 0; i < options.size(); i++) {
                Option option = options.get(i);
                if (value != null && (value.equals(option.getValue()) || value.equals(option.getDisplayName()))) {
                    found = i; break;
                }
            }
            if (found < 0 || !selected.add(found)) return false;
        }
        PdfArray selectedValues = new PdfArray();
        PdfArray indices = new PdfArray();
        for (int index : selected) {
            selectedValues.add(new PdfString(options.get(index).getValue()));
            indices.add(org.aspose.pdf.engine.pdfobjects.PdfInteger.valueOf(index));
        }
        field.getPdfDictionary().set(PdfName.of("V"), selectedValues);
        field.getPdfDictionary().set(PdfName.of("I"), indices);
        return true;
    }

    // XFA-backed AcroForm fields commonly have indexed SOM names. Accept an
    // unqualified leaf name only when it identifies exactly one field.
    private static Field findUniqueFieldByShortName(org.aspose.pdf.forms.Form form, String name) {
        Field match = null;
        for (Field candidate : form.getFields()) {
            String fullName = candidate.getFullName();
            if (fullName == null) continue;
            String leaf = fullName.substring(fullName.lastIndexOf('.') + 1);
            int bracket = leaf.lastIndexOf('[');
            if (bracket >= 0 && leaf.endsWith("]")) {
                String index = leaf.substring(bracket + 1, leaf.length() - 1);
                if (!index.isEmpty() && index.chars().allMatch(Character::isDigit)) {
                    leaf = leaf.substring(0, bracket);
                }
            }
            if (name.equals(leaf)) {
                if (match != null) return null;
                match = candidate;
            }
        }
        return match;
    }

    /** Returns whether {@code value} matches an option's export value or display name. */
    private static boolean isChoiceOption(OptionCollection options, String value) {
        if (options == null || value == null) {
            return false;
        }
        for (Option option : options) {
            if (value.equals(option.getValue()) || value.equals(option.getDisplayName())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Fills a checkbox-like field using a boolean value.
     *
     * @param fieldName the full name of the field
     * @param value the value to set
     * @return {@code true} on success
     */
    public boolean fillField(String fieldName, boolean value) {
        try {
            org.aspose.pdf.forms.Form form = requireBoundForm();
            if (form == null) {
                return false;
            }
            Field field = form.get(fieldName);
            if (field == null) {
                LOG.warning("Field not found: " + fieldName);
                return false;
            }
            if (field instanceof CheckboxField) {
                ((CheckboxField) field).setChecked(value);
                return true;
            }
            field.setValue(value ? "Yes" : "Off");
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to fill boolean field: " + fieldName, e);
            return false;
        }
    }

    /**
     * Fills a field using an integer value.
     *
     * @param fieldName the full name of the field
     * @param value the integer value to set
     * @return {@code true} on success
     */
    public boolean fillField(String fieldName, int value) {
        try {
            org.aspose.pdf.forms.Form form = requireBoundForm();
            if (form == null) {
                return false;
            }
            Field field = form.get(fieldName);
            if (field == null) {
                LOG.warning("Field not found: " + fieldName);
                return false;
            }
            if (field instanceof RadioButtonField) {
                ((RadioButtonField) field).setSelected(value);
                return true;
            }
            field.setValue(String.valueOf(value));
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to fill integer field: " + fieldName, e);
            return false;
        }
    }

    /**
     * Returns the string value of a field.
     *
     * @param fieldName the full name of the field
     * @return the field value, or {@code null} if the field is absent
     */
    public String getField(String fieldName) {
        try {
            org.aspose.pdf.forms.Form form = requireBoundForm();
            if (form == null) {
                return null;
            }
            Field field = form.get(fieldName);
            return field != null ? field.getValue() : null;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to read field: " + fieldName, e);
            return null;
        }
    }

    /**
     * Flattens all form fields, making them non-interactive.
     *
     * @return {@code true} on success
     */
    public boolean flattenAllFields() {
        try {
            org.aspose.pdf.forms.Form form = requireBoundForm();
            if (form == null) {
                return false;
            }
            form.flatten();
            LOG.fine("Flattened all form fields");
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to flatten form fields", e);
            return false;
        }
    }

    /**
     * Flattens a single field and removes it from the interactive form.
     *
     * @param fieldName the full name of the field to flatten
     * @return {@code true} if the field was flattened
     */
    public boolean flattenField(String fieldName) {
        try {
            org.aspose.pdf.forms.Form form = requireBoundForm();
            if (form == null) {
                return false;
            }
            Field field = form.get(fieldName);
            if (field == null) {
                LOG.warning("Field not found: " + fieldName);
                return false;
            }
            field.flatten();
            form.delete(fieldName);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to flatten field: " + fieldName, e);
            return false;
        }
    }

    /**
     * Returns a field facade object for the specified field.
     *
     * @param fieldName the full name of the field
     * @return the field facade, or {@code null} if absent
     */
    public FormFieldFacade getFieldFacade(String fieldName) {
        try {
            org.aspose.pdf.forms.Form form = requireBoundForm();
            if (form == null) {
                return null;
            }
            org.aspose.pdf.forms.Field field = form.get(fieldName);
            if (field == null) return null;
            FormFieldFacade facade = new FormFieldFacade();
            facade.setPageNumber(field.getPageIndex());
            return facade;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to get field facade: " + fieldName, e);
            return null;
        }
    }

    /**
     * Returns the logical field type name in an Aspose-compatible style.
     *
     * @param fieldName the full name of the field
     * @return the field type name, or {@code null} if the field is absent
     */
    public String getFieldType(String fieldName) {
        try {
            org.aspose.pdf.forms.Form form = requireBoundForm();
            if (form == null) {
                return null;
            }
            return mapFieldType(form.get(fieldName));
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to get field type: " + fieldName, e);
            return null;
        }
    }

    /**
     * Returns the {@link FieldType} enum classification for {@code fieldName},
     * mirroring the C# {@code Form.GetFieldType} return type. Defaults to
     * {@link FieldType#InvalidName} when the field is missing or unsupported.
     */
    public FieldType getFieldTypeAsEnum(String fieldName) {
        try {
            org.aspose.pdf.forms.Form form = requireBoundForm();
            if (form == null) return FieldType.InvalidName;
            org.aspose.pdf.forms.Field f = form.get(fieldName);
            if (f == null) return FieldType.InvalidName;
            if (f instanceof org.aspose.pdf.forms.ComboBoxField) return FieldType.ComboBox;
            if (f instanceof org.aspose.pdf.forms.ListBoxField) return FieldType.ListBox;
            if (f instanceof org.aspose.pdf.forms.CheckboxField) return FieldType.CheckBox;
            if (f instanceof org.aspose.pdf.forms.RadioButtonField) return FieldType.RadioButton;
            if (f instanceof org.aspose.pdf.forms.SignatureField) return FieldType.Signature;
            if (f instanceof org.aspose.pdf.forms.ButtonField) return FieldType.PushButton;
            if (f instanceof org.aspose.pdf.forms.TextBoxField) return FieldType.Text;
            return FieldType.InvalidName;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to get field type enum: " + fieldName, e);
            return FieldType.InvalidName;
        }
    }

    /**
     * Returns whether the bound document contains XFA data.
     *
     * @return {@code true} if the form exposes XFA data
     */
    public boolean hasXfa() {
        try {
            org.aspose.pdf.forms.Form form = requireBoundForm();
            return form != null && form.getXFA() != null;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to inspect XFA presence", e);
            return false;
        }
    }

    /**
     * Returns whether the bound document contains signature fields.
     *
     * @return {@code true} if at least one signature field exists
     */
    public boolean isSignaturesExist() {
        try {
            org.aspose.pdf.forms.Form form = requireBoundForm();
            if (form == null) {
                return false;
            }
            for (Field field : form.getFields()) {
                if (field instanceof SignatureField) {
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to inspect signature fields", e);
            return false;
        }
    }

    /**
     * Sets the auto-restore flag for Aspose-compatible workflows.
     *
     * @param autoRestoreForm the desired flag value
     */
    public void setAutoRestoreForm(boolean autoRestoreForm) {
        this.autoRestoreForm = autoRestoreForm;
    }

    /**
     * Returns the auto-restore flag for Aspose-compatible workflows.
     *
     * @return the current auto-restore flag
     */
    public boolean getAutoRestoreForm() {
        return autoRestoreForm;
    }

    /**
     * Imports form field values from an FDF (Forms Data Format) input stream.
     * <p>
     * FDF is a simplified PDF-like format defined in ISO 32000-1:2008 §12.7.7.
     * The FDF file contains a catalog with an {@code /FDF} dictionary that holds
     * a {@code /Fields} array, where each entry maps {@code /T} (field name) to
     * {@code /V} (field value).
     *
     * @param fdfInputStream the FDF input stream
     */
    public void importFdf(InputStream fdfInputStream) {
        if (document == null) {
            LOG.warning("No document bound — cannot import FDF");
            return;
        }
        try {
            RandomAccessReader reader = RandomAccessReader.fromStream(fdfInputStream);
            PDFParser fdfParser = new PDFParser(reader);
            fdfParser.parse();
            // An FDF file's root is an FDF catalog (/FDF <<...>>), NOT a PDF
            // /Type /Catalog, and FDF files carry no xref/startxref — so
            // PDFParser.getCatalog() (which enforces catalog semantics and runs
            // catalog-recovery that only matches /Type /Catalog) rejects it.
            // Resolve the trailer's /Root directly instead (ISO 32000-1 §12.7.7).
            PdfDictionary trailer = fdfParser.getTrailer();
            PdfBase rootBase = trailer != null ? trailer.get("Root") : null;
            if (rootBase instanceof PdfObjectReference) {
                rootBase = fdfParser.resolveReference(rootBase);
            }
            if (!(rootBase instanceof PdfDictionary)) {
                LOG.warning("FDF has no resolvable /Root dictionary");
                fdfParser.close();
                return;
            }
            PdfDictionary catalog = (PdfDictionary) rootBase;
            PdfBase fdfBase = catalog.get("FDF");
            if (fdfBase instanceof PdfObjectReference) {
                fdfBase = fdfParser.resolveReference(fdfBase);
            }
            if (!(fdfBase instanceof PdfDictionary)) {
                LOG.warning("FDF catalog does not contain /FDF dictionary");
                fdfParser.close();
                return;
            }
            PdfDictionary fdfDict = (PdfDictionary) fdfBase;
            PdfBase fieldsBase = fdfDict.get("Fields");
            if (fieldsBase instanceof PdfObjectReference) {
                fieldsBase = fdfParser.resolveReference(fieldsBase);
            }
            if (!(fieldsBase instanceof PdfArray)) {
                LOG.warning("FDF dictionary does not contain /Fields array");
                fdfParser.close();
                return;
            }
            PdfArray fields = (PdfArray) fieldsBase;
            org.aspose.pdf.forms.Form form = document.getForm();
            if (form == null) {
                LOG.warning("Document has no AcroForm — cannot import FDF fields");
                fdfParser.close();
                return;
            }
            for (int i = 0; i < fields.size(); i++) {
                PdfBase entry = fields.get(i);
                if (entry instanceof PdfObjectReference) {
                    entry = fdfParser.resolveReference(entry);
                }
                if (!(entry instanceof PdfDictionary)) {
                    continue;
                }
                PdfDictionary fieldDict = (PdfDictionary) entry;
                String fieldName = fieldDict.getString("T");
                if (fieldName == null) {
                    continue;
                }
                PdfBase valueObj = fieldDict.get("V");
                if (valueObj instanceof PdfObjectReference) {
                    valueObj = fdfParser.resolveReference(valueObj);
                }
                String value = null;
                if (valueObj instanceof PdfString) {
                    value = ((PdfString) valueObj).getString();
                } else if (valueObj instanceof PdfName) {
                    value = ((PdfName) valueObj).getName();
                }
                if (value != null) {
                    Field field = form.get(fieldName);
                    if (field != null) {
                        if (field instanceof CheckboxField && valueObj instanceof PdfString
                                && "No".equalsIgnoreCase(value)
                                && !value.equals(((CheckboxField) field).getExportValue())) {
                            // FDF producers commonly encode an unchecked boolean as
                            // a text string "No"; retain a real /No export state.
                            ((CheckboxField) field).setChecked(false);
                        } else {
                            field.setValue(value);
                        }
                        LOG.fine("Imported FDF field '" + fieldName + "' = '" + value + "'");
                    } else {
                        LOG.fine("FDF field '" + fieldName + "' not found in document form");
                    }
                }
            }
            fdfParser.close();
            LOG.fine("FDF import completed");
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Failed to import FDF data", e);
        }
    }

    /**
     * Imports form data from an XML input stream.
     * @param xmlStream the XML input stream
     */
    public void importXml(InputStream xmlStream) {
        if (xmlStream == null) throw new IllegalArgumentException("XML input must not be null");
        org.aspose.pdf.forms.Form form = requireBoundForm();
        if (form == null) throw new IllegalStateException("No document bound");
        try {
            javax.xml.parsers.DocumentBuilder builder = org.aspose.pdf.engine.xml.SecureXml.newBuilder(true);
            builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler() {
                @Override public void error(org.xml.sax.SAXParseException e) throws org.xml.sax.SAXException { throw e; }
                @Override public void fatalError(org.xml.sax.SAXParseException e) throws org.xml.sax.SAXException { throw e; }
            });
            org.w3c.dom.Element root = builder.parse(xmlStream).getDocumentElement();
            if (root == null) return;
            if ("fields".equals(root.getLocalName()) || "fields".equals(root.getNodeName())) {
                org.w3c.dom.NodeList children = root.getChildNodes();
                for (int i = 0; i < children.getLength(); i++) {
                    if (!(children.item(i) instanceof org.w3c.dom.Element)) continue;
                    org.w3c.dom.Element entry = (org.w3c.dom.Element) children.item(i);
                    if (!"field".equals(entry.getNodeName())) continue;
                    String name = entry.getAttribute("name");
                    org.w3c.dom.NodeList valueElements = entry.getElementsByTagName("value");
                    if (name.isEmpty() || valueElements.getLength() == 0) continue;
                    String value = valueElements.item(0).getTextContent();
                    Field field = form.get(name);
                    if (field instanceof ListBoxField && ((ListBoxField) field).isMultiSelect()) {
                        fillField(name, value.isEmpty() ? new String[0] : value.split(",", -1));
                    } else {
                        fillField(name, value);
                    }
                }
            } else {
                org.aspose.pdf.forms.xfa.XfaForm xfa = form.getXFA();
                if (xfa != null) {
                    if ("data".equals(root.getLocalName())
                            && "http://www.xfa.org/schema/xfa-data/1.0/".equals(root.getNamespaceURI())) {
                        java.util.Map<String, Integer> indices = new java.util.HashMap<>();
                        for (org.w3c.dom.Node child = root.getFirstChild(); child != null; child = child.getNextSibling()) {
                            if (!(child instanceof org.w3c.dom.Element)) continue;
                            org.w3c.dom.Element element = (org.w3c.dom.Element) child;
                            String name = element.getLocalName() != null ? element.getLocalName() : element.getNodeName();
                            int index = indices.getOrDefault(name, 0); indices.put(name, index + 1);
                            importXfaXmlNode(xfa, element, "", index, 1);
                        }
                    } else importXfaXmlNode(xfa, root, "", 0, 1);
                }
            }
        } catch (org.xml.sax.SAXException | IOException e) {
            throw new IllegalArgumentException("Cannot import form XML", e);
        }
    }

    private static void importXfaXmlNode(org.aspose.pdf.forms.xfa.XfaForm xfa,
                                          org.w3c.dom.Element element, String parent, int index, int depth) throws IOException {
        if (depth > 256) throw new IllegalArgumentException("XFA XML nesting exceeds 256 levels");
        String name = element.getLocalName() != null ? element.getLocalName() : element.getNodeName();
        String path = parent.isEmpty() ? name + "[" + index + "]" : parent + "." + name + "[" + index + "]";
        java.util.Map<String, Integer> indices = new java.util.HashMap<>();
        boolean hasElements = false;
        for (org.w3c.dom.Node n = element.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (!(n instanceof org.w3c.dom.Element)) continue;
            hasElements = true;
            org.w3c.dom.Element child = (org.w3c.dom.Element) n;
            String childName = child.getLocalName() != null ? child.getLocalName() : child.getNodeName();
            int childIndex = indices.getOrDefault(childName, 0);
            indices.put(childName, childIndex + 1);
            importXfaXmlNode(xfa, child, path, childIndex, depth + 1);
        }
        String dataNode = element.getAttributeNS("http://www.xfa.org/schema/xfa-data/1.0/", "dataNode");
        if (!hasElements && !"dataGroup".equals(dataNode)) {
            String current = xfa.get(path);
            String value = element.getTextContent();
            if (current != null && !current.equals(value)) xfa.set(path, value);
        }
    }

    /**
     * Exports form data to an XML output stream.
     * @param xmlStream the XML output stream
     */
    public void exportXml(OutputStream xmlStream) {
        if (xmlStream == null) throw new IllegalArgumentException("XML output must not be null");
        org.aspose.pdf.forms.Form form = requireBoundForm();
        if (form == null) throw new IllegalStateException("No document bound");
        try {
            org.w3c.dom.Document xml = org.aspose.pdf.engine.xml.SecureXml.newBuilder(true).newDocument();
            org.aspose.pdf.forms.xfa.XfaForm xfa = form.getXFA();
            org.w3c.dom.Document datasets = xfa != null ? xfa.getDatasets() : null;
            org.w3c.dom.NodeList data = datasets != null
                    ? datasets.getElementsByTagNameNS("http://www.xfa.org/schema/xfa-data/1.0/", "data") : null;
            org.w3c.dom.Node dataRoot = data != null && data.getLength() > 0 ? data.item(0) : null;
            org.w3c.dom.Element root = null;
            if (dataRoot != null) {
                int elementCount = 0;
                for (org.w3c.dom.Node n = dataRoot.getFirstChild(); n != null; n = n.getNextSibling()) {
                    if (n instanceof org.w3c.dom.Element) {
                        elementCount++;
                        root = (org.w3c.dom.Element) n;
                    }
                }
                if (elementCount != 1) root = (org.w3c.dom.Element) dataRoot;
            }
            if (root != null) {
                xml.appendChild(xml.importNode(root, true));
            } else {
                root = xml.createElement("fields"); xml.appendChild(root);
                for (Field field : form.getFields()) {
                    String name = field.getFullName();
                    if (name == null || name.isEmpty()) continue;
                    org.w3c.dom.Element entry = xml.createElement("field"); entry.setAttribute("name", name);
                    org.w3c.dom.Element value = xml.createElement("value");
                    value.setTextContent(xmlFieldValue(field)); entry.appendChild(value); root.appendChild(entry);
                }
            }
            xmlStream.write(org.aspose.pdf.engine.xfa.packet.XfaPacketWriter.serialize(xml));
            xmlStream.flush();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException("Cannot export form XML", e);
        }
    }

    private static String xmlFieldValue(Field field) {
        PdfBase raw = field.getPdfDictionary().get("V");
        if (raw instanceof PdfArray && field instanceof ListBoxField) {
            java.util.List<String> values = new java.util.ArrayList<>();
            PdfArray array = (PdfArray) raw;
            OptionCollection options = ((ListBoxField) field).getOptions();
            for (int i = 0; i < array.size(); i++) {
                PdfBase item = array.get(i);
                if (!(item instanceof PdfString)) continue;
                String selected = ((PdfString) item).getString();
                for (Option option : options) {
                    if (selected.equals(option.getValue())) { selected = option.getDisplayName(); break; }
                }
                values.add(selected);
            }
            return String.join(",", values);
        }
        String value = field.getValue();
        return value != null ? value : "";
    }

    /**
     * Exports all form fields to a JSON array (indented), one object per named field
     * with {@code Name}, {@code Flags} and {@code Value}.
     *
     * @param jsonStream destination stream; must not be {@code null}
     */
    public void exportJson(OutputStream jsonStream) {
        exportJson(jsonStream, true);
    }

    /**
     * Exports all form fields to a JSON array.
     *
     * @param jsonStream destination stream; must not be {@code null}
     * @param indented   whether to pretty-print (multi-line) or emit a single line
     */
    public void exportJson(OutputStream jsonStream, boolean indented) {
        if (jsonStream == null) {
            throw new IllegalArgumentException("jsonStream must not be null");
        }
        java.util.List<org.aspose.pdf.forms.FormJsonSupport.FieldEntry> entries =
                new java.util.ArrayList<>();
        String dynamicJson = null;
        try {
            org.aspose.pdf.forms.Form form = document != null ? document.getForm() : null;
            if (form != null) {
                Field[] fields = form.getFields();
                if (fields != null) {
                    org.aspose.pdf.forms.xfa.XfaForm xfa = form.getXFA();
                    if (fields.length == 0 && xfa != null) {
                        dynamicJson = org.aspose.pdf.forms.FormJsonSupport.xfaDataToJson(xfa.getDatasets(), indented);
                    }
                    for (Field field : fields) {
                        String name = field.getPartialName();
                        if (name == null || name.isEmpty()) {
                            name = field.getFullName();
                        }
                        if (name == null || name.isEmpty()) {
                            continue;
                        }
                        String value = field.getValue();
                        if (value == null && xfa != null && field.getFullName() != null) {
                            value = xfa.get(field.getFullName());
                        }
                        entries.add(new org.aspose.pdf.forms.FormJsonSupport.FieldEntry(
                                name, field.getFlags(), value == null ? "" : value));
                    }
                }
            }
        } catch (Exception e) {
            LOG.warning("exportJson: failed to enumerate fields: " + e.getMessage());
        }
        String json = dynamicJson != null ? dynamicJson : org.aspose.pdf.forms.FormJsonSupport.toJson(entries, indented);
        try {
            jsonStream.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            jsonStream.flush();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException("Failed to write JSON form data", e);
        }
    }

    /**
     * Imports form field values from a JSON array previously produced by
     * {@link #exportJson(OutputStream)}. Each object's {@code Value} is applied to the
     * field whose name matches {@code Name}. Unknown fields are ignored.
     *
     * @param jsonStream the JSON input stream
     */
    @SuppressWarnings("unchecked")
    public void importJson(InputStream jsonStream) {
        if (jsonStream == null) {
            throw new IllegalArgumentException("jsonStream must not be null");
        }
        String json;
        try {
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = jsonStream.read(chunk)) != -1) {
                buf.write(chunk, 0, n);
            }
            json = new String(buf.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException("Failed to read JSON form data", e);
        }
        Object parsed = org.aspose.pdf.forms.FormJsonSupport.parse(json.trim());
        if (!(parsed instanceof java.util.List) && !(parsed instanceof java.util.Map)) {
            return;
        }
        org.aspose.pdf.forms.Form form = requireBoundForm();
        if (form == null) {
            return;
        }
        java.util.List<?> items = parsed instanceof java.util.List
                ? (java.util.List<?>) parsed : java.util.Collections.singletonList(parsed);
        java.util.List<java.util.Map<String, Object>> values = new java.util.ArrayList<>();
        for (Object item : items) collectJsonValues(item, "", values);
        for (java.util.Map<String, Object> obj : values) {
            Object name = obj.get("Name");
            Object value = obj.get("Value");
            if (name == null) {
                continue;
            }
            Field field = form.get(name.toString());
            if (field == null) field = findUniqueFieldByPartialName(form, name.toString());
            if (value != null) {
                try {
                    org.aspose.pdf.forms.xfa.XfaForm xfa = form.getXFA();
                    String text = value.toString();
                    if (text.indexOf('\r') >= 0 || text.indexOf('\n') >= 0) {
                        Boolean multiline = field instanceof org.aspose.pdf.forms.TextBoxField
                                ? Boolean.valueOf(((org.aspose.pdf.forms.TextBoxField) field).isMultiline())
                                : xfaTextFieldMultiline(xfa, name.toString());
                        if (Boolean.FALSE.equals(multiline)) {
                            text = text.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ');
                        }
                    }
                    if (field != null) {
                        field.setValue(text);
                        Object flags = obj.get("Flags");
                        if (flags instanceof Number) field.setFlags(((Number) flags).intValue());
                    }
                    String xfaName = field != null && field.getFullName() != null
                            ? field.getFullName() : name.toString();
                    String currentXfaValue = xfa != null ? xfa.get(xfaName) : null;
                    if (currentXfaValue != null && !currentXfaValue.equals(text)) {
                        xfa.set(xfaName, text);
                    }
                } catch (Exception e) {
                    LOG.fine("importJson: could not set '" + name + "': " + e.getMessage());
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void collectJsonValues(Object item, String parent, java.util.List<java.util.Map<String, Object>> out) {
        if (!(item instanceof java.util.Map)) return;
        java.util.Map<String, Object> obj = (java.util.Map<String, Object>) item;
        Object rawName = obj.get("Name");
        String name = rawName != null ? rawName.toString() : "";
        String fullName = parent.isEmpty() ? name : name.isEmpty() ? parent : parent + "." + name;
        if (obj.containsKey("Value") && !fullName.isEmpty()) {
            java.util.Map<String, Object> value = new java.util.LinkedHashMap<>(obj);
            value.put("Name", fullName);
            out.add(value);
        }
        Object children = obj.get("ChildFields");
        if (children instanceof java.util.List) {
            for (Object child : (java.util.List<?>) children) collectJsonValues(child, fullName, out);
        }
    }

    private static Field findUniqueFieldByPartialName(org.aspose.pdf.forms.Form form, String name) {
        Field match = null;
        for (Field candidate : form.getFields()) {
            if (!name.equals(candidate.getPartialName())) continue;
            if (match != null) return null;
            match = candidate;
        }
        return match;
    }

    /** Returns the multiline flag for an unambiguous XFA text-edit template. */
    private static Boolean xfaTextFieldMultiline(org.aspose.pdf.forms.xfa.XfaForm xfa, String name) {
        if (xfa == null || name == null) return null;
        org.w3c.dom.Node node = xfa.getFieldTemplate(name);
        if (!(node instanceof org.w3c.dom.Element)) {
            org.w3c.dom.Document template = xfa.getTemplate();
            if (template == null) return null;
            String leaf = name.substring(name.lastIndexOf('.') + 1).replaceFirst("\\[\\d+\\]$", "");
            org.w3c.dom.NodeList fields = template.getElementsByTagNameNS("*", "field");
            org.w3c.dom.Element found = null;
            for (int i = 0; i < fields.getLength(); i++) {
                org.w3c.dom.Element candidate = (org.w3c.dom.Element) fields.item(i);
                if (!leaf.equals(candidate.getAttribute("name"))) continue;
                if (found != null) return null;
                found = candidate;
            }
            node = found;
        }
        if (!(node instanceof org.w3c.dom.Element)) return null;
        org.w3c.dom.NodeList edits = ((org.w3c.dom.Element) node).getElementsByTagNameNS("*", "textEdit");
        if (edits.getLength() != 1) return null;
        String attribute = ((org.w3c.dom.Element) edits.item(0)).getAttribute("multiLine");
        return "1".equals(attribute) || "true".equalsIgnoreCase(attribute);
    }

    /**
     * Saves to the destination remembered by the {@code (input, output)} ctor.
     * Throws {@link IllegalStateException} if no output destination was bound.
     *
     * @return {@code true} on success
     */
    public boolean save() {
        if (pendingOutputFile != null) {
            return save(pendingOutputFile);
        }
        if (pendingOutputStream != null) {
            return save(pendingOutputStream);
        }
        throw new IllegalStateException(
                "Form.save(): no output destination — use Form(input, output) ctor or save(File/Stream)");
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
     * Closes the form facade and releases the bound document.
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

    private org.aspose.pdf.forms.Form requireBoundForm() {
        if (document == null) {
            LOG.warning("No document bound");
            return null;
        }
        org.aspose.pdf.forms.Form form;
        try {
            form = document.getForm();
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Failed to access document form", e);
            return null;
        }
        if (form == null) {
            LOG.warning("Document has no form");
        }
        return form;
    }

    private String mapFieldType(Field field) {
        if (field == null) {
            return null;
        }
        if (field instanceof CheckboxField) {
            return "CheckBox";
        }
        if (field instanceof RadioButtonField) {
            return "Radio";
        }
        if (field instanceof ComboBoxField) {
            return "ComboBox";
        }
        if (field instanceof ListBoxField) {
            return "ListBox";
        }
        if (field instanceof SignatureField) {
            return "Signature";
        }
        if (field instanceof ButtonField) {
            return "PushButton";
        }
        if (field instanceof TextBoxField) {
            return "Text";
        }
        return field.getClass().getSimpleName();
    }
}
