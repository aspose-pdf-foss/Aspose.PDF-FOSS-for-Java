package org.aspose.pdf.tests;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.aspose.pdf.Document;
import org.aspose.pdf.DocSaveOptions;
import org.aspose.pdf.Page;
import org.aspose.pdf.SaveFormat;
import org.aspose.pdf.SaveOptions;
import org.aspose.pdf.text.Position;
import org.aspose.pdf.text.TextBuilder;
import org.aspose.pdf.text.TextFragment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Contract tests for exhaustive SaveFormat dispatch. */
class SaveFormatContractTest {

    @Test
    void xmlDoesNotSilentlyBecomePdf() throws Exception {
        Path output = Files.createTempFile("save-format-xml", ".xml");
        Files.delete(output);
        try (Document doc = sample()) {
            assertThrows(UnsupportedOperationException.class, () -> doc.save(output.toString(), SaveFormat.Xml));
        }
        assertTrue(!Files.exists(output), "unsupported format must not create a file");
    }

    @ParameterizedTest(name = "stream {0}")
    @MethodSource("formats")
    void everyEnumValueIsEitherCorrectOrExplicitlyUnsupported(SaveFormat format, boolean supported)
            throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        if (!supported) {
            assertThrows(UnsupportedOperationException.class, () -> {
                try (Document doc = sample()) {
                    doc.save(output, format);
                } catch (UnsupportedOperationException expected) {
                    throw expected;
                } catch (IOException other) {
                    throw new AssertionError(other);
                }
            });
            assertEquals(0, output.size(), "unsupported format must not touch the stream");
            return;
        }
        try (Document doc = sample()) {
            doc.save(output, format);
        }
        assertMagic(format, output.toByteArray());
    }

    @ParameterizedTest(name = "file {0}")
    @MethodSource("formats")
    void fileDispatchHasCorrectSignatureOrLeavesNoFile(SaveFormat format, boolean supported, @TempDir Path dir)
            throws Exception {
        Path output = dir.resolve("result.out");
        if (!supported) {
            assertThrows(UnsupportedOperationException.class, () -> {
                try (Document doc = sample()) {
                    doc.save(output.toString(), format);
                } catch (UnsupportedOperationException expected) {
                    throw expected;
                } catch (IOException other) {
                    throw new AssertionError(other);
                }
            });
            assertTrue(!Files.exists(output), "unsupported format must not create a file");
            return;
        }
        try (Document doc = sample()) {
            doc.save(output.toString(), format);
        }
        assertMagic(format, Files.readAllBytes(output));
    }

    @Test
    void nullFormatAndOptionsAreNotAmbiguous() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document doc = sample()) {
            assertThrows(IllegalArgumentException.class, () -> {
                try {
                    doc.save(output, (SaveFormat) null);
                } catch (IllegalArgumentException expected) {
                    throw expected;
                } catch (IOException other) {
                    throw new AssertionError(other);
                }
            });
            assertEquals(0, output.size());
        }
    }

    @Test
    void genericUnsupportedOptionsLeaveExistingTargetsUntouched(@TempDir Path dir) throws Exception {
        SaveOptions xml = new SaveOptions() {
            @Override
            public SaveFormat getSaveFormat() {
                return SaveFormat.Xml;
            }
        };
        byte[] marker = "existing target".getBytes(StandardCharsets.UTF_8);
        Path output = dir.resolve("existing.xml");
        Files.write(output, marker);
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        stream.write(marker);
        try (Document doc = sample()) {
            assertThrows(UnsupportedOperationException.class, () -> doc.save(output.toString(), xml));
            assertThrows(UnsupportedOperationException.class, () -> doc.save(stream, xml));
        }
        assertArrayEquals(marker, Files.readAllBytes(output));
        assertArrayEquals(marker, stream.toByteArray());
    }

    @Test
    void binaryWordOptionIsRejectedBeforeWriting() throws Exception {
        DocSaveOptions options = new DocSaveOptions();
        options.setFormat(DocSaveOptions.DocFormat.Doc);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (Document doc = sample()) {
            assertThrows(UnsupportedOperationException.class, () -> doc.save(output, options));
        }
        assertEquals(0, output.size());
    }

    private static Stream<Arguments> formats() {
        return Stream.of(
                Arguments.of(SaveFormat.Pdf, true),
                Arguments.of(SaveFormat.Html, true),
                Arguments.of(SaveFormat.DocX, true),
                Arguments.of(SaveFormat.Doc, false),
                Arguments.of(SaveFormat.Xml, false),
                Arguments.of(SaveFormat.Xlsx, true),
                Arguments.of(SaveFormat.Excel, true),
                Arguments.of(SaveFormat.Markdown, true));
    }

    private static Document sample() throws IOException {
        Document doc = new Document();
        Page page = doc.getPages().add();
        TextFragment text = new TextFragment("SaveFormat contract probe");
        text.setPosition(new Position(72, 700));
        new TextBuilder(page).appendText(text);
        return doc;
    }

    private static void assertMagic(SaveFormat format, byte[] bytes) throws IOException {
        assertTrue(bytes.length > 0, format + " must produce non-empty output");
        switch (format) {
            case Pdf:
                assertTrue(startsWith(bytes, "%PDF-"), "expected PDF signature");
                break;
            case DocX:
            case Xlsx:
            case Excel:
                assertTrue(startsWith(bytes, "PK\u0003\u0004"), "expected OOXML ZIP signature");
                break;
            case Html:
                String html = new String(bytes, StandardCharsets.UTF_8).toLowerCase();
                assertTrue(html.contains("<html") || html.contains("<!doctype"), "expected HTML output");
                break;
            case Markdown:
                assertTrue(new String(bytes, StandardCharsets.UTF_8).contains("SaveFormat contract probe"),
                        "expected Markdown text");
                break;
            default:
                throw new AssertionError("unexpected supported format: " + format);
        }
    }

    private static boolean startsWith(byte[] bytes, String signature) {
        byte[] expected = signature.getBytes(StandardCharsets.ISO_8859_1);
        if (bytes.length < expected.length) return false;
        for (int i = 0; i < expected.length; i++) {
            if (bytes[i] != expected[i]) return false;
        }
        return true;
    }
}
