package org.aspose.pdf.engine.xfa.packet;

import java.nio.charset.StandardCharsets;
import org.aspose.pdf.engine.pdfobjects.PdfStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Checks that dirty packets are written into single-stream XDP documents. */
class XfaPacketWriterSingleStreamTest {
    @Test void malformedPacketReturnsNullWithoutWritingToStandardError() throws Exception {
        java.io.PrintStream previous = System.err;
        java.io.ByteArrayOutputStream captured = new java.io.ByteArrayOutputStream();
        try (java.io.PrintStream replacement = new java.io.PrintStream(captured)) {
            System.setErr(replacement);
            assertNull(XfaPacketReader.parseXml("<xdp:incomplete>".getBytes(StandardCharsets.UTF_8)));
        } finally {
            System.setErr(previous);
        }
        assertEquals(0, captured.size());
    }

    @Test void mergesModifiedDatasetWithoutDiscardingTemplate() throws Exception {
        String xml = "<xdp:xdp xmlns:xdp='http://ns.adobe.com/xdp/'>"
                + "<template xmlns='http://www.xfa.org/schema/xfa-template/3.3/'><subform name='original'/></template>"
                + "<xfa:datasets xmlns:xfa='http://www.xfa.org/schema/xfa-data/1.0/'>"
                + "<xfa:data><value>old</value></xfa:data></xfa:datasets></xdp:xdp>";
        PdfStream stream = new PdfStream(xml.getBytes(StandardCharsets.UTF_8));
        XfaPacketSet packets = XfaPacketReader.read(stream);
        packets.datasets().getElementsByTagName("value").item(0).setTextContent("new");
        packets.get("datasets").markDirty();
        XfaPacketWriter.writeBack(stream, packets);
        XfaPacketSet reopened = XfaPacketReader.read(stream);
        assertEquals("new", reopened.datasets().getElementsByTagName("value").item(0).getTextContent());
        assertEquals("original", reopened.template().getElementsByTagNameNS("*", "subform").item(0)
                .getAttributes().getNamedItem("name").getNodeValue());
    }
}
