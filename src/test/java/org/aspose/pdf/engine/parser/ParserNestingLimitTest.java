package org.aspose.pdf.engine.parser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.engine.io.RandomAccessReader;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ParserNestingLimitTest {
    @Test void deeplyNestedArrayFailsWithIOException() throws Exception {
        assertTooDeep("[".repeat(12000) + "0" + "]".repeat(12000));
    }

    @Test void deeplyNestedDictionaryFailsWithIOException() throws Exception {
        assertTooDeep("<< /A ".repeat(12000) + "0" + " >>".repeat(12000));
    }

    @Test void ordinaryNestedObjectsAreParsed() throws Exception {
        String data = "<< /A [".repeat(40) + "0" + "] >>".repeat(40);
        try (PDFParser parser = parser(data)) {
            assertNotNull(parser.parseObjectBody());
        }
    }

    private static void assertTooDeep(String data) throws Exception {
        try (PDFParser parser = parser(data)) {
            IOException error = assertThrows(IOException.class, parser::parseObjectBody);
            assertTrue(error.getMessage().contains("nesting"));
        }
    }

    private static PDFParser parser(String data) {
        return new PDFParser(RandomAccessReader.fromBytes(data.getBytes(StandardCharsets.US_ASCII)));
    }
}
