package org.aspose.pdf.html;

import org.aspose.pdf.sdm.Paragraph;
import org.aspose.pdf.sdm.Run;
import org.aspose.pdf.sdm.SdmDocument;
import org.aspose.pdf.sdm.TextStyle;
import org.aspose.pdf.sdm.html.HtmlSdmReader;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlCssSupportsTest {
    @Test void conditionalDeclarationsUseSupportedValuesAndBooleanLogic() {
        String css = "@supports(color:green){p{color:green}}"
                + "@supports (display:grid){p{color:red}}"
                + "@supports not (display:grid){p{font-weight:bold}}"
                + "@supports (font-weight:bold) and (font-style:italic){p{font-weight:bold}}"
                + "@supports ((color:blue) and (not (display:grid))){p{font-style:italic}}"
                + "@supports (color:invalid) or (color:blue){p{text-decoration:underline}}"
                + "@supports (color:blue) and (display:grid){p{color:red}}"
                + "@supports (color:blue) or (display:grid) and (color:red){p{color:red}}"
                + "@supports not (broken){p{color:red}}";
        HtmlSdmReader reader = new HtmlSdmReader();
        SdmDocument doc = reader.read("<style>" + css + "</style><p>Text</p>", null, null);
        TextStyle style = ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle();
        assertEquals(0xff008000, style.getColor());
        assertTrue(style.isBold());
        assertTrue(style.isItalic());
        assertTrue(style.isUnderline());
    }

    @Test void unsupportedDeclarationsAndMalformedConditionsDoNotApplyRules() {
        String css = "@supports (color:madeup){p{color:red}}"
                + "@supports (color:rgba(255,0,0,0.5)){p{color:red}}"
                + "@supports (font-weight:500){p{color:red}}"
                + "@supports not (font-weight:500){p{color:red}}"
                + "@supports (display:block){p{color:red}}"
                + "@supports not (font-size:12pt){p{color:red}}"
                + "@supports not (width:100px){p{color:red}}"
                + "@supports not (border-top:1px solid black){p{color:red}}"
                + "@supports not (color:red; color:green){p{color:red}}"
                + "@supports (unknown-property:value){p{color:red}}"
                + "@supports (color:red) and {p{color:red}}"
                + "@supports (color:rgb(0, 128, 0)){p{color:green}}";
        HtmlSdmReader reader = new HtmlSdmReader();
        SdmDocument doc = reader.read("<style>" + css + "</style><p>Text</p>", null, null);
        TextStyle style = ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle();
        assertEquals(0xff008000, style.getColor());
        assertTrue(reader.getReport().getUnsupportedCss().stream().anyMatch(s -> s.contains("font-size:12pt")));
    }

    @Test void deeplyNestedConditionsAreReportedWithoutApplyingRules() {
        String condition = "(".repeat(70) + "color:red" + ")".repeat(70);
        HtmlSdmReader reader = new HtmlSdmReader();
        SdmDocument doc = reader.read("<style>@supports " + condition
                + " { p { color:red } }</style><p>Text</p>", null, null);
        TextStyle style = ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle();
        assertNull(style);
        assertTrue(reader.getReport().getUnsupportedCss().stream().anyMatch(s -> s.startsWith("@supports")));
    }
}
