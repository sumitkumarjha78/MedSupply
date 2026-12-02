package com.medsupply.supplier_service.dto.response;

import com.medsupply.supplier_service.entity.DocumentType;
import com.medsupply.supplier_service.entity.ProductCategory;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record RequirementStatusResponse(
        String code,
        DocumentType documentType,
        String documentName,
        ProductCategory productCategory,
        boolean mandatory,
        List<String> jurisdictions,
        RequirementStatus status,
        UUID documentId,
        String documentNumber,
        LocalDate expiryDate,
        String reviewerReason
) {
    public enum RequirementStatus {
        MISSING,
        PENDING_REVIEW,
        APPROVED,
        REJECTED,
        EXPIRED
    }
}
