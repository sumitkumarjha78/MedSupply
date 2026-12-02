package com.medsupply.supplier_service.dto.response;

import com.medsupply.supplier_service.entity.SupplierStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record ComplianceChecklistResponse(
        UUID supplierId,
        SupplierStatus supplierStatus,
        int completionPercentage,
        boolean overallReady,
        List<String> missingRequirementCodes,
        List<RequirementStatusResponse> requirements,
        LocalDateTime generatedAt
) {}
