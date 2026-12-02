package com.medsupply.supplier_service;

import com.medsupply.supplier_service.dto.response.ComplianceChecklistResponse;
import com.medsupply.supplier_service.dto.response.RequirementRuleResponse;
import com.medsupply.supplier_service.dto.response.RequirementStatusResponse;
import com.medsupply.supplier_service.dto.response.RequirementStatusResponse.RequirementStatus;
import com.medsupply.supplier_service.entity.BusinessType;
import com.medsupply.supplier_service.entity.DocumentStatus;
import com.medsupply.supplier_service.entity.DocumentType;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.SupplierDocument;
import com.medsupply.supplier_service.entity.SupplierStatus;
import com.medsupply.supplier_service.repository.SupplierDocumentRepository;
import com.medsupply.supplier_service.service.ComplianceReadinessService;
import com.medsupply.supplier_service.service.RegulatoryRequirementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ComplianceReadinessServiceTest {

    @Mock
    private RegulatoryRequirementService regulatoryRequirementService;

    @Mock
    private SupplierDocumentRepository supplierDocumentRepository;

    private ComplianceReadinessService service;
    private Supplier supplier;

    @BeforeEach
    void setUp() {
        service = new ComplianceReadinessService(
                regulatoryRequirementService, supplierDocumentRepository);
        supplier = new Supplier(UUID.randomUUID());
        supplier.setId(UUID.randomUUID());
        supplier.setBusinessType(BusinessType.WHOLESALE_DISTRIBUTOR);
        supplier.setCompletionPercentage(100);
        supplier.setStatus(SupplierStatus.DRAFT);
    }

    @Test
    void checklistDistinguishesMissingPendingApprovedRejectedAndExpired() {
        when(regulatoryRequirementService.resolveForSupplier(supplier)).thenReturn(List.of(
                requirement("LICENSE", DocumentType.BUSINESS_LICENSE),
                requirement("DEA", DocumentType.DEA_REGISTRATION),
                requirement("FDA", DocumentType.FDA_ESTABLISHMENT_REGISTRATION),
                requirement("INSURANCE", DocumentType.LIABILITY_INSURANCE),
                requirement("STATE", DocumentType.STATE_WHOLESALE_DISTRIBUTOR_LICENSE)
        ));
        when(supplierDocumentRepository.findBySupplierId(supplier.getId())).thenReturn(List.of(
                document(DocumentType.BUSINESS_LICENSE, DocumentStatus.APPROVED,
                        LocalDate.now().plusMonths(6)),
                document(DocumentType.DEA_REGISTRATION, DocumentStatus.PENDING,
                        LocalDate.now().plusMonths(6)),
                document(DocumentType.FDA_ESTABLISHMENT_REGISTRATION, DocumentStatus.REJECTED,
                        LocalDate.now().plusMonths(6)),
                document(DocumentType.LIABILITY_INSURANCE, DocumentStatus.APPROVED,
                        LocalDate.now().minusDays(1))
        ));

        ComplianceChecklistResponse checklist = service.computeChecklist(supplier);

        assertThat(statusOf(checklist, "LICENSE")).isEqualTo(RequirementStatus.APPROVED);
        assertThat(statusOf(checklist, "DEA")).isEqualTo(RequirementStatus.PENDING_REVIEW);
        assertThat(statusOf(checklist, "FDA")).isEqualTo(RequirementStatus.REJECTED);
        assertThat(statusOf(checklist, "INSURANCE")).isEqualTo(RequirementStatus.EXPIRED);
        assertThat(statusOf(checklist, "STATE")).isEqualTo(RequirementStatus.MISSING);
        assertThat(checklist.overallReady()).isFalse();
        assertThat(checklist.missingRequirementCodes())
                .containsExactly("DEA", "FDA", "INSURANCE", "STATE");
    }

    @Test
    void overallReadyTrueWhenProfileCompleteAndEveryMandatoryDocumentApproved() {
        when(regulatoryRequirementService.resolveForSupplier(supplier)).thenReturn(List.of(
                requirement("LICENSE", DocumentType.BUSINESS_LICENSE)
        ));
        when(supplierDocumentRepository.findBySupplierId(supplier.getId())).thenReturn(List.of(
                document(DocumentType.BUSINESS_LICENSE, DocumentStatus.APPROVED,
                        LocalDate.now().plusDays(1))
        ));

        ComplianceChecklistResponse checklist = service.computeChecklist(supplier);

        assertThat(checklist.overallReady()).isTrue();
        assertThat(checklist.missingRequirementCodes()).isEmpty();
    }

    @Test
    void expiryBoundaryTodayIsStillValidAndYesterdayIsExpired() {
        SupplierDocument validToday = document(
                DocumentType.BUSINESS_LICENSE, DocumentStatus.APPROVED, LocalDate.now());
        SupplierDocument expiredYesterday = document(
                DocumentType.DEA_REGISTRATION, DocumentStatus.APPROVED,
                LocalDate.now().minusDays(1));

        assertThat(service.statusFor(validToday)).isEqualTo(RequirementStatus.APPROVED);
        assertThat(service.statusFor(expiredYesterday)).isEqualTo(RequirementStatus.EXPIRED);
    }

    @Test
    void overallReadyFalseWhenProfileIncompleteEvenIfDocumentsApproved() {
        supplier.setCompletionPercentage(75);
        when(regulatoryRequirementService.resolveForSupplier(supplier)).thenReturn(List.of(
                requirement("LICENSE", DocumentType.BUSINESS_LICENSE)
        ));
        when(supplierDocumentRepository.findBySupplierId(supplier.getId())).thenReturn(List.of(
                document(DocumentType.BUSINESS_LICENSE, DocumentStatus.APPROVED,
                        LocalDate.now().plusMonths(2))
        ));

        assertThat(service.computeChecklist(supplier).overallReady()).isFalse();
    }

    private RequirementStatus statusOf(ComplianceChecklistResponse checklist, String code) {
        return checklist.requirements().stream()
                .filter(item -> item.code().equals(code))
                .map(RequirementStatusResponse::status)
                .findFirst()
                .orElseThrow();
    }

    private RequirementRuleResponse requirement(String code, DocumentType documentType) {
        return new RequirementRuleResponse(code, documentType, documentType.name(),
                null, true, 12, "requirement", List.of("FEDERAL"));
    }

    private SupplierDocument document(
            DocumentType type, DocumentStatus status, LocalDate expiry) {
        SupplierDocument document = new SupplierDocument(
                supplier.getId(), type, null, "DOC-1",
                LocalDate.now().minusMonths(1), expiry,
                "doc.pdf", UUID.randomUUID() + ".pdf", "application/pdf", 10, "c".repeat(64));
        document.setId(UUID.randomUUID());
        document.setStatus(status);
        document.setUploadedAt(java.time.LocalDateTime.now());
        return document;
    }
}
