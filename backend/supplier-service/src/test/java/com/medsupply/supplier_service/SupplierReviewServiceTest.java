package com.medsupply.supplier_service;

import com.medsupply.supplier_service.dto.response.ComplianceChecklistResponse;
import com.medsupply.supplier_service.dto.response.SupplierDocumentResponse;
import com.medsupply.supplier_service.dto.response.SupplierProfileResponse;
import com.medsupply.supplier_service.entity.DocumentStatus;
import com.medsupply.supplier_service.entity.DocumentType;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.SupplierDocument;
import com.medsupply.supplier_service.entity.SupplierStatus;
import com.medsupply.supplier_service.exception.ComplianceIncompleteException;
import com.medsupply.supplier_service.exception.ForbiddenOperationException;
import com.medsupply.supplier_service.exception.InvalidStatusTransitionException;
import com.medsupply.supplier_service.repository.SupplierDocumentRepository;
import com.medsupply.supplier_service.repository.SupplierRepository;
import com.medsupply.supplier_service.repository.SupplierReviewAuditRepository;
import com.medsupply.supplier_service.security.RequestIdentity;
import com.medsupply.supplier_service.service.ComplianceReadinessService;
import com.medsupply.supplier_service.service.SupplierReviewService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupplierReviewServiceTest {

    @Mock
    private SupplierRepository supplierRepository;

    @Mock
    private SupplierDocumentRepository supplierDocumentRepository;

    @Mock
    private SupplierReviewAuditRepository supplierReviewAuditRepository;

    @Mock
    private ComplianceReadinessService complianceReadinessService;

    private SupplierReviewService service;
    private RequestIdentity officer;
    private Supplier supplier;

    @BeforeEach
    void setUp() {
        service = new SupplierReviewService(
                supplierRepository, supplierDocumentRepository,
                supplierReviewAuditRepository, complianceReadinessService);
        officer = new RequestIdentity(UUID.randomUUID(), "COMPLIANCE_OFFICER", "officer@medsupply.io");
        supplier = new Supplier(UUID.randomUUID());
        supplier.setId(UUID.randomUUID());
        supplier.setLegalBusinessName("Acme Medical");
        supplier.setCompletionPercentage(100);
        supplier.setStatus(SupplierStatus.SUBMITTED);
        supplier.setSubmittedAt(LocalDateTime.now());
    }

    @Test
    void approveBlockedWhenMandatoryDocumentsNotApproved() {
        when(supplierRepository.findById(supplier.getId())).thenReturn(Optional.of(supplier));
        when(complianceReadinessService.computeChecklist(supplier))
                .thenReturn(checklist(false));

        assertThatThrownBy(() -> service.approve(officer, supplier.getId()))
                .isInstanceOf(ComplianceIncompleteException.class)
                .hasMessageContaining("LICENSE");
        verify(supplierRepository, never()).save(any());
    }

    @Test
    void approveSetsApprovedStatusAndTimestamp() {
        when(supplierRepository.findById(supplier.getId())).thenReturn(Optional.of(supplier));
        when(complianceReadinessService.computeChecklist(supplier)).thenReturn(checklist(true));
        when(supplierRepository.save(any(Supplier.class))).thenAnswer(i -> i.getArgument(0));

        SupplierProfileResponse response = service.approve(officer, supplier.getId());

        assertThat(response.status()).isEqualTo(SupplierStatus.APPROVED);
        assertThat(response.approvedAt()).isNotNull();
        verify(supplierReviewAuditRepository).save(any());
    }

    @Test
    void requestChangesStoresReasonAndStatus() {
        when(supplierRepository.findById(supplier.getId())).thenReturn(Optional.of(supplier));
        when(supplierRepository.save(any(Supplier.class))).thenAnswer(i -> i.getArgument(0));

        SupplierProfileResponse response = service.requestChanges(
                officer, supplier.getId(), "DEA certificate is unreadable");

        assertThat(response.status()).isEqualTo(SupplierStatus.CHANGES_REQUESTED);
        assertThat(response.reviewerReason()).isEqualTo("DEA certificate is unreadable");
    }

    @Test
    void requestChangesRequiresNonBlankReason() {
        when(supplierRepository.findById(supplier.getId())).thenReturn(Optional.of(supplier));

        assertThatThrownBy(() -> service.requestChanges(officer, supplier.getId(), "  "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nonReviewerCannotApprove() {
        RequestIdentity supplierUser = new RequestIdentity(
                UUID.randomUUID(), "SUPPLIER", "sup@acme.example");

        assertThatThrownBy(() -> service.approve(supplierUser, supplier.getId()))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void approveDocumentRejectsNonPendingDocument() {
        SupplierDocument document = pendingDocument();
        document.setStatus(DocumentStatus.APPROVED);
        when(supplierDocumentRepository.findByIdAndSupplierId(document.getId(), supplier.getId()))
                .thenReturn(Optional.of(document));

        assertThatThrownBy(() -> service.approveDocument(
                officer, supplier.getId(), document.getId()))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void rejectDocumentStoresReviewerMetadata() {
        SupplierDocument document = pendingDocument();
        when(supplierDocumentRepository.findByIdAndSupplierId(document.getId(), supplier.getId()))
                .thenReturn(Optional.of(document));
        when(supplierDocumentRepository.save(any(SupplierDocument.class)))
                .thenAnswer(i -> i.getArgument(0));

        SupplierDocumentResponse response = service.rejectDocument(
                officer, supplier.getId(), document.getId(), "Expired license");

        assertThat(response.status()).isEqualTo(DocumentStatus.REJECTED);
        assertThat(response.reviewerReason()).isEqualTo("Expired license");
        assertThat(response.reviewedAt()).isNotNull();
    }

    @Test
    void getReviewTransitionsSubmittedToUnderReview() {
        when(supplierRepository.findById(supplier.getId())).thenReturn(Optional.of(supplier));
        when(supplierRepository.save(any(Supplier.class))).thenAnswer(i -> i.getArgument(0));
        when(supplierDocumentRepository.findBySupplierIdOrderByUploadedAtDesc(supplier.getId()))
                .thenReturn(List.of());
        when(complianceReadinessService.computeChecklist(supplier)).thenReturn(checklist(false));

        service.getReview(officer, supplier.getId());

        assertThat(supplier.getStatus()).isEqualTo(SupplierStatus.UNDER_REVIEW);
    }

    private SupplierDocument pendingDocument() {
        SupplierDocument document = new SupplierDocument(
                supplier.getId(), DocumentType.DEA_REGISTRATION, null, "DEA-1",
                LocalDate.now().minusMonths(1), LocalDate.now().plusMonths(11),
                "dea.pdf", "dea.pdf", "application/pdf", 10, "d".repeat(64));
        document.setId(UUID.randomUUID());
        document.setUploadedAt(LocalDateTime.now());
        return document;
    }

    private ComplianceChecklistResponse checklist(boolean ready) {
        return new ComplianceChecklistResponse(
                supplier.getId(), supplier.getStatus(), 100, ready,
                ready ? List.of() : List.of("LICENSE"),
                List.of(), LocalDateTime.now());
    }
}
