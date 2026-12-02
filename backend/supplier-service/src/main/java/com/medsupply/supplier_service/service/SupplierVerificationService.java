package com.medsupply.supplier_service.service;

import com.medsupply.supplier_service.dto.response.ComplianceChecklistResponse;
import com.medsupply.supplier_service.dto.response.SupplierVerificationResponse;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.SupplierStatus;
import com.medsupply.supplier_service.exception.ResourceNotFoundException;
import com.medsupply.supplier_service.repository.SupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Verification is the single source of truth for downstream services. A supplier is
 * verified only when compliance has approved the profile and every mandatory
 * requirement is in an approved, unexpired state.
 */
@Service
public class SupplierVerificationService {

    private final SupplierRepository supplierRepository;
    private final ComplianceReadinessService complianceReadinessService;

    public SupplierVerificationService(
            SupplierRepository supplierRepository,
            ComplianceReadinessService complianceReadinessService) {
        this.supplierRepository = supplierRepository;
        this.complianceReadinessService = complianceReadinessService;
    }

    @Transactional(readOnly = true)
    public SupplierVerificationResponse verifyByUserId(UUID userId) {
        Supplier supplier = supplierRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier profile not found for user: " + userId));
        return toVerification(supplier);
    }

    @Transactional(readOnly = true)
    public SupplierVerificationResponse verifyBySupplierId(UUID supplierId) {
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier profile not found: " + supplierId));
        return toVerification(supplier);
    }

    private SupplierVerificationResponse toVerification(Supplier supplier) {
        ComplianceChecklistResponse checklist = complianceReadinessService.computeChecklist(supplier);
        boolean verified = supplier.getStatus() == SupplierStatus.APPROVED
                && checklist.overallReady();
        List<String> missing = checklist.missingRequirementCodes();

        return new SupplierVerificationResponse(
                supplier.getId(),
                supplier.getUserId(),
                supplier.getLegalBusinessName(),
                supplier.getStatus(),
                verified,
                supplier.getCompletionPercentage(),
                complianceReadinessService.nearestExpiry(supplier),
                supplier.getApprovedAt(),
                supplier.getReviewerReason(),
                missing
        );
    }
}
