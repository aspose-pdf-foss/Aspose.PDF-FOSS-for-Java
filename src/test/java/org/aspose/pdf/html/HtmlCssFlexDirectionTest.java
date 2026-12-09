package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlCssFlexDirectionTest {
    @Test void columnDirectionUsesCascadeAndKeepsFollowingFlowBelowItems() throws Exception {
        assertDirection("<style>.box{display:flex;flex-direction:column!important}"
                + "#target{flex-direction:row}</style>", "flex-direction:row;flex-direction:bogus", true);
    }

    @Test void rowAndInitialKeepExistingHorizontalLayout() throws Exception {
        assertDirection("<style>.box{display:flex;flex-direction:column}"
                + "#target{flex-direction:initial}</style>", "", false);
    }

    @Test void moreSpecificColumnAndInvalidLaterValueStackItems() throws Exception {
        assertDirection("<style>.box{display:flex;flex-direction:row}"
                + "#target{flex-direction:column;flex-direction:invalid}</style>", "", true);
    }

    private static void assertDirection(String styles, String inline, boolean vertical) throws Exception {
        String html = styles + "<div id='target' class='box' style='" + inline + "'>"
                + "<div>Alpha</div><div>Beta</div></div><div>After</div>";
        byte[] bytes;
        try (Document doc = new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)),
                new HtmlLoadOptions()); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            doc.save(output);
            bytes = output.toByteArray();
        }
        try (Document doc = new Document(new ByteArrayInputStream(bytes))) {
            assertEquals(1, doc.getPages().size());
            double[][] positions = new double[3][2];
            String[] words = {"Alpha", "Beta", "After"};
            for (int i = 0; i < words.length; i++) {
                TextFragmentAbsorber found = new TextFragmentAbsorber(words[i]);
                found.visit(doc.getPages().get(1));
                assertEquals(1, found.getTextFragments().size());
                var position = found.getTextFragments().get(1).getPosition();
                positions[i][0] = position.getXIndent();
                positions[i][1] = position.getYIndent();
            }
            if (vertical) {
                assertEquals(positions[0][0], positions[1][0], .1);
                assertTrue(positions[1][1] < positions[0][1]);
            } else {
                assertTrue(positions[1][0] > positions[0][0]);
                assertEquals(positions[0][1], positions[1][1], .1);
            }
            assertTrue(positions[2][1] < positions[1][1]);
        }
    }
}
