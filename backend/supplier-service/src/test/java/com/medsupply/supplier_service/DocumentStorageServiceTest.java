package com.medsupply.supplier_service;

import com.medsupply.supplier_service.exception.DocumentValidationException;
import com.medsupply.supplier_service.service.DocumentStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentStorageServiceTest {

    @TempDir
    Path tempDir;

    private DocumentStorageService storageService;

    @BeforeEach
    void setUp() {
        storageService = new DocumentStorageService(tempDir.toString(), 64);
    }

    @Test
    void storesPdfWithRandomFilenameAndChecksum() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "license.pdf", "application/pdf",
                "%PDF-1.4 test document".getBytes(StandardCharsets.UTF_8));

        DocumentStorageService.StoredDocument stored = storageService.store(file);

        assertThat(stored.storageKey()).endsWith(".pdf");
        assertThat(stored.storageKey()).doesNotContain("license");
        assertThat(stored.storageKey()).doesNotContain(tempDir.toString());
        assertThat(stored.sha256()).hasSize(64);
        assertThat(storageService.read(stored.storageKey(), stored.sha256()))
                .isEqualTo(file.getBytes());
    }

    @Test
    void rejectsExecutablePayloadDisguisedAsPdf() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "invoice.pdf", "application/pdf",
                "MZ\u0000\u0000 executable".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> storageService.store(file))
                .isInstanceOf(DocumentValidationException.class)
                .hasMessageContaining("do not match");
    }

    @Test
    void rejectsOversizedDocumentWithPayloadTooLarge() {
        byte[] bytes = ("%PDF-" + "x".repeat(100)).getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file", "large.pdf", "application/pdf", bytes);

        assertThatThrownBy(() -> storageService.store(file))
                .isInstanceOfSatisfying(DocumentValidationException.class,
                        ex -> assertThat(ex.isPayloadTooLarge()).isTrue());
    }

    @Test
    void rejectsUnsupportedMimeType() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "script.sh", "application/x-sh",
                "#!/bin/sh".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> storageService.store(file))
                .isInstanceOf(DocumentValidationException.class)
                .hasMessageContaining("Unsupported document type");
    }

    @Test
    void rejectsTraversalStorageKeys() {
        assertThatThrownBy(() -> storageService.resolveStorageKey("../escape.pdf"))
                .isInstanceOf(DocumentValidationException.class);
    }

    @Test
    void readRejectsChecksumMismatch() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "image.png", "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3});
        DocumentStorageService.StoredDocument stored = storageService.store(file);

        assertThatThrownBy(() -> storageService.read(stored.storageKey(), "0".repeat(64)))
                .isInstanceOf(DocumentValidationException.class)
                .hasMessageContaining("integrity");
    }
}
