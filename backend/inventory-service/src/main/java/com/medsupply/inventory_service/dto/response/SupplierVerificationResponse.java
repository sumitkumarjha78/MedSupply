package com.medsupply.inventory_service.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record SupplierVerificationResponse(
        UUID supplierId,
        UUID userId,
        String legalBusinessName,
        String status,
        boolean verified,
        int completionPercentage,
        LocalDate nearestExpiryDate,
        LocalDateTime approvedAt,
        String rejectionReason,
        List<String> missingRequirementCodes
) {}
