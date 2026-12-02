package com.medsupply.supplier_service;

import com.medsupply.supplier_service.dto.request.SupplierProfileRequest;
import com.medsupply.supplier_service.dto.response.SupplierProfileResponse;
import com.medsupply.supplier_service.entity.BusinessType;
import com.medsupply.supplier_service.entity.ProductCategory;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.SupplierStatus;
import com.medsupply.supplier_service.entity.UsState;
import com.medsupply.supplier_service.exception.ForbiddenOperationException;
import com.medsupply.supplier_service.exception.ResourceNotFoundException;
import com.medsupply.supplier_service.repository.SupplierRepository;
import com.medsupply.supplier_service.repository.SupplierReviewAuditRepository;
import com.medsupply.supplier_service.security.RequestIdentity;
import com.medsupply.supplier_service.service.ComplianceReadinessService;
import com.medsupply.supplier_service.service.SupplierProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupplierProfileServiceTest {

    @Mock
    private SupplierRepository supplierRepository;

    @Mock
    private ComplianceReadinessService complianceReadinessService;

    @Mock
    private SupplierReviewAuditRepository supplierReviewAuditRepository;

    private SupplierProfileService service;

    private UUID userId;
    private RequestIdentity supplierIdentity;

    @BeforeEach
    void setUp() {
        service = new SupplierProfileService(
                supplierRepository, complianceReadinessService, supplierReviewAuditRepository);
        userId = UUID.randomUUID();
        supplierIdentity = new RequestIdentity(userId, "SUPPLIER", "supplier@acme.example");
    }

    @Test
    void getProfileFailsWhenNoProfileExists() {
        when(supplierRepository.findByUserId(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getMyProfile(supplierIdentity))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void firstSaveCreatesDraftAndSecondSaveUpdatesWithoutDuplicate() {
        Supplier existing = new Supplier(userId);
        existing.setId(UUID.randomUUID());
        when(supplierRepository.findByUserId(userId)).thenReturn(Optional.of(existing));
        when(supplierRepository.save(any(Supplier.class))).thenAnswer(i -> i.getArgument(0));

        SupplierProfileResponse first = service.saveMyProfile(supplierIdentity, completeRequest("Acme"));
        SupplierProfileResponse second = service.saveMyProfile(supplierIdentity, completeRequest("Acme Updated"));

        assertThat(first.status()).isEqualTo(SupplierStatus.DRAFT);
        assertThat(second.legalBusinessName()).isEqualTo("Acme Updated");
        assertThat(second.completionPercentage()).isEqualTo(100);
        verify(supplierRepository, never()).save(argThatDifferentSupplier(existing));
    }

    @Test
    void completionPercentageTracksFilledSections() {
        Supplier supplier = new Supplier(userId);
        supplier.setLegalBusinessName("Acme");
        supplier.setBusinessType(BusinessType.WHOLESALE_DISTRIBUTOR);
        supplier.setEin("12-3456789");

        service.applyCompletion(supplier);

        assertThat(supplier.getCompletionPercentage()).isEqualTo(25);
        assertThat(supplier.isBusinessIdentityComplete()).isTrue();
        assertThat(supplier.isContactComplete()).isFalse();
    }

    @Test
    void nonSupplierCannotAccessProfile() {
        RequestIdentity buyer = new RequestIdentity(userId, "HOSPITAL_BUYER", "buyer@hospital.example");

        assertThatThrownBy(() -> service.getMyProfile(buyer))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    private SupplierProfileRequest completeRequest(String legalName) {
        return new SupplierProfileRequest(
                legalName,
                "Acme DBA",
                BusinessType.WHOLESALE_DISTRIBUTOR,
                "Ada",
                "Lovelace",
                "ada@acme.example",
                "+1-555-0100",
                "1 Market St",
                null,
                "San Francisco",
                UsState.CA,
                "94105",
                "12-3456789",
                Set.of(UsState.CA, UsState.NY),
                Set.of(ProductCategory.PPE, ProductCategory.CONTROLLED_SUBSTANCES)
        );
    }

    private Supplier argThatDifferentSupplier(Supplier existing) {
        return org.mockito.ArgumentMatchers.argThat(saved -> saved != existing);
    }
}
