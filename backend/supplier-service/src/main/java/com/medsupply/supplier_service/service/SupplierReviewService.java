package com.medsupply.supplier_service.service;

import com.medsupply.supplier_service.dto.response.ComplianceChecklistResponse;
import com.medsupply.supplier_service.dto.response.SupplierDocumentResponse;
import com.medsupply.supplier_service.dto.response.SupplierProfileResponse;
import com.medsupply.supplier_service.dto.response.SupplierReviewDetailResponse;
import com.medsupply.supplier_service.entity.DocumentStatus;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.SupplierDocument;
import com.medsupply.supplier_service.entity.SupplierReviewAudit;
import com.medsupply.supplier_service.entity.SupplierStatus;
import com.medsupply.supplier_service.exception.ComplianceIncompleteException;
import com.medsupply.supplier_service.exception.ForbiddenOperationException;
import com.medsupply.supplier_service.exception.InvalidStatusTransitionException;
import com.medsupply.supplier_service.exception.ResourceNotFoundException;
import com.medsupply.supplier_service.repository.SupplierDocumentRepository;
import com.medsupply.supplier_service.repository.SupplierRepository;
import com.medsupply.supplier_service.repository.SupplierReviewAuditRepository;
import com.medsupply.supplier_service.security.RequestIdentity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class SupplierReviewService {

    private static final Set<SupplierStatus> REVIEWABLE_STATUSES =
            Set.of(SupplierStatus.SUBMITTED, SupplierStatus.UNDER_REVIEW);

    private final SupplierRepository supplierRepository;
    private final SupplierDocumentRepository supplierDocumentRepository;
    private final SupplierReviewAuditRepository supplierReviewAuditRepository;
    private final ComplianceReadinessService complianceReadinessService;

    public SupplierReviewService(
            SupplierRepository supplierRepository,
            SupplierDocumentRepository supplierDocumentRepository,
            SupplierReviewAuditRepository supplierReviewAuditRepository,
            ComplianceReadinessService complianceReadinessService) {
        this.supplierRepository = supplierRepository;
        this.supplierDocumentRepository = supplierDocumentRepository;
        this.supplierReviewAuditRepository = supplierReviewAuditRepository;
        this.complianceReadinessService = complianceReadinessService;
    }

    @Transactional(readOnly = true)
    public List<SupplierProfileResponse> getReviewQueue(RequestIdentity identity) {
        requireReviewer(identity);
        return supplierRepository.findByStatusIn(
                        List.of(SupplierStatus.SUBMITTED, SupplierStatus.UNDER_REVIEW))
                .stream()
                .map(SupplierProfileResponse::from)
                .toList();
    }

    @Transactional
    public SupplierReviewDetailResponse getReview(RequestIdentity identity, UUID supplierId) {
        requireReviewer(identity);
        Supplier supplier = requireSupplier(supplierId);
        if (supplier.getStatus() == SupplierStatus.SUBMITTED) {
            SupplierStatus previous = supplier.getStatus();
            supplier.setStatus(SupplierStatus.UNDER_REVIEW);
            supplierRepository.save(supplier);
            audit(supplier.getId(), identity, "START_REVIEW",
                    previous, SupplierStatus.UNDER_REVIEW, null);
        }
        return detail(supplier);
    }

    @Transactional
    public SupplierProfileResponse startReview(RequestIdentity identity, UUID supplierId) {
        requireReviewer(identity);
        Supplier supplier = requireSupplier(supplierId);
        if (supplier.getStatus() != SupplierStatus.SUBMITTED) {
            throw new InvalidStatusTransitionException(
                    "Only SUBMITTED suppliers can start compliance review");
        }
        Supplier saved = transition(identity, supplier, SupplierStatus.UNDER_REVIEW,
                "START_REVIEW", null);
        return SupplierProfileResponse.from(saved);
    }

    @Transactional
    public SupplierProfileResponse approve(RequestIdentity identity, UUID supplierId) {
        requireReviewer(identity);
        Supplier supplier = requireSupplier(supplierId);
        requireReviewable(supplier);

        ComplianceChecklistResponse checklist = complianceReadinessService.computeChecklist(supplier);
        if (!checklist.overallReady()) {
            throw new ComplianceIncompleteException(
                    "Supplier cannot be approved until all mandatory documents are approved: "
                            + String.join(", ", checklist.missingRequirementCodes()));
        }

        Supplier saved = transition(identity, supplier, SupplierStatus.APPROVED,
                "APPROVE", null);
        saved.setApprovedAt(LocalDateTime.now());
        return SupplierProfileResponse.from(supplierRepository.save(saved));
    }

    @Transactional
    public SupplierProfileResponse reject(RequestIdentity identity, UUID supplierId, String reason) {
        requireReviewer(identity);
        Supplier supplier = requireSupplier(supplierId);
        requireReviewable(supplier);
        requireReason(reason);
        return SupplierProfileResponse.from(
                transition(identity, supplier, SupplierStatus.REJECTED, "REJECT", reason.trim()));
    }

    @Transactional
    public SupplierProfileResponse requestChanges(
            RequestIdentity identity, UUID supplierId, String reason) {
        requireReviewer(identity);
        Supplier supplier = requireSupplier(supplierId);
        requireReviewable(supplier);
        requireReason(reason);
        return SupplierProfileResponse.from(
                transition(identity, supplier, SupplierStatus.CHANGES_REQUESTED,
                        "REQUEST_CHANGES", reason.trim()));
    }

    @Transactional
    public SupplierDocumentResponse approveDocument(
            RequestIdentity identity, UUID supplierId, UUID documentId) {
        requireReviewer(identity);
        SupplierDocument document = requireDocument(supplierId, documentId);
        requirePendingDocument(document);

        document.setStatus(DocumentStatus.APPROVED);
        document.setReviewerReason(null);
        document.setReviewedBy(identity.userId());
        document.setReviewedAt(LocalDateTime.now());
        SupplierDocument saved = supplierDocumentRepository.save(document);

        supplierReviewAuditRepository.save(new SupplierReviewAudit(
                supplierId, identity.userId(), identity.role(), "DOCUMENT_APPROVED",
                null, null, null, documentId));
        return SupplierDocumentResponse.from(saved);
    }

    @Transactional
    public SupplierDocumentResponse rejectDocument(
            RequestIdentity identity, UUID supplierId, UUID documentId, String reason) {
        requireReviewer(identity);
        requireReason(reason);
        SupplierDocument document = requireDocument(supplierId, documentId);
        requirePendingDocument(document);

        document.setStatus(DocumentStatus.REJECTED);
        document.setReviewerReason(reason.trim());
        document.setReviewedBy(identity.userId());
        document.setReviewedAt(LocalDateTime.now());
        SupplierDocument saved = supplierDocumentRepository.save(document);

        supplierReviewAuditRepository.save(new SupplierReviewAudit(
                supplierId, identity.userId(), identity.role(), "DOCUMENT_REJECTED",
                null, null, reason.trim(), documentId));
        return SupplierDocumentResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public SupplierReviewDetailResponse detail(Supplier supplier) {
        return new SupplierReviewDetailResponse(
                SupplierProfileResponse.from(supplier),
                supplierDocumentRepository.findBySupplierIdOrderByUploadedAtDesc(supplier.getId())
                        .stream()
                        .map(SupplierDocumentResponse::from)
                        .toList(),
                complianceReadinessService.computeChecklist(supplier)
        );
    }

    private Supplier transition(
            RequestIdentity identity,
            Supplier supplier,
            SupplierStatus target,
            String action,
            String reason) {
        SupplierStatus previous = supplier.getStatus();
        supplier.setStatus(target);
        if (target == SupplierStatus.CHANGES_REQUESTED || target == SupplierStatus.REJECTED) {
            supplier.setReviewerReason(reason);
        } else {
            supplier.setReviewerReason(null);
        }
        Supplier saved = supplierRepository.save(supplier);
        audit(saved.getId(), identity, action, previous, target, reason);
        return saved;
    }

    private void audit(
            UUID supplierId,
            RequestIdentity identity,
            String action,
            SupplierStatus previous,
            SupplierStatus target,
            String reason) {
        supplierReviewAuditRepository.save(new SupplierReviewAudit(
                supplierId, identity.userId(), identity.role(), action, previous, target, reason));
    }

    private void requireReviewer(RequestIdentity identity) {
        if (!identity.isComplianceOfficer() && !identity.isAdmin()) {
            throw new ForbiddenOperationException(
                    "Only COMPLIANCE_OFFICER or ADMIN accounts may review suppliers");
        }
    }

    private void requireReviewable(Supplier supplier) {
        if (!REVIEWABLE_STATUSES.contains(supplier.getStatus())) {
            throw new InvalidStatusTransitionException(
                    "Supplier must be SUBMITTED or UNDER_REVIEW to record a decision");
        }
    }

    private void requirePendingDocument(SupplierDocument document) {
        if (document.getStatus() != DocumentStatus.PENDING) {
            throw new InvalidStatusTransitionException(
                    "Only documents pending review can be approved or rejected");
        }
    }

    private void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A reason is required");
        }
    }

    private Supplier requireSupplier(UUID supplierId) {
        return supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier profile not found: " + supplierId));
    }

    private SupplierDocument requireDocument(UUID supplierId, UUID documentId) {
        return supplierDocumentRepository.findByIdAndSupplierId(documentId, supplierId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier document not found: " + documentId));
    }
}
