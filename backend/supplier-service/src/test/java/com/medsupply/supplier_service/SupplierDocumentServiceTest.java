package com.medsupply.supplier_service;

import com.medsupply.supplier_service.dto.response.SupplierDocumentResponse;
import com.medsupply.supplier_service.entity.DocumentStatus;
import com.medsupply.supplier_service.entity.DocumentType;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.SupplierDocument;
import com.medsupply.supplier_service.entity.SupplierStatus;
import com.medsupply.supplier_service.entity.UsState;
import com.medsupply.supplier_service.exception.ForbiddenOperationException;
import com.medsupply.supplier_service.exception.InvalidStatusTransitionException;
import com.medsupply.supplier_service.repository.SupplierDocumentRepository;
import com.medsupply.supplier_service.security.RequestIdentity;
import com.medsupply.supplier_service.service.DocumentStorageService;
import com.medsupply.supplier_service.service.SupplierDocumentService;
import com.medsupply.supplier_service.service.SupplierProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupplierDocumentServiceTest {

    @Mock
    private SupplierDocumentRepository supplierDocumentRepository;

    @Mock
    private DocumentStorageService documentStorageService;

    @Mock
    private SupplierProfileService supplierProfileService;

    private SupplierDocumentService service;
    private RequestIdentity supplierIdentity;
    private Supplier supplier;

    @BeforeEach
    void setUp() {
        service = new SupplierDocumentService(
                supplierDocumentRepository, documentStorageService, supplierProfileService);
        supplierIdentity = new RequestIdentity(UUID.randomUUID(), "SUPPLIER", "sup@acme.example");
        supplier = new Supplier(supplierIdentity.userId());
        supplier.setId(UUID.randomUUID());
        supplier.setStatus(SupplierStatus.DRAFT);
    }

    @Test
    void uploadStoresMetadataWithNoFilesystemPath() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "license.pdf", "application/pdf",
                "%PDF-1.4".getBytes(StandardCharsets.UTF_8));
        when(supplierProfileService.requireSupplier(supplierIdentity)).thenReturn(supplier);
        when(documentStorageService.store(file)).thenReturn(
                new DocumentStorageService.StoredDocument(
                        "8d7f-random.pdf", "application/pdf", 9, "a".repeat(64)));
        when(supplierDocumentRepository.save(any(SupplierDocument.class)))
                .thenAnswer(invocation -> {
                    SupplierDocument document = invocation.getArgument(0);
                    document.setId(UUID.randomUUID());
                    return document;
                });

        SupplierDocumentResponse response = service.upload(
                supplierIdentity, file, DocumentType.BUSINESS_LICENSE, UsState.CA,
                "LIC-1", LocalDate.now().minusMonths(1), LocalDate.now().plusMonths(11));

        assertThat(response.status()).isEqualTo(DocumentStatus.PENDING);
        assertThat(response.sha256()).isEqualTo("a".repeat(64));
        assertThat(response.originalFilename()).isEqualTo("license.pdf");
        assertThat(response.toString()).doesNotContain("8d7f-random");
    }

    @Test
    void uploadRejectedOnceProfileIsSubmitted() {
        supplier.setStatus(SupplierStatus.SUBMITTED);
        when(supplierProfileService.requireSupplier(supplierIdentity)).thenReturn(supplier);
        MockMultipartFile file = new MockMultipartFile(
                "file", "license.pdf", "application/pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> service.upload(
                supplierIdentity, file, DocumentType.BUSINESS_LICENSE, null,
                null, null, null))
                .isInstanceOf(InvalidStatusTransitionException.class);
        verify(documentStorageService, never()).store(any());
    }

    @Test
    void anotherSupplierCannotDownloadDocument() {
        SupplierDocument document = document(supplier.getId());
        RequestIdentity otherSupplier = new RequestIdentity(
                UUID.randomUUID(), "SUPPLIER", "other@acme.example");
        Supplier other = new Supplier(otherSupplier.userId());
        other.setId(UUID.randomUUID());

        when(supplierDocumentRepository.findById(document.getId()))
                .thenReturn(Optional.of(document));
        when(supplierProfileService.findSupplierByUserId(otherSupplier.userId()))
                .thenReturn(other);

        assertThatThrownBy(() -> service.download(otherSupplier, document.getId()))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void complianceOfficerCanDownloadAnyDocument() {
        SupplierDocument document = document(supplier.getId());
        RequestIdentity officer = new RequestIdentity(
                UUID.randomUUID(), "COMPLIANCE_OFFICER", "officer@medsupply.io");
        when(supplierDocumentRepository.findById(document.getId()))
                .thenReturn(Optional.of(document));
        when(documentStorageService.read(document.getStorageKey(), document.getSha256()))
                .thenReturn("%PDF".getBytes(StandardCharsets.UTF_8));

        SupplierDocumentService.DownloadedDocument downloaded =
                service.download(officer, document.getId());

        assertThat(downloaded.content()).isEqualTo("%PDF".getBytes(StandardCharsets.UTF_8));
        assertThat(downloaded.contentType()).isEqualTo("application/pdf");
    }

    @Test
    void deleteRejectedWhenProfileApproved() {
        supplier.setStatus(SupplierStatus.APPROVED);
        when(supplierProfileService.requireSupplier(supplierIdentity)).thenReturn(supplier);

        assertThatThrownBy(() -> service.deleteMyDocument(supplierIdentity, UUID.randomUUID()))
                .isInstanceOf(InvalidStatusTransitionException.class);
        verify(supplierDocumentRepository, never()).delete(any());
    }

    private SupplierDocument document(UUID supplierId) {
        SupplierDocument document = new SupplierDocument(
                supplierId, DocumentType.BUSINESS_LICENSE, UsState.CA, "LIC-1",
                LocalDate.now().minusMonths(1), LocalDate.now().plusMonths(11),
                "license.pdf", "abc123.pdf", "application/pdf", 10, "b".repeat(64));
        document.setId(UUID.randomUUID());
        return document;
    }
}
