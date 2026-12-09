package org.aspose.pdf.engine.xfa.flatten;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import javax.xml.parsers.DocumentBuilderFactory;
import org.aspose.pdf.Document;
import org.aspose.pdf.engine.xfa.binding.BindingEngine;
import org.aspose.pdf.engine.xfa.flatten.paint.XfaFontResolver;
import org.aspose.pdf.engine.xfa.model.XfaNode;
import org.aspose.pdf.engine.xfa.model.XfaNodeFactory;
import org.aspose.pdf.engine.xfa.model.template.Template;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class XfaUnicodeAppearanceTest {
    @Test
    void hebrewFieldSurvivesConversionFlattenAndSave() throws Exception {
        XfaFontResolver.Embedded font = XfaFontResolver.create(null).resolve("Arial", false, false);
        assumeTrue(font != null && font.reader.getGlyphId('ב') != 0, "Hebrew-capable font required");
        String text = "בניין מס' 8, רחוב ולנברג ראול 36";
        Template template = (Template) node("<template xmlns='" + XfaNode.TEMPLATE_NS + "'>"
                + "<subform name='form1'><field name='Address' x='10pt' y='10pt' w='300pt' h='30pt'>"
                + "<ui><textEdit/></ui><value><text/></value></field></subform></template>");
        XfaNode data = node("<xfa:data xmlns:xfa='http://www.xfa.org/schema/xfa-data/1.0/'>"
                + "<form1><Address>" + text + "</Address></form1></xfa:data>");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            XfaAcroFormConverter.convert(document, new BindingEngine().merge(template, data), template,
                    XfaFlattener.XfaPolicy.DROP, null);
            assertEquals(text, document.getForm().get("form1.Address").getValue());
            document.getForm().flatten();
            document.save(bytes);
        }
        try (Document document = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
            TextFragmentAbsorber absorber = new TextFragmentAbsorber(text);
            document.getPages().accept(absorber);
            assertEquals(1, absorber.getTextFragments().size());
        }
    }

    private static XfaNode node(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return XfaNodeFactory.load(factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8))));
    }
}
