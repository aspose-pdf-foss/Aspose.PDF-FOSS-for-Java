package org.aspose.pdf.sdm.html;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.aspose.pdf.Document;
import org.aspose.pdf.HtmlSaveOptions;
import org.aspose.pdf.HtmlOutputMode;
import org.aspose.pdf.engine.pdfobjects.PdfArray;
import org.aspose.pdf.engine.pdfobjects.PdfBase;
import org.aspose.pdf.engine.pdfobjects.PdfDictionary;
import org.aspose.pdf.engine.pdfobjects.PdfObjectReference;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Selected-page projection preserves only that page's AcroForm widgets. */
class StructuralHtmlSelectedPageFormTest {
    @Test
    void selectedPagePreservesOneWidgetOfSharedFieldWithoutOtherPages() throws Exception {
        ByteArrayOutputStream saved = new ByteArrayOutputStream();
        try (Document original = new Document(new ByteArrayInputStream(formPdf()))) {
            original.save(saved);
        }
        try (Document source = new Document(new ByteArrayInputStream(saved.toByteArray()))) {
            PdfDictionary acroForm = source.getCatalog().getDictionary("AcroForm");
            assertNotNull(acroForm);
            PdfArray fields = acroForm.getArray("Fields");
            assertNotNull(fields);
            PdfBase first = fields.get(0);
            if (first instanceof PdfObjectReference) first = ((PdfObjectReference) first).dereference();
            assertTrue(first instanceof PdfDictionary);
            PdfArray sharedWidgets = ((PdfDictionary) first).getArray("Kids");
            assertNotNull(sharedWidgets);
            assertEquals(2, sharedWidgets.size(), "saved AcroForm must retain both widgets");
            HtmlSaveOptions options = new HtmlSaveOptions();
            options.setStructuralHeuristics(false);
            options.setRasterizeVectorGraphics(false);

            String page3 = StructuralHtmlPipeline.toHtml(source, options, 3);
            assertTrue(page3.contains("ThirdPageMarker"));
            assertFalse(page3.contains("FirstPageMarker"));
            assertFalse(page3.contains("SecondPageMarker"));
            assertEquals(1, occurrences(page3, "name=\"shared\""));
            assertTrue(page3.contains("value=\"shared-value\""));
            assertFalse(page3.contains("name=\"other\""));

            String page2 = StructuralHtmlPipeline.toHtml(source, options, 2);
            assertTrue(page2.contains("SecondPageMarker"));
            assertFalse(page2.contains("FirstPageMarker"));
            assertFalse(page2.contains("ThirdPageMarker"));
            assertEquals(1, occurrences(page2, "name=\"other\""));
            assertTrue(page2.contains("value=\"other-value\""));
            assertFalse(page2.contains("name=\"shared\""));

            assertEquals(3, source.getPages().size());
            for (int page = 1; page <= 3; page++) {
                assertEquals(1, source.getPages().get(page).getAnnotations().size());
                assertNull(source.getPages().get(page).getAnnotations().get(1).getPdfDictionary().get("P"),
                        "the fixture uses /Annots rather than widget /P for page membership");
            }
        }
    }

    @Test
    void publicSaveProjectsSelectedFormAndUsesSelectedPageDimensions() throws Exception {
        try (Document source = new Document(new ByteArrayInputStream(formPdf()))) {
            HtmlSaveOptions options = structuralOptions();
            options.setExplicitListOfSavedPages(new int[] {3});
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            source.save(output, options);
            String html = output.toString(StandardCharsets.UTF_8);
            assertSelectedPage(html, "ThirdPageMarker", "shared", "shared-value",
                    "FirstPageMarker", "SecondPageMarker", "other");
            // The selected page is 900pt wide, while page 1 is 612pt wide.
            // All four text lines start at x=50 and end before x=250.
            java.util.regex.Matcher padding = java.util.regex.Pattern.compile(
                    "padding:([0-9.]+)pt ([0-9.]+)pt [0-9.]+pt ([0-9.]+)pt !important")
                    .matcher(html);
            assertTrue(padding.find(), "body padding should reflect the selected page's text geometry");
            double right = Double.parseDouble(padding.group(2));
            assertTrue(right > 650 && right < 850, "right padding must use the 900pt page: " + right);
            assertEquals(50.0, Double.parseDouble(padding.group(3)), 1.0);
        }
    }

    @Test
    void splitCallbackProjectsEachSelectedPageAndItsOwnWidgets() throws Exception {
        try (Document source = new Document(new ByteArrayInputStream(formPdf()))) {
            HtmlSaveOptions options = structuralOptions();
            options.setExplicitListOfSavedPages(new int[] {3, 2});
            options.setSplitIntoPages(true);
            List<String> pages = new ArrayList<>();
            List<Integer> htmlNumbers = new ArrayList<>();
            List<Integer> pdfNumbers = new ArrayList<>();
            options.setCustomHtmlSavingStrategy(new HtmlSaveOptions.HtmlPageMarkupSavingStrategy() {
                public void invoke(HtmlSaveOptions.HtmlPageMarkupSavingInfo info) {
                    try {
                        pages.add(new String(info.getContentStream().readAllBytes(), StandardCharsets.UTF_8));
                    } catch (java.io.IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                    htmlNumbers.add(info.getHtmlHostPageNumber());
                    pdfNumbers.add(info.getPdfHostPageNumber());
                }
            });
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            source.save(output, options);
            assertEquals(List.of(1, 2), htmlNumbers);
            assertEquals(List.of(3, 2), pdfNumbers);
            assertEquals(2, pages.size());
            assertSelectedPage(pages.get(0), "ThirdPageMarker", "shared", "shared-value",
                    "FirstPageMarker", "SecondPageMarker", "other");
            assertSelectedPage(pages.get(1), "SecondPageMarker", "other", "other-value",
                    "FirstPageMarker", "ThirdPageMarker", "shared");
            assertEquals(0, output.size());
        }
    }

    @Test
    void selectedPageOfXfaFormIsExplicitlyRejected() throws Exception {
        try (Document source = new Document(new ByteArrayInputStream(formPdf(true)))) {
            assertNotNull(source.getCatalog().getDictionary("AcroForm").get("XFA"));
            HtmlSaveOptions options = structuralOptions();
            options.setExplicitListOfSavedPages(new int[] {3});
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            UnsupportedOperationException failure = assertThrows(UnsupportedOperationException.class,
                    () -> source.save(output, options));
            assertTrue(failure.getMessage().contains("XFA"));
            assertEquals(0, output.size());
        }
    }

    private static HtmlSaveOptions structuralOptions() {
        HtmlSaveOptions options = new HtmlSaveOptions();
        options.setOutputMode(HtmlOutputMode.STRUCTURAL);
        options.setStructuralHeuristics(false);
        options.setRasterizeVectorGraphics(false);
        options.setSuppressRunningHeadersFooters(false);
        return options;
    }

    private static void assertSelectedPage(String html, String marker, String name, String value,
                                           String excluded1, String excluded2, String excludedField) {
        assertTrue(html.contains(marker));
        assertFalse(html.contains(excluded1));
        assertFalse(html.contains(excluded2));
        assertEquals(1, occurrences(html, "name=\"" + name + "\""));
        assertTrue(html.contains("value=\"" + value + "\""));
        assertFalse(html.contains("name=\"" + excludedField + "\""));
    }

    private static int occurrences(String text, String part) {
        int count = 0;
        for (int at = 0; (at = text.indexOf(part, at)) >= 0; at += part.length()) count++;
        return count;
    }

    /** An AcroForm field with /Kids widgets on pages 1 and 3; no widget has /P. */
    private static byte[] formPdf() throws Exception {
        return formPdf(false);
    }

    private static byte[] formPdf(boolean xfa) throws Exception {
        List<String> objects = new ArrayList<>();
        objects.add("<< /Type /Catalog /Pages 2 0 R /AcroForm 6 0 R >>");
        objects.add("<< /Type /Pages /Count 3 /Kids [3 0 R 4 0 R 5 0 R] >>");
        objects.add(page("8 0 R", "11 0 R"));
        objects.add(page("10 0 R", "12 0 R"));
        objects.add(page("9 0 R", "13 0 R").replace("612 792", "900 792"));
        objects.add("<< /Fields [7 0 R 10 0 R]" + (xfa ? " /XFA [(template) 15 0 R]" : "") + " >>");
        objects.add("<< /FT /Tx /T (shared) /V (shared-value) /Kids [8 0 R 9 0 R] >>");
        objects.add("<< /Type /Annot /Subtype /Widget /Rect [50 650 180 675] /Parent 7 0 R >>");
        objects.add("<< /Type /Annot /Subtype /Widget /Rect [50 650 180 675] /Parent 7 0 R >>");
        objects.add("<< /Type /Annot /Subtype /Widget /Rect [50 650 180 675] /FT /Tx /T (other) /V (other-value) >>");
        objects.add(content("FirstPageMarker"));
        objects.add(content("SecondPageMarker"));
        objects.add(content("ThirdPageMarker", "ThirdLineTwo", "ThirdLineThree", "ThirdLineFour"));
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
        if (xfa) objects.add("<< /Length 11 >>\nstream\n<template/>\nendstream");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        write(out, "%PDF-1.7\n");
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(out.size());
            write(out, (i + 1) + " 0 obj\n" + objects.get(i) + "\nendobj\n");
        }
        int xref = out.size();
        write(out, "xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n");
        for (int offset : offsets) write(out, String.format(java.util.Locale.ROOT, "%010d 00000 n \n", offset));
        write(out, "trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n");
        return out.toByteArray();
    }

    private static String page(String annot, String contents) {
        return "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792]"
                + " /Resources << /Font << /F1 14 0 R >> >> /Contents " + contents
                + " /Annots [" + annot + "] >>";
    }

    private static String content(String... lines) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            builder.append("BT /F1 12 Tf 50 ").append(720 - i * 40)
                    .append(" Td (").append(lines[i]).append(") Tj ET\n");
        }
        String stream = builder.toString();
        return "<< /Length " + stream.getBytes(StandardCharsets.ISO_8859_1).length
                + " >>\nstream\n" + stream + "endstream";
    }

    private static void write(ByteArrayOutputStream out, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.ISO_8859_1);
        out.write(bytes, 0, bytes.length);
    }
}
