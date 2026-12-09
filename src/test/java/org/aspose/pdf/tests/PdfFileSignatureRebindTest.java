package org.aspose.pdf.tests;

import org.aspose.pdf.Document;
import org.aspose.pdf.engine.security.signature.PdfSigner;
import org.aspose.pdf.facades.PdfFileSignature;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;

import static org.junit.jupiter.api.Assertions.*;

/** Regression tests for fail-closed PdfFileSignature rebinding. */
class PdfFileSignatureRebindTest {

    private static PrivateKey privateKey;
    private static X509Certificate certificate;

    @BeforeAll
    static void createSigningMaterial() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        privateKey = keyPair.getPrivate();
        certificate = PKCS7Test.createSelfSignedCertificate(keyPair,
                "CN=PdfFileSignature Rebind Test");
    }

    @Test
    void failedFileRebindMustNotLeaveTheOldSignatureUsable(@TempDir Path tempDir) throws Exception {
        Path signedFile = tempDir.resolve("signed-a.pdf");
        Files.write(signedFile, createSignedPdf());
        Path missingFile = tempDir.resolve("missing-b.pdf");

        try (PdfFileSignature facade = new PdfFileSignature(signedFile.toString())) {
            assertTrue(facade.verifySignature("AuditSig"),
                    "Baseline signed document must verify before rebind");

            assertThrows(IllegalStateException.class,
                    () -> facade.bindPdf(missingFile.toString()));

            assertTrue(facade.getSignNames().isEmpty(),
                    "Failed rebind must clear the previous document");
            assertFalse(facade.verifySignature("AuditSig"),
                    "Failed rebind must not verify the old document");
        }
    }

    @Test
    void failedStreamRebindMustClearBinding(@TempDir Path tempDir) throws Exception {
        Path signedFile = tempDir.resolve("signed-a.pdf");
        Files.write(signedFile, createSignedPdf());

        try (PdfFileSignature facade = new PdfFileSignature(signedFile.toString())) {
            assertThrows(IllegalStateException.class,
                    () -> facade.bindPdf(new ByteArrayInputStream(new byte[]{1, 2, 3, 4})));
            assertFalse(facade.verifySignature("AuditSig"));
            assertTrue(facade.getSignNames().isEmpty());
        }
    }

    @Test
    void successfulRebindReleasesOldOwnedDocumentAndUsesNewDocument(@TempDir Path tempDir)
            throws Exception {
        Path signedFile = tempDir.resolve("signed-a.pdf");
        Path unsignedFile = tempDir.resolve("unsigned-c.pdf");
        Files.write(signedFile, createSignedPdf());
        Files.write(unsignedFile, createUnsignedPdf());

        try (PdfFileSignature facade = new PdfFileSignature(signedFile.toString())) {
            facade.bindPdf(unsignedFile.toString());
            assertTrue(facade.getSignNames().isEmpty(),
                    "Successful rebind must expose the new unsigned document");
            assertFalse(facade.verifySignature("AuditSig"));
        }

        // On Windows this also proves the old file handle was released.
        Files.deleteIfExists(signedFile);
        Files.deleteIfExists(unsignedFile);
    }

    @Test
    void nullRebindIsExplicitAndClearsBinding(@TempDir Path tempDir) throws Exception {
        Path signedFile = tempDir.resolve("signed-a.pdf");
        Files.write(signedFile, createSignedPdf());

        try (PdfFileSignature facade = new PdfFileSignature(signedFile.toString())) {
            assertThrows(IllegalArgumentException.class,
                    () -> facade.bindPdf((String) null));
            assertThrows(IllegalArgumentException.class,
                    () -> facade.bindPdf((InputStream) null));
            assertThrows(IllegalArgumentException.class,
                    () -> facade.bindPdf((Document) null));
            assertFalse(facade.verifySignature("AuditSig"));
            assertTrue(facade.getSignNames().isEmpty());
        }
    }

    @Test
    void callerOwnedDocumentAndInputStreamAreNotClosedByFacade() throws Exception {
        byte[] unsignedPdf = createUnsignedPdf();
        Document callerDocument = new Document(new ByteArrayInputStream(unsignedPdf));
        PdfFileSignature documentFacade = new PdfFileSignature(callerDocument);
        documentFacade.close();
        assertDoesNotThrow(() -> callerDocument.getPages(),
                "Facade must not close a Document supplied by the caller");
        callerDocument.close();

        TrackingInputStream input = new TrackingInputStream(createSignedPdf());
        PdfFileSignature streamFacade = new PdfFileSignature();
        streamFacade.bindPdf(input);
        assertTrue(streamFacade.verifySignature("AuditSig"),
                "A signed caller-owned stream should remain verifiable");
        streamFacade.close();
        assertFalse(input.closed, "Facade must not close the caller-owned InputStream");
    }

    private static byte[] createUnsignedPdf() throws IOException {
        Document document = new Document();
        document.getPages().add();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        document.save(output);
        document.close();
        return output.toByteArray();
    }

    private static byte[] createSignedPdf() throws Exception {
        byte[] unsignedPdf = createUnsignedPdf();
        Document document = new Document(new ByteArrayInputStream(unsignedPdf));
        PdfSigner signer = new PdfSigner();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        signer.sign(document, "AuditSig", privateKey, certificate, null,
                "SHA-256", "Test", null, "Test", output);
        document.close();
        return output.toByteArray();
    }

    private static final class TrackingInputStream extends FilterInputStream {
        private boolean closed;

        private TrackingInputStream(byte[] bytes) {
            super(new ByteArrayInputStream(bytes));
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }
}
