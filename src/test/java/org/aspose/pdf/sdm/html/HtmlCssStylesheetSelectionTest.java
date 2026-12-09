package org.aspose.pdf.sdm.html;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.aspose.pdf.HtmlMediaType;
import org.aspose.pdf.LoadOptions;
import org.aspose.pdf.sdm.Paragraph;
import org.aspose.pdf.sdm.Run;
import org.aspose.pdf.sdm.SdmDocument;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlCssStylesheetSelectionTest {
    @Test void filtersMediaAndLinkTokensForRulesAndPageRules() {
        for (HtmlMediaType medium : new HtmlMediaType[] { HtmlMediaType.Print, HtmlMediaType.Screen }) {
            List<String> loaded = new ArrayList<>();
            HtmlReadOptions options = new HtmlReadOptions();
            options.setMediaType(medium);
            options.setCollectPageRules(true);
            options.setResourceLoader(uri -> {
                loaded.add(uri);
                return new LoadOptions.ResourceLoadingResult(
                        "p{color:green}@page{size:200pt}".getBytes(StandardCharsets.UTF_8));
            });
            String html = "<html><head><style>p{color:red}@page{size:100pt}</style>"
                    + "<style media='screen'>p{color:blue}@page{size:150pt}</style>"
                    + "<link rel='notstylesheet' href='wrong.css'>"
                    + "<link rel='alternate stylesheet' href='alternate.css'>"
                    + "<link rel='stylesheet' disabled href='disabled.css'>"
                    + "<link rel='preload STYLESHEET' media='print' href='active.css'>"
                    + "<style media='print and (min-width:10000px)'>p{color:black}@page{size:300pt}</style>"
                    + "</head><body><p>Text</p></body></html>";
            HtmlSdmReader reader = new HtmlSdmReader();
            SdmDocument doc = reader.read(html, null, options);
            int color = ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle().getColor();
            assertEquals(medium == HtmlMediaType.Print ? 0xFF008000 : 0xFF0000FF, color);
            assertEquals(medium == HtmlMediaType.Print ? "200pt" : "150pt",
                    doc.getMetadata().getCustom().get("css-page-size"));
            assertEquals(medium == HtmlMediaType.Print ? List.of("active.css") : List.of(), loaded);
            assertTrue(reader.getReport().getUnsupportedCss().isEmpty());
        }
    }

    @Test void mediaListsMatchAnySupportedItemInDocumentOrder() {
        HtmlSdmReader reader = new HtmlSdmReader();
        String html = "<style>p{color:red}</style><style media='screen, PRINT'>p{color:green}</style>"
                + "<style media='screen'>p{color:blue}</style><p>Text</p>";
        SdmDocument doc = reader.read(html, null, new HtmlReadOptions());
        assertEquals(0xFF008000, ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle().getColor());
    }

    @Test void mediaBlocksEvaluateTypeModifiersForRulesAndPageRules() {
        for (HtmlMediaType medium : new HtmlMediaType[] { HtmlMediaType.Print, HtmlMediaType.Screen }) {
            HtmlReadOptions options = new HtmlReadOptions();
            options.setMediaType(medium);
            options.setCollectPageRules(true);
            String html = "<style>p{color:red}@page{size:100pt}"
                    + "@media only print {p{color:green}@page{size:200pt}}"
                    + "@media not print {p{color:blue}@page{size:150pt}}"
                    + "</style><p>Text</p>";
            HtmlSdmReader reader = new HtmlSdmReader();
            SdmDocument doc = reader.read(html, null, options);
            int color = ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle().getColor();
            assertEquals(medium == HtmlMediaType.Print ? 0xFF008000 : 0xFF0000FF, color);
            assertEquals(medium == HtmlMediaType.Print ? "200pt" : "150pt",
                    doc.getMetadata().getCustom().get("css-page-size"));
        }
    }

    @Test void featureOnlyBlocksUseTheConfiguredViewport() {
        HtmlSdmReader reader = new HtmlSdmReader();
        String html = "<style>p{color:red}@media (min-width:1200px){p{color:green}}</style><p>Text</p>";
        HtmlReadOptions options = new HtmlReadOptions();
        options.setMediaSize(900, 700);
        SdmDocument doc = reader.read(html, null, options);
        assertEquals(0xFF008000, ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle().getColor());
        options.setMediaSize(899, 700);
        doc = reader.read(html, null, options);
        assertEquals(0xFFFF0000, ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle().getColor());
        assertTrue(reader.getReport().getUnsupportedCss().isEmpty());
    }

    @Test void mediaAttributeUnderstandsModifiersAndMixedLists() {
        HtmlSdmReader reader = new HtmlSdmReader();
        String html = "<style>p{color:red}</style><style media='not screen'>p{color:green}</style>"
                + "<style media='(unknown:foo,print,bar), only screen'>p{color:blue}</style><p>Text</p>";
        SdmDocument doc = reader.read(html, null, new HtmlReadOptions());
        assertEquals(0xFF008000, ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle().getColor());
    }

    @Test void dimensionsUnitsOrientationAndNegationUseTheInitialPageSize() {
        HtmlReadOptions options = new HtmlReadOptions();
        options.setMediaSize(720, 360);
        options.setCollectPageRules(true);
        String html = "<style>@page{size:300pt 600pt}p{color:red}"
                + "@media print and (min-width:10in) and (max-width:960px) and (height:5in)"
                + " and (orientation:landscape) and (aspect-ratio:2/1) {p{color:green}"
                + "@page{size:700pt;margin:12pt}}"
                + "@media not print and (min-width:10in){p{color:blue}}"
                + "@media (min-width:60em) and (max-height:30rem){p{font-weight:bold}}"
                + "</style><p>Text</p>";
        HtmlSdmReader reader = new HtmlSdmReader();
        SdmDocument doc = reader.read(html, null, options);
        Run run = (Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0);
        assertEquals(0xFF008000, run.getStyle().getColor());
        assertEquals("300pt 600pt", doc.getMetadata().getCustom().get("css-page-size"));
        assertEquals("12pt", doc.getMetadata().getCustom().get("css-page-margin-top"));
        assertTrue(reader.getReport().getUnsupportedCss().isEmpty());
    }

    @Test void viewportDependentLinkAndImportSelectResources() {
        List<String> loaded = new ArrayList<>();
        HtmlReadOptions options = new HtmlReadOptions();
        options.setMediaSize(600, 800);
        options.setResourceLoader(uri -> {
            loaded.add(uri);
            String css = uri.equals("main.css") ? "@import 'wide.css' (min-width:800px);" : "p{color:green}";
            return new LoadOptions.ResourceLoadingResult(css.getBytes(StandardCharsets.UTF_8));
        });
        String html = "<link rel='stylesheet' media='(orientation:portrait)' href='main.css'>"
                + "<link rel='stylesheet' media='(min-width:801px)' href='no.css'><p>Text</p>";
        SdmDocument doc = new HtmlSdmReader().read(html, null, options);
        assertEquals(List.of("main.css", "wide.css"), loaded);
        assertEquals(0xFF008000, ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle().getColor());
    }

    @Test void unsupportedFeaturesRemainIndeterminateWhenNegated() {
        String html = "<style>p{color:red}@media not (device-width:800px){p{color:green}}"
                + "@media (width:10vw){p{color:blue}}</style><p>Text</p>";
        HtmlSdmReader reader = new HtmlSdmReader();
        SdmDocument doc = reader.read(html, null, new HtmlReadOptions());
        assertEquals(0xFFFF0000, ((Run) ((Paragraph) doc.getChildren().get(0)).getInline().get(0)).getStyle().getColor());
        assertTrue(reader.getReport().getUnsupportedCss().stream().anyMatch(s -> s.contains("device-width")));
        assertTrue(reader.getReport().getUnsupportedCss().stream().anyMatch(s -> s.contains("10vw")));
    }
}
