package org.aspose.pdf.facades;

import org.aspose.pdf.Document;
import org.aspose.pdf.XmpMetadata;
import org.aspose.pdf.XmpValue;

import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Thin facade over {@link Document#getMetadata()}, mirroring
 * {@code Aspose.Pdf.Facades.PdfXmpMetadata}. Exposes XMP property access via
 * {@link #get(String)}, {@link #add(String, String)}, {@link #contains(String)}
 * and the conventional bind-pdf / save lifecycle of the legacy facade family.
 */
public class PdfXmpMetadata implements Closeable {

    private static final Logger LOG = Logger.getLogger(PdfXmpMetadata.class.getName());

    private Document document;
    private boolean ownsDocument;

    /** Empty PdfXmpMetadata. Call {@link #bindPdf(String)} or {@link #bindPdf(Document)} before use. */
    public PdfXmpMetadata() {
    }

    /** Bound to {@code inputFile}. */
    public PdfXmpMetadata(String inputFile) {
        bindPdf(inputFile);
    }

    /** Bound to an already-loaded document. */
    public PdfXmpMetadata(Document document) {
        bindPdf(document);
    }

    /** Returns the bound document, or {@code null}. */
    public Document getDocument() {
        return document;
    }

    /** Loads a fresh {@link Document} from {@code inputFile}. */
    public boolean bindPdf(String inputFile) {
        try {
            this.document = new Document(inputFile);
            this.ownsDocument = true;
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to bind PDF from file: " + inputFile, e);
            return false;
        }
    }

    /** Loads a fresh {@link Document} from {@code inputStream}. */
    public boolean bindPdf(InputStream inputStream) {
        try {
            this.document = new Document(inputStream);
            this.ownsDocument = true;
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to bind PDF from stream", e);
            return false;
        }
    }

    /** Binds an already-loaded document. */
    public boolean bindPdf(Document document) {
        this.document = document;
        this.ownsDocument = false;
        return document != null;
    }

    /** Returns the {@link XmpMetadata} of the bound document. */
    public XmpMetadata getXmpMetadata() {
        if (document == null) return null;
        try {
            return document.getMetadata();
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Failed to read document metadata", e);
            return null;
        }
    }

    /**
     * Returns a standalone UTF-8 XML element for one XMP property.
     *
     * @param key property name in {@code prefix:localName} form
     * @return XML bytes, or {@code null} when the document or property is absent
     * @throws IllegalArgumentException if the key is not a qualified XML name
     * @throws IllegalStateException if the XMP packet cannot be parsed or serialized
     */
    public byte[] getXmpMetadata(String key) {
        if (key == null || !key.matches("[A-Za-z_][A-Za-z0-9_.-]*:[A-Za-z_][A-Za-z0-9_.-]*")) {
            throw new IllegalArgumentException("XMP property must have a prefix and local name");
        }
        XmpMetadata metadata = getXmpMetadata();
        if (metadata == null || !metadata.contains(key)) return null;
        String[] name = key.split(":", 2);
        try {
            javax.xml.parsers.DocumentBuilderFactory factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            org.w3c.dom.Document packet = factory.newDocumentBuilder().parse(
                    new java.io.ByteArrayInputStream(metadata.getBytes()));
            String namespace = metadata.getNamespaceUriByPrefix(name[0]);
            if (namespace == null) namespace = packet.getDocumentElement().lookupNamespaceURI(name[0]);
            if (namespace == null) return null;
            org.w3c.dom.Node value = null;
            org.w3c.dom.NodeList elements = packet.getElementsByTagNameNS(namespace, name[1]);
            if (elements.getLength() > 0) value = elements.item(0);
            org.w3c.dom.Document result = factory.newDocumentBuilder().newDocument();
            if (value != null) {
                result.appendChild(result.importNode(value, true));
            } else {
                // RDF permits simple properties as attributes of rdf:Description.
                org.w3c.dom.NodeList descriptions = packet.getElementsByTagNameNS(
                        "http://www.w3.org/1999/02/22-rdf-syntax-ns#", "Description");
                for (int i = 0; i < descriptions.getLength(); i++) {
                    org.w3c.dom.Element description = (org.w3c.dom.Element) descriptions.item(i);
                    if (description.hasAttributeNS(namespace, name[1])) {
                        org.w3c.dom.Element element = result.createElementNS(namespace, key);
                        element.setTextContent(description.getAttributeNS(namespace, name[1]));
                        result.appendChild(element);
                        break;
                    }
                }
            }
            if (result.getDocumentElement() == null) return null;
            javax.xml.transform.TransformerFactory transformers = javax.xml.transform.TransformerFactory.newInstance();
            transformers.setFeature(javax.xml.XMLConstants.FEATURE_SECURE_PROCESSING, true);
            javax.xml.transform.Transformer transformer = transformers.newTransformer();
            transformer.setOutputProperty(javax.xml.transform.OutputKeys.ENCODING, "UTF-8");
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
            transformer.transform(new javax.xml.transform.dom.DOMSource(result),
                    new javax.xml.transform.stream.StreamResult(output));
            return output.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Cannot serialize XMP property " + key, e);
        }
    }

    /** Returns whether the XMP bag contains a property with the given key. */
    public boolean contains(String key) {
        XmpMetadata m = getXmpMetadata();
        return m != null && m.contains(key);
    }

    /**
     * Returns the property value for {@code key}, or {@code null} when absent.
     * Mirrors the C# indexer {@code metadata[key]}.
     */
    public XmpValue get(String key) {
        XmpMetadata m = getXmpMetadata();
        return m != null ? m.get(key) : null;
    }

    /** Adds (or replaces) a string property under {@code key}. */
    public void add(String key, String value) {
        XmpMetadata m = getXmpMetadata();
        if (m != null) m.add(key, value);
    }

    /** Adds (or replaces) a typed property under {@code key}. */
    public void add(String key, XmpValue value) {
        XmpMetadata m = getXmpMetadata();
        if (m != null) m.add(key, value);
    }

    /** Sets a string property under {@code key} (replace semantics). */
    public void set(String key, String value) {
        XmpMetadata m = getXmpMetadata();
        if (m != null) m.set(key, value);
    }

    /** Removes the property under {@code key}, if present. */
    public void remove(String key) {
        XmpMetadata m = getXmpMetadata();
        if (m != null) m.remove(key);
    }

    /** Registers a namespace prefix for XMP properties.
     * @param prefix namespace prefix
     * @param namespaceUri namespace URI */
    public void registerNamespaceUri(String prefix, String namespaceUri) {
        XmpMetadata metadata = getXmpMetadata();
        if (metadata == null) throw new IllegalStateException("No PDF document bound");
        metadata.registerNamespaceUri(prefix, namespaceUri);
    }

    /** Saves the bound document to a caller-owned output stream.
     * @param outputStream destination PDF stream
     * @return true on success */
    public boolean save(OutputStream outputStream) {
        if (document == null || outputStream == null) return false;
        try {
            document.requestFullRewrite();
            document.save(outputStream);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to save PdfXmpMetadata to stream", e);
            return false;
        }
    }

    /** Saves the bound document to {@code outputFile}. */
    public boolean save(String outputFile) {
        if (document == null) return false;
        try {
            document.requestFullRewrite();
            document.save(outputFile);
            return true;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to save PdfXmpMetadata to file: " + outputFile, e);
            return false;
        }
    }

    @Override
    public void close() {
        if (document != null && ownsDocument) {
            try { document.close(); } catch (IOException ignored) {}
        }
        document = null;
    }
}
