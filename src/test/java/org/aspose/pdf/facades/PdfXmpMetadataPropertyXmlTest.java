package org.aspose.pdf.facades;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import javax.xml.parsers.DocumentBuilderFactory;
import org.aspose.pdf.Document;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PdfXmpMetadataPropertyXmlTest {
    @Test void readsPropertyRepresentedAsRdfDescriptionAttribute() throws Exception {
        String packet = "<x:xmpmeta xmlns:x='adobe:ns:meta/' "
                + "xmlns:rdf='http://www.w3.org/1999/02/22-rdf-syntax-ns#' "
                + "xmlns:pdf='http://ns.adobe.com/pdf/1.3/'>"
                + "<rdf:RDF><rdf:Description pdf:Producer='A &amp; B'/></rdf:RDF></x:xmpmeta>";
        try (Document doc = new Document(); PdfXmpMetadata xmp = new PdfXmpMetadata(doc)) {
            doc.getPages().add();
            doc.setXmpMetadata(new ByteArrayInputStream(packet.getBytes(StandardCharsets.UTF_8)));
            byte[] value = xmp.getXmpMetadata("pdf:Producer");
            assertNotNull(value);
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            var root = f.newDocumentBuilder().parse(new ByteArrayInputStream(value)).getDocumentElement();
            assertEquals("http://ns.adobe.com/pdf/1.3/", root.getNamespaceURI());
            assertEquals("Producer", root.getLocalName());
            assertEquals("A & B", root.getTextContent());
        }
    }
    @Test void returnsArrayPropertyWithItsRdfStructure() throws Exception {
        try (Document doc = new Document(); PdfXmpMetadata xmp = new PdfXmpMetadata(doc)) {
            doc.getPages().add();
            xmp.add("dc:creator", new org.aspose.pdf.XmpValue(new Object[] {"Alice", "Bob"}));
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            var root = f.newDocumentBuilder().parse(new ByteArrayInputStream(
                    xmp.getXmpMetadata("dc:creator"))).getDocumentElement();
            assertEquals("creator", root.getLocalName());
            var items = root.getElementsByTagNameNS("http://www.w3.org/1999/02/22-rdf-syntax-ns#", "li");
            assertEquals(2, items.getLength());
            assertEquals("Alice", items.item(0).getTextContent());
            assertEquals("Bob", items.item(1).getTextContent());
        }
    }
    @Test void returnsStandaloneNamespaceAwarePropertyWithoutLosingEscapedText() throws Exception {
        try (Document doc = new Document(); PdfXmpMetadata xmp = new PdfXmpMetadata(doc)) {
            doc.getPages().add();
            xmp.registerNamespaceUri("custom", "urn:example:metadata");
            xmp.add("custom:Title", "A & <B> \u00e9");
            byte[] xml = xmp.getXmpMetadata("custom:Title");
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            var root = f.newDocumentBuilder().parse(new ByteArrayInputStream(xml)).getDocumentElement();
            assertEquals("urn:example:metadata", root.getNamespaceURI());
            assertEquals("Title", root.getLocalName());
            assertEquals("A & <B> \u00e9", root.getTextContent());
            assertNull(xmp.getXmpMetadata("custom:Missing"));
            assertThrows(IllegalArgumentException.class, () -> xmp.getXmpMetadata("invalid key"));
        }
    }
}
