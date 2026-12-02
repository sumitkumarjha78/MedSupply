package com.medsupply.supplier_service.controller;

import com.medsupply.supplier_service.dto.request.ReviewDecisionRequest;
import com.medsupply.supplier_service.dto.response.SupplierDocumentResponse;
import com.medsupply.supplier_service.dto.response.SupplierProfileResponse;
import com.medsupply.supplier_service.dto.response.SupplierReviewDetailResponse;
import com.medsupply.supplier_service.security.RequestIdentity;
import com.medsupply.supplier_service.service.SupplierReviewService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/suppliers/reviews")
public class SupplierReviewController {

    private final SupplierReviewService supplierReviewService;

    public SupplierReviewController(SupplierReviewService supplierReviewService) {
        this.supplierReviewService = supplierReviewService;
    }

    @GetMapping
    public ResponseEntity<List<SupplierProfileResponse>> queue(HttpServletRequest request) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.ok(supplierReviewService.getReviewQueue(identity));
    }

    @GetMapping("/{supplierId}")
    public ResponseEntity<SupplierReviewDetailResponse> detail(
            HttpServletRequest request, @PathVariable UUID supplierId) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.ok(supplierReviewService.getReview(identity, supplierId));
    }

    @PostMapping("/{supplierId}/start-review")
    public ResponseEntity<SupplierProfileResponse> startReview(
            HttpServletRequest request, @PathVariable UUID supplierId) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.ok(supplierReviewService.startReview(identity, supplierId));
    }

    @PostMapping("/{supplierId}/approve")
    public ResponseEntity<SupplierProfileResponse> approve(
            HttpServletRequest request, @PathVariable UUID supplierId) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.ok(supplierReviewService.approve(identity, supplierId));
    }

    @PostMapping("/{supplierId}/reject")
    public ResponseEntity<SupplierProfileResponse> reject(
            HttpServletRequest request,
            @PathVariable UUID supplierId,
            @Valid @RequestBody ReviewDecisionRequest body) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.ok(
                supplierReviewService.reject(identity, supplierId, body.reason()));
    }

    @PostMapping("/{supplierId}/request-changes")
    public ResponseEntity<SupplierProfileResponse> requestChanges(
            HttpServletRequest request,
            @PathVariable UUID supplierId,
            @Valid @RequestBody ReviewDecisionRequest body) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.ok(
                supplierReviewService.requestChanges(identity, supplierId, body.reason()));
    }

    @PostMapping("/{supplierId}/documents/{documentId}/approve")
    public ResponseEntity<SupplierDocumentResponse> approveDocument(
            HttpServletRequest request,
            @PathVariable UUID supplierId,
            @PathVariable UUID documentId) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.ok(
                supplierReviewService.approveDocument(identity, supplierId, documentId));
    }

    @PostMapping("/{supplierId}/documents/{documentId}/reject")
    public ResponseEntity<SupplierDocumentResponse> rejectDocument(
            HttpServletRequest request,
            @PathVariable UUID supplierId,
            @PathVariable UUID documentId,
            @Valid @RequestBody ReviewDecisionRequest body) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.ok(supplierReviewService.rejectDocument(
                identity, supplierId, documentId, body.reason()));
    }
}
