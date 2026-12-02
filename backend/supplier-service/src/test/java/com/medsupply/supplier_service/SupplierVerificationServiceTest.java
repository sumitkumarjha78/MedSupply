package com.medsupply.supplier_service;

import com.medsupply.supplier_service.dto.response.ComplianceChecklistResponse;
import com.medsupply.supplier_service.dto.response.SupplierVerificationResponse;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.SupplierStatus;
import com.medsupply.supplier_service.exception.ResourceNotFoundException;
import com.medsupply.supplier_service.repository.SupplierRepository;
import com.medsupply.supplier_service.service.ComplianceReadinessService;
import com.medsupply.supplier_service.service.SupplierVerificationService;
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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupplierVerificationServiceTest {

    @Mock
    private SupplierRepository supplierRepository;

    @Mock
    private ComplianceReadinessService complianceReadinessService;

    private SupplierVerificationService service;
    private Supplier supplier;

    @BeforeEach
    void setUp() {
        service = new SupplierVerificationService(
                supplierRepository, complianceReadinessService);
        supplier = new Supplier(UUID.randomUUID());
        supplier.setId(UUID.randomUUID());
        supplier.setLegalBusinessName("Acme Medical");
        supplier.setCompletionPercentage(100);
        supplier.setApprovedAt(LocalDateTime.now());
    }

    @Test
    void approvedSupplierWithAllMandatoryDocumentsIsVerified() {
        supplier.setStatus(SupplierStatus.APPROVED);
        when(supplierRepository.findByUserId(supplier.getUserId()))
                .thenReturn(Optional.of(supplier));
        when(complianceReadinessService.computeChecklist(supplier))
                .thenReturn(checklist(true));
        when(complianceReadinessService.nearestExpiry(supplier))
                .thenReturn(LocalDate.now().plusMonths(6));

        SupplierVerificationResponse response =
                service.verifyByUserId(supplier.getUserId());

        assertThat(response.verified()).isTrue();
        assertThat(response.status()).isEqualTo(SupplierStatus.APPROVED);
        assertThat(response.nearestExpiryDate()).isEqualTo(LocalDate.now().plusMonths(6));
    }

    @Test
    void expiredMandatoryDocumentMakesApprovedSupplierUnverified() {
        supplier.setStatus(SupplierStatus.APPROVED);
        when(supplierRepository.findByUserId(supplier.getUserId()))
                .thenReturn(Optional.of(supplier));
        when(complianceReadinessService.computeChecklist(supplier))
                .thenReturn(checklist(false));

        SupplierVerificationResponse response =
                service.verifyByUserId(supplier.getUserId());

        assertThat(response.verified()).isFalse();
        assertThat(response.missingRequirementCodes()).containsExactly("LICENSE");
    }

    @Test
    void suspendedSupplierIsNotVerifiedEvenWhenChecklistReady() {
        supplier.setStatus(SupplierStatus.SUSPENDED);
        when(supplierRepository.findByUserId(supplier.getUserId()))
                .thenReturn(Optional.of(supplier));
        when(complianceReadinessService.computeChecklist(supplier))
                .thenReturn(checklist(true));

        assertThat(service.verifyByUserId(supplier.getUserId()).verified()).isFalse();
    }

    @Test
    void unknownSupplierReturnsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(supplierRepository.findByUserId(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.verifyByUserId(unknown))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private ComplianceChecklistResponse checklist(boolean ready) {
        return new ComplianceChecklistResponse(
                supplier.getId(), supplier.getStatus(), 100, ready,
                ready ? List.of() : List.of("LICENSE"),
                List.of(), LocalDateTime.now());
    }
}
