package com.medsupply.supplier_service.service;

import com.medsupply.supplier_service.dto.request.SupplierProfileRequest;
import com.medsupply.supplier_service.dto.response.ComplianceChecklistResponse;
import com.medsupply.supplier_service.dto.response.SupplierProfileResponse;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.SupplierReviewAudit;
import com.medsupply.supplier_service.entity.SupplierStatus;
import com.medsupply.supplier_service.exception.ComplianceIncompleteException;
import com.medsupply.supplier_service.exception.ForbiddenOperationException;
import com.medsupply.supplier_service.exception.InvalidStatusTransitionException;
import com.medsupply.supplier_service.exception.ResourceNotFoundException;
import com.medsupply.supplier_service.repository.SupplierRepository;
import com.medsupply.supplier_service.repository.SupplierReviewAuditRepository;
import com.medsupply.supplier_service.security.RequestIdentity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class SupplierProfileService {

    private final SupplierRepository supplierRepository;
    private final ComplianceReadinessService complianceReadinessService;
    private final SupplierReviewAuditRepository supplierReviewAuditRepository;

    public SupplierProfileService(
            SupplierRepository supplierRepository,
            ComplianceReadinessService complianceReadinessService,
            SupplierReviewAuditRepository supplierReviewAuditRepository) {
        this.supplierRepository = supplierRepository;
        this.complianceReadinessService = complianceReadinessService;
        this.supplierReviewAuditRepository = supplierReviewAuditRepository;
    }

    @Transactional(readOnly = true)
    public SupplierProfileResponse getMyProfile(RequestIdentity identity) {
        return SupplierProfileResponse.from(requireSupplier(identity));
    }

    @Transactional
    public SupplierProfileResponse saveMyProfile(RequestIdentity identity, SupplierProfileRequest request) {
        Supplier supplier = requireOrCreateSupplier(identity);
        applyProfileFields(supplier, request);
        return SupplierProfileResponse.from(supplierRepository.save(supplier));
    }

    @Transactional
    public SupplierProfileResponse submitForReview(RequestIdentity identity) {
        Supplier supplier = requireSupplier(identity);
        if (supplier.getStatus() != SupplierStatus.DRAFT
                && supplier.getStatus() != SupplierStatus.CHANGES_REQUESTED) {
            throw new InvalidStatusTransitionException(
                    "Only DRAFT or CHANGES_REQUESTED suppliers may submit for review");
        }

        ComplianceChecklistResponse checklist = complianceReadinessService.computeChecklist(supplier);
        if (!checklist.overallReady()) {
            throw new ComplianceIncompleteException(
                    "Supplier profile is not ready for submission. Outstanding requirements: "
                            + String.join(", ", checklist.missingRequirementCodes()));
        }

        SupplierStatus previous = supplier.getStatus();
        supplier.setStatus(SupplierStatus.SUBMITTED);
        supplier.setSubmittedAt(java.time.LocalDateTime.now());
        supplier.setReviewerReason(null);
        Supplier saved = supplierRepository.save(supplier);

        supplierReviewAuditRepository.save(new SupplierReviewAudit(
                saved.getId(),
                identity.userId(),
                identity.role(),
                "SUBMIT",
                previous,
                SupplierStatus.SUBMITTED,
                null
        ));
        return SupplierProfileResponse.from(saved);
    }

    private void applyProfileFields(Supplier supplier, SupplierProfileRequest request) {

        supplier.setLegalBusinessName(trim(request.legalBusinessName()));
        supplier.setDbaName(trimToNull(request.dbaName()));
        supplier.setBusinessType(request.businessType());
        supplier.setContactFirstName(trim(request.contactFirstName()));
        supplier.setContactLastName(trim(request.contactLastName()));
        supplier.setContactEmail(trim(request.contactEmail()).toLowerCase());
        supplier.setContactPhone(trim(request.contactPhone()));
        supplier.setAddressLine1(trim(request.addressLine1()));
        supplier.setAddressLine2(trimToNull(request.addressLine2()));
        supplier.setCity(trim(request.city()));
        supplier.setState(request.state());
        supplier.setPostalCode(trim(request.postalCode()));
        supplier.setCountry("US");
        supplier.setEin(trim(request.ein()));
        supplier.setDeclaredStates(new HashSet<>(request.declaredStates()));
        supplier.setProductCategories(new HashSet<>(request.productCategories()));

        applyCompletion(supplier);
    }

    /**
     * Returns the caller's existing supplier profile or fails with 404.
     */
    @Transactional(readOnly = true)
    public Supplier requireSupplier(RequestIdentity identity) {
        if (!identity.isSupplier()) {
            throw new ForbiddenOperationException("Only SUPPLIER accounts may access this resource");
        }
        return supplierRepository.findByUserId(identity.userId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier profile not found. Complete your profile first."));
    }

    /**
     * Returns the caller's supplier profile, creating an empty DRAFT aggregate on first save.
     */
    @Transactional
    public Supplier requireOrCreateSupplier(RequestIdentity identity) {
        if (!identity.isSupplier()) {
            throw new ForbiddenOperationException("Only SUPPLIER accounts may access this resource");
        }
        return supplierRepository.findByUserId(identity.userId())
                .orElseGet(() -> supplierRepository.save(new Supplier(identity.userId())));
    }

    @Transactional(readOnly = true)
    public Supplier findSupplierByUserId(UUID userId) {
        return supplierRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier profile not found for user: " + userId));
    }

    @Transactional(readOnly = true)
    public Optional<Supplier> findByUserId(UUID userId) {
        return supplierRepository.findByUserId(userId);
    }

    @Transactional(readOnly = true)
    public Supplier findSupplierById(UUID supplierId) {
        return supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier profile not found: " + supplierId));
    }

    public void applyCompletion(Supplier supplier) {
        boolean businessIdentityComplete = notBlank(supplier.getLegalBusinessName())
                && supplier.getBusinessType() != null
                && notBlank(supplier.getEin());
        boolean contactComplete = notBlank(supplier.getContactFirstName())
                && notBlank(supplier.getContactLastName())
                && notBlank(supplier.getContactEmail())
                && notBlank(supplier.getContactPhone());
        boolean addressComplete = notBlank(supplier.getAddressLine1())
                && notBlank(supplier.getCity())
                && supplier.getState() != null
                && notBlank(supplier.getPostalCode());
        boolean regulatoryScopeComplete = supplier.getDeclaredStates() != null
                && !supplier.getDeclaredStates().isEmpty()
                && supplier.getProductCategories() != null
                && !supplier.getProductCategories().isEmpty();

        supplier.setBusinessIdentityComplete(businessIdentityComplete);
        supplier.setContactComplete(contactComplete);
        supplier.setAddressComplete(addressComplete);
        supplier.setRegulatoryScopeComplete(regulatoryScopeComplete);

        int filled = 0;
        filled += businessIdentityComplete ? 1 : 0;
        filled += contactComplete ? 1 : 0;
        filled += addressComplete ? 1 : 0;
        filled += regulatoryScopeComplete ? 1 : 0;
        supplier.setCompletionPercentage(filled * 25);
    }

    public boolean isProfileComplete(Supplier supplier) {
        return supplier.getCompletionPercentage() == 100;
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private String trimToNull(String value) {
        String trimmed = trim(value);
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }
}
