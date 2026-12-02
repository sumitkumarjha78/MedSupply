package com.medsupply.supplier_service.dto.response;

import com.medsupply.supplier_service.entity.DocumentStatus;
import com.medsupply.supplier_service.entity.DocumentType;
import com.medsupply.supplier_service.entity.SupplierDocument;
import com.medsupply.supplier_service.entity.UsState;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record SupplierDocumentResponse(
        UUID id,
        UUID supplierId,
        DocumentType documentType,
        UsState jurisdiction,
        String documentNumber,
        LocalDate issueDate,
        LocalDate expiryDate,
        String originalFilename,
        String contentType,
        long byteSize,
        String sha256,
        DocumentStatus status,
        String reviewerReason,
        boolean expired,
        LocalDateTime uploadedAt,
        LocalDateTime reviewedAt
) {
    public static SupplierDocumentResponse from(SupplierDocument document) {
        boolean expired = document.getExpiryDate() != null
                && document.getExpiryDate().isBefore(LocalDate.now());
        return new SupplierDocumentResponse(
                document.getId(),
                document.getSupplierId(),
                document.getDocumentType(),
                document.getJurisdiction(),
                document.getDocumentNumber(),
                document.getIssueDate(),
                document.getExpiryDate(),
                document.getOriginalFilename(),
                document.getContentType(),
                document.getByteSize(),
                document.getSha256(),
                document.getStatus(),
                document.getReviewerReason(),
                expired,
                document.getUploadedAt(),
                document.getReviewedAt()
        );
    }
}
