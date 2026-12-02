package com.medsupply.supplier_service.dto.response;

import java.util.List;

public record SupplierReviewDetailResponse(
        SupplierProfileResponse profile,
        List<SupplierDocumentResponse> documents,
        ComplianceChecklistResponse checklist
) {}
