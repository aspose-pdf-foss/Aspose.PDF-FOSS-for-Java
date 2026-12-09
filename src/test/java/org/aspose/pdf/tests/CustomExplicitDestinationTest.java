package org.aspose.pdf.tests;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import org.aspose.pdf.CustomExplicitDestination;
import org.aspose.pdf.Document;
import org.aspose.pdf.ExplicitDestination;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfInteger;
import org.aspose.pdf.engine.pdfobjects.PdfName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Page-only named destinations remain available after a PDF round trip. */
class CustomExplicitDestinationTest {
    @Test void namedPageOnlyDestinationRoundTrips() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document doc = new Document()) {
            doc.getPages().add();
            doc.getPages().add();
            doc.getNamedDestinations().add("CustomExplicitDestinationTest", new CustomExplicitDestination(2));
            doc.save(output);
        }
        try (Document doc = new Document(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals(1, doc.getNamedDestinations().getCount());
            ExplicitDestination destination = doc.getNamedDestinations().get("CustomExplicitDestinationTest");
            assertInstanceOf(CustomExplicitDestination.class, destination);
            assertEquals("2 ", destination.toString());
            assertEquals(2, destination.getPageNumber());
            assertNotNull(destination.getPage());
            assertEquals(1, ((PdfInteger) destination.toPdfArray().get(0)).intValue());
        }
    }

    @Test void invalidPageOnlyArraysAreNotTreatedAsDestinations() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> new CustomExplicitDestination(0));
        PdfArray negative = new PdfArray();
        negative.add(PdfInteger.valueOf(-1));
        assertNull(ExplicitDestination.fromPdfArray(negative, null));
        PdfArray invalid = new PdfArray();
        invalid.add(PdfName.of("not-a-page"));
        assertNull(ExplicitDestination.fromPdfArray(invalid, null));
    }
}
