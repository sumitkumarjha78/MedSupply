package com.medsupply.supplier_service.dto.response;

import com.medsupply.supplier_service.entity.BusinessType;
import com.medsupply.supplier_service.entity.ProductCategory;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.SupplierStatus;
import com.medsupply.supplier_service.entity.UsState;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record SupplierProfileResponse(
        UUID id,
        UUID userId,
        String legalBusinessName,
        String dbaName,
        BusinessType businessType,
        String contactFirstName,
        String contactLastName,
        String contactEmail,
        String contactPhone,
        String addressLine1,
        String addressLine2,
        String city,
        UsState state,
        String postalCode,
        String country,
        String ein,
        List<UsState> declaredStates,
        List<ProductCategory> productCategories,
        int completionPercentage,
        boolean businessIdentityComplete,
        boolean contactComplete,
        boolean addressComplete,
        boolean regulatoryScopeComplete,
        SupplierStatus status,
        String reviewerReason,
        LocalDateTime submittedAt,
        LocalDateTime approvedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static SupplierProfileResponse from(Supplier supplier) {
        return new SupplierProfileResponse(
                supplier.getId(),
                supplier.getUserId(),
                supplier.getLegalBusinessName(),
                supplier.getDbaName(),
                supplier.getBusinessType(),
                supplier.getContactFirstName(),
                supplier.getContactLastName(),
                supplier.getContactEmail(),
                supplier.getContactPhone(),
                supplier.getAddressLine1(),
                supplier.getAddressLine2(),
                supplier.getCity(),
                supplier.getState(),
                supplier.getPostalCode(),
                supplier.getCountry(),
                supplier.getEin(),
                supplier.getDeclaredStates().stream()
                        .sorted(Comparator.comparing(Enum::name))
                        .toList(),
                supplier.getProductCategories().stream()
                        .sorted(Comparator.comparing(Enum::name))
                        .toList(),
                supplier.getCompletionPercentage(),
                supplier.isBusinessIdentityComplete(),
                supplier.isContactComplete(),
                supplier.isAddressComplete(),
                supplier.isRegulatoryScopeComplete(),
                supplier.getStatus(),
                supplier.getReviewerReason(),
                supplier.getSubmittedAt(),
                supplier.getApprovedAt(),
                supplier.getCreatedAt(),
                supplier.getUpdatedAt()
        );
    }
}
