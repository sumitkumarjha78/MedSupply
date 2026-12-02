package com.medsupply.supplier_service.service;

import com.medsupply.supplier_service.dto.response.ComplianceChecklistResponse;
import com.medsupply.supplier_service.dto.response.RequirementRuleResponse;
import com.medsupply.supplier_service.dto.response.RequirementStatusResponse;
import com.medsupply.supplier_service.dto.response.RequirementStatusResponse.RequirementStatus;
import com.medsupply.supplier_service.entity.DocumentStatus;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.SupplierDocument;
import com.medsupply.supplier_service.repository.SupplierDocumentRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ComplianceReadinessService {

    private final RegulatoryRequirementService regulatoryRequirementService;
    private final SupplierDocumentRepository supplierDocumentRepository;

    public ComplianceReadinessService(
            RegulatoryRequirementService regulatoryRequirementService,
            SupplierDocumentRepository supplierDocumentRepository) {
        this.regulatoryRequirementService = regulatoryRequirementService;
        this.supplierDocumentRepository = supplierDocumentRepository;
    }

    public ComplianceChecklistResponse computeChecklist(Supplier supplier) {
        List<RequirementRuleResponse> requirements =
                regulatoryRequirementService.resolveForSupplier(supplier);
        List<SupplierDocument> documents =
                supplierDocumentRepository.findBySupplierId(supplier.getId());

        Map<String, List<SupplierDocument>> byType = documents.stream()
                .collect(Collectors.groupingBy(document -> document.getDocumentType().name()));

        List<RequirementStatusResponse> items = new ArrayList<>();
        List<String> missingCodes = new ArrayList<>();
        boolean allMandatoryApproved = true;

        for (RequirementRuleResponse requirement : requirements) {
            SupplierDocument document = latestDocument(
                    byType.get(requirement.documentType().name()));
            RequirementStatus status = statusFor(document);

            if (requirement.mandatory() && status != RequirementStatus.APPROVED) {
                allMandatoryApproved = false;
                missingCodes.add(requirement.code());
            }

            items.add(new RequirementStatusResponse(
                    requirement.code(),
                    requirement.documentType(),
                    requirement.documentName(),
                    requirement.productCategory(),
                    requirement.mandatory(),
                    requirement.jurisdictions(),
                    status,
                    document != null ? document.getId() : null,
                    document != null ? document.getDocumentNumber() : null,
                    document != null ? document.getExpiryDate() : null,
                    document != null ? document.getReviewerReason() : null
            ));
        }

        boolean profileComplete = supplier.getCompletionPercentage() == 100;
        boolean overallReady = profileComplete && allMandatoryApproved;
        return new ComplianceChecklistResponse(
                supplier.getId(),
                supplier.getStatus(),
                supplier.getCompletionPercentage(),
                overallReady,
                missingCodes,
                items,
                LocalDateTime.now()
        );
    }

    public boolean isVerified(Supplier supplier) {
        ComplianceChecklistResponse checklist = computeChecklist(supplier);
        return supplier.getStatus() == com.medsupply.supplier_service.entity.SupplierStatus.APPROVED
                && checklist.overallReady();
    }

    public LocalDate nearestExpiry(Supplier supplier) {
        return supplierDocumentRepository.findBySupplierId(supplier.getId()).stream()
                .map(SupplierDocument::getExpiryDate)
                .filter(expiry -> expiry != null && !expiry.isBefore(LocalDate.now()))
                .min(Comparator.naturalOrder())
                .orElse(null);
    }

    public SupplierDocument latestDocument(List<SupplierDocument> documents) {
        if (documents == null || documents.isEmpty()) {
            return null;
        }
        return documents.stream()
                .max(Comparator.comparing(
                        SupplierDocument::getUploadedAt,
                        Comparator.nullsFirst(Comparator.naturalOrder())))
                .orElse(null);
    }

    public RequirementStatus statusFor(SupplierDocument document) {
        if (document == null) {
            return RequirementStatus.MISSING;
        }
        if (document.getStatus() == DocumentStatus.REJECTED) {
            return RequirementStatus.REJECTED;
        }
        if (document.getExpiryDate() != null
                && document.getExpiryDate().isBefore(LocalDate.now())) {
            return RequirementStatus.EXPIRED;
        }
        if (document.getStatus() == DocumentStatus.APPROVED) {
            return RequirementStatus.APPROVED;
        }
        return RequirementStatus.PENDING_REVIEW;
    }

    public UUID supplierId(Supplier supplier) {
        return supplier.getId();
    }
}
