package org.aspose.pdf.forms;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.aspose.pdf.engine.xml.SecureXml;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Dynamic XFA data exports preserve sibling indices and string values. */
class FormJsonSupportXfaTest {
    @Test void repeatedNodesAndEscapedValuesSurviveJsonEncoding() throws Exception {
        String xml = "<xfa:datasets xmlns:xfa='http://www.xfa.org/schema/xfa-data/1.0/'>"
                + "<xfa:data><root><item>first</item><item>two &amp; three</item></root></xfa:data></xfa:datasets>";
        org.w3c.dom.Document data = SecureXml.newBuilder(true).parse(
                new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        for (boolean indented : new boolean[] {true, false}) {
            List<?> root = (List<?>) FormJsonSupport.parse(FormJsonSupport.xfaDataToJson(data, indented));
            Map<?, ?> parent = (Map<?, ?>) root.get(0);
            assertEquals("root[0]", parent.get("Name"));
            List<?> fields = (List<?>) parent.get("ChildFields");
            assertEquals("item[0]", ((Map<?, ?>) fields.get(0)).get("Name"));
            Map<?, ?> second = (Map<?, ?>) fields.get(1);
            assertEquals("item[1]", second.get("Name"));
            assertEquals("two & three", second.get("Value"));
            assertFalse(second.containsKey("Flags"));
        }
    }
}
