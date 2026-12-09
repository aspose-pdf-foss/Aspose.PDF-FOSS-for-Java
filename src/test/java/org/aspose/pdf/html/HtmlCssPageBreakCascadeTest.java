package org.aspose.pdf.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlLoadOptions;
import org.aspose.pdf.text.TextFragmentAbsorber;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HtmlCssPageBreakCascadeTest {
    private Document document(String css, String body) throws Exception {
        String html = "<style>@page{size:200pt 200pt;margin:10pt}" + css + "</style>" + body;
        HtmlLoadOptions options = new HtmlLoadOptions();
        options.setPriorityCssPageRule(true);
        return new Document(new ByteArrayInputStream(html.getBytes(StandardCharsets.UTF_8)), options);
    }

    private void assertPageHas(Document doc, int page, String text) throws Exception {
        TextFragmentAbsorber absorber = new TextFragmentAbsorber(text);
        absorber.visit(doc.getPages().get(page));
        assertEquals(1, absorber.getTextFragments().size(), text);
    }

    @Test void legacyAndModernBeforeDeclarationsShareSourceOrder() throws Exception {
        for (String rule : new String[] {
                "page-break-before:always;break-before:auto",
                "break-before:page;page-break-before:auto"}) {
            try (Document doc = document(".target{" + rule + "}", "<p>First</p><p class='target'>Second</p>")) {
                assertEquals(1, doc.getPages().size());
                assertPageHas(doc, 1, "First"); assertPageHas(doc, 1, "Second");
            }
        }
        for (String rule : new String[] {
                "break-before:auto;page-break-before:always",
                "page-break-before:auto;break-before:page"}) {
            try (Document doc = document(".target{" + rule + "}", "<p>First</p><p class='target'>Second</p>")) {
                assertEquals(2, doc.getPages().size());
                assertPageHas(doc, 1, "First"); assertPageHas(doc, 2, "Second");
            }
        }
    }

    @Test void importantAndSpecificityApplyAcrossAliases() throws Exception {
        String css = ".target{page-break-before:always!important}#target{break-before:auto}";
        String body = "<p>First</p><p id='target' class='target' style='break-before:auto'>Second</p>";
        try (Document doc = document(css, body)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(); doc.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                assertEquals(2, reopened.getPages().size());
                assertEquals(200, reopened.getPages().get(1).getPageRect(true).getWidth(), .01);
                assertPageHas(reopened, 1, "First"); assertPageHas(reopened, 2, "Second");
            }
        }
        try (Document doc = document(".target{break-before:page} #target{page-break-before:auto!important}", body)) {
            assertEquals(1, doc.getPages().size());
        }
    }

    @Test void afterAliasesRespectCascadeWithoutCreatingTrailingBlankPages() throws Exception {
        try (Document doc = document(".a{page-break-after:always;break-after:auto}",
                "<p class='a'>First</p><p>Second</p>")) {
            assertEquals(1, doc.getPages().size());
        }
        try (Document doc = document(".a{break-after:auto;page-break-after:always}",
                "<p class='a'>First</p><p>Second</p>")) {
            assertEquals(2, doc.getPages().size());
            assertPageHas(doc, 1, "First"); assertPageHas(doc, 2, "Second");
        }
        try (Document doc = document(".a{break-after:page}", "<p class='a'>First</p>")) {
            assertEquals(1, doc.getPages().size());
        }
    }

    @Test void horizontalRuleForcesBreakAfterIt() throws Exception {
        try (Document doc = document("", "<p>First</p><hr style='page-break-after:always'><p>Second</p>")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            doc.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                assertEquals(2, reopened.getPages().size());
                assertPageHas(reopened, 1, "First");
                assertPageHas(reopened, 2, "Second");
            }
        }
    }

    @Test void invalidValuesDoNotCancelAnEarlierForcedBreak() throws Exception {
        try (Document doc = document(".target{break-before:page;page-break-before:not-a-value}",
                "<p>First</p><p class='target'>Second</p>")) {
            assertEquals(2, doc.getPages().size());
            assertPageHas(doc, 1, "First"); assertPageHas(doc, 2, "Second");
        }
    }

    @Test void absoluteBlockDoesNotConsumePendingOrCreateItsOwnBreak() throws Exception {
        String body = "<p style='break-after:page'>First</p>"
                + "<div style='position:absolute;top:10pt;break-before:page'>Overlay</div><p>Second</p>";
        try (Document doc = document("", body)) {
            assertEquals(2, doc.getPages().size());
            assertPageHas(doc, 1, "First"); assertPageHas(doc, 1, "Overlay");
            assertPageHas(doc, 2, "Second");
        }
        try (Document doc = document("", "<p>First</p>"
                + "<div style='position:absolute;top:10pt;break-before:page'>Overlay</div><p>Second</p>")) {
            assertEquals(1, doc.getPages().size());
            assertPageHas(doc, 1, "First"); assertPageHas(doc, 1, "Overlay"); assertPageHas(doc, 1, "Second");
        }
    }

    @Test void avoidInsideKeepsFittingParagraphTogetherAfterPdfRoundTrip() throws Exception {
        String words = "StartMarker alpha beta gamma delta epsilon zeta eta theta iota kappa lambda EndMarker";
        String css = "p{font-size:10pt}.spacer{height:155pt}.target{break-inside:avoid-page}";
        String body = "<div class='spacer'>First</div><p class='target'>" + words + "</p><p>After</p>";
        try (Document doc = document(css, body)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(); doc.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                assertEquals(2, reopened.getPages().size());
                assertPageHas(reopened, 1, "First");
                assertPageHas(reopened, 2, "StartMarker"); assertPageHas(reopened, 2, "EndMarker");
                assertPageHas(reopened, 2, "After");
                TextFragmentAbsorber absent = new TextFragmentAbsorber("StartMarker");
                absent.visit(reopened.getPages().get(1)); assertEquals(0, absent.getTextFragments().size());
            }
        }
    }

    @Test void insideAliasesRespectImportantAndAutoOverrides() throws Exception {
        String words = "StartMarker alpha beta gamma delta epsilon zeta eta theta iota kappa lambda EndMarker";
        String body = "<div class='spacer'>First</div><p id='target' class='target'>" + words + "</p>";
        String base = "p{font-size:10pt}.spacer{height:155pt}";
        try (Document doc = document(base + ".target{page-break-inside:avoid!important}"
                + "#target{break-inside:auto}", body)) {
            assertEquals(2, doc.getPages().size());
            assertPageHas(doc, 2, "StartMarker"); assertPageHas(doc, 2, "EndMarker");
        }
        try (Document doc = document(base + ".target{page-break-inside:avoid;break-inside:auto}", body)) {
            assertEquals(2, doc.getPages().size());
            assertPageHas(doc, 1, "StartMarker"); assertPageHas(doc, 2, "EndMarker");
        }
    }

    @Test void oversizedAvoidParagraphStillSplitsWithoutDuplicatingText() throws Exception {
        String words = "StartMarker " + "alpha beta gamma delta ".repeat(45) + "EndMarker";
        String body = "<div class='spacer'>First</div><p class='target'>" + words + "</p>";
        try (Document doc = document("p{font-size:10pt}.spacer{height:155pt}.target{break-inside:avoid}", body)) {
            assertTrue(doc.getPages().size() > 2);
            int starts = 0, ends = 0;
            for (int page = 1; page <= doc.getPages().size(); page++) {
                TextFragmentAbsorber start = new TextFragmentAbsorber("StartMarker"); start.visit(doc.getPages().get(page));
                TextFragmentAbsorber end = new TextFragmentAbsorber("EndMarker"); end.visit(doc.getPages().get(page));
                starts += start.getTextFragments().size(); ends += end.getTextFragments().size();
            }
            assertPageHas(doc, 1, "StartMarker");
            assertEquals(1, starts); assertEquals(1, ends);
        }
    }

    @Test void mixedStyleParagraphAvoidsBreakAndPreservesRunsAfterRoundTrip() throws Exception {
        String words = "StartMarker alpha <strong>beta gamma delta epsilon</strong> zeta eta "
                + "<span style='font-size:16pt;color:green'>LargeMarker</span> theta iota EndMarker";
        String body = "<div class='spacer'>First</div><p class='target'>" + words + "</p><p>After</p>";
        String css = "p{font-size:10pt}.spacer{height:155pt}.target{break-inside:avoid}";
        try (Document doc = document(css, body)) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(); doc.save(bytes);
            try (Document reopened = new Document(new ByteArrayInputStream(bytes.toByteArray()))) {
                assertEquals(2, reopened.getPages().size());
                assertPageHas(reopened, 1, "First"); assertPageHas(reopened, 2, "StartMarker");
                assertPageHas(reopened, 2, "LargeMarker"); assertPageHas(reopened, 2, "EndMarker");
                assertPageHas(reopened, 2, "After");
                TextFragmentAbsorber absent = new TextFragmentAbsorber("StartMarker");
                absent.visit(reopened.getPages().get(1)); assertEquals(0, absent.getTextFragments().size());
            }
        }
        try (Document doc = document(css + ".target{break-inside:auto}", body)) {
            assertEquals(2, doc.getPages().size());
            assertPageHas(doc, 1, "StartMarker"); assertPageHas(doc, 2, "EndMarker");
        }
    }

    @Test void oversizedMixedStyleParagraphMakesProgressWithoutDuplicateMarkers() throws Exception {
        String body = "<div class='spacer'>First</div><p class='target'>StartMarker <strong>"
                + "alpha beta gamma delta ".repeat(45) + "</strong> EndMarker</p>";
        try (Document doc = document("p{font-size:10pt}.spacer{height:155pt}.target{break-inside:avoid}", body)) {
            assertTrue(doc.getPages().size() > 2);
            int starts = 0, ends = 0;
            for (int page = 1; page <= doc.getPages().size(); page++) {
                TextFragmentAbsorber start = new TextFragmentAbsorber("StartMarker"); start.visit(doc.getPages().get(page));
                TextFragmentAbsorber end = new TextFragmentAbsorber("EndMarker"); end.visit(doc.getPages().get(page));
                starts += start.getTextFragments().size(); ends += end.getTextFragments().size();
            }
            assertPageHas(doc, 1, "StartMarker");
            assertEquals(1, starts); assertEquals(1, ends);
        }
    }
}
