package com.medsupply.supplier_service.service;

import com.medsupply.supplier_service.dto.response.SupplierDocumentResponse;
import com.medsupply.supplier_service.entity.DocumentType;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.SupplierDocument;
import com.medsupply.supplier_service.entity.SupplierStatus;
import com.medsupply.supplier_service.entity.UsState;
import com.medsupply.supplier_service.exception.DocumentValidationException;
import com.medsupply.supplier_service.exception.ForbiddenOperationException;
import com.medsupply.supplier_service.exception.InvalidStatusTransitionException;
import com.medsupply.supplier_service.exception.ResourceNotFoundException;
import com.medsupply.supplier_service.repository.SupplierDocumentRepository;
import com.medsupply.supplier_service.security.RequestIdentity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class SupplierDocumentService {

    private static final Set<SupplierStatus> EDITABLE_STATUSES =
            Set.of(SupplierStatus.DRAFT, SupplierStatus.CHANGES_REQUESTED);

    private final SupplierDocumentRepository supplierDocumentRepository;
    private final DocumentStorageService documentStorageService;
    private final SupplierProfileService supplierProfileService;

    public SupplierDocumentService(
            SupplierDocumentRepository supplierDocumentRepository,
            DocumentStorageService documentStorageService,
            SupplierProfileService supplierProfileService) {
        this.supplierDocumentRepository = supplierDocumentRepository;
        this.documentStorageService = documentStorageService;
        this.supplierProfileService = supplierProfileService;
    }

    @Transactional
    public SupplierDocumentResponse upload(
            RequestIdentity identity,
            MultipartFile file,
            DocumentType documentType,
            UsState jurisdiction,
            String documentNumber,
            LocalDate issueDate,
            LocalDate expiryDate) {
        Supplier supplier = supplierProfileService.requireSupplier(identity);
        requireEditable(supplier);

        if (documentType == null) {
            throw new DocumentValidationException("Document type is required");
        }
        if (issueDate != null && expiryDate != null && !expiryDate.isAfter(issueDate)) {
            throw new DocumentValidationException("Expiry date must be after the issue date");
        }

        DocumentStorageService.StoredDocument stored = documentStorageService.store(file);
        SupplierDocument document = new SupplierDocument(
                supplier.getId(),
                documentType,
                jurisdiction,
                normalize(documentNumber),
                issueDate,
                expiryDate,
                safeOriginalFilename(file.getOriginalFilename(), stored.contentType()),
                stored.storageKey(),
                stored.contentType(),
                stored.byteSize(),
                stored.sha256()
        );
        return SupplierDocumentResponse.from(supplierDocumentRepository.save(document));
    }

    @Transactional(readOnly = true)
    public List<SupplierDocumentResponse> listMyDocuments(RequestIdentity identity) {
        Supplier supplier = supplierProfileService.requireSupplier(identity);
        return supplierDocumentRepository.findBySupplierIdOrderByUploadedAtDesc(supplier.getId())
                .stream()
                .map(SupplierDocumentResponse::from)
                .toList();
    }

    @Transactional
    public void deleteMyDocument(RequestIdentity identity, UUID documentId) {
        Supplier supplier = supplierProfileService.requireSupplier(identity);
        requireEditable(supplier);
        SupplierDocument document = supplierDocumentRepository
                .findByIdAndSupplierId(documentId, supplier.getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier document not found: " + documentId));

        documentStorageService.delete(document.getStorageKey());
        supplierDocumentRepository.delete(document);
    }

    @Transactional(readOnly = true)
    public DownloadedDocument download(RequestIdentity identity, UUID documentId) {
        SupplierDocument document = supplierDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier document not found: " + documentId));

        boolean privileged = identity.isComplianceOfficer() || identity.isAdmin();
        if (!privileged) {
            if (!identity.isSupplier()) {
                throw new ForbiddenOperationException("Not allowed to download this document");
            }
            Supplier supplier = supplierProfileService.findSupplierByUserId(identity.userId());
            if (!document.getSupplierId().equals(supplier.getId())) {
                throw new ForbiddenOperationException("Not allowed to download this document");
            }
        }

        byte[] content = documentStorageService.read(
                document.getStorageKey(), document.getSha256());
        return new DownloadedDocument(content, document.getContentType(),
                document.getOriginalFilename());
    }

    @Transactional(readOnly = true)
    public List<SupplierDocumentResponse> getDocumentsForSupplier(UUID supplierId) {
        return supplierDocumentRepository.findBySupplierIdOrderByUploadedAtDesc(supplierId)
                .stream()
                .map(SupplierDocumentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public SupplierDocument getDocumentForSupplier(UUID supplierId, UUID documentId) {
        return supplierDocumentRepository.findByIdAndSupplierId(documentId, supplierId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier document not found: " + documentId));
    }

    private void requireEditable(Supplier supplier) {
        if (!EDITABLE_STATUSES.contains(supplier.getStatus())) {
            throw new InvalidStatusTransitionException(
                    "Documents can only be changed while the supplier profile is DRAFT or "
                            + "CHANGES_REQUESTED");
        }
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String safeOriginalFilename(String filename, String contentType) {
        String base = filename == null ? "document" : filename;
        base = base.replace("\\", "/");
        int slash = base.lastIndexOf('/');
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        base = base.replaceAll("[\\r\\n\"']", "").trim();
        if (base.isEmpty()) {
            base = "document";
        }
        if (base.length() > 200) {
            base = base.substring(base.length() - 200);
        }
        if (!base.contains(".")) {
            base = base + switch (contentType) {
                case DocumentStorageService.PDF -> ".pdf";
                case DocumentStorageService.PNG -> ".png";
                default -> ".jpg";
            };
        }
        return base;
    }

    public record DownloadedDocument(
            byte[] content,
            String contentType,
            String originalFilename
    ) {}
}
