package com.medsupply.supplier_service.controller;

import com.medsupply.supplier_service.dto.response.SupplierVerificationResponse;
import com.medsupply.supplier_service.service.SupplierVerificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/internal/suppliers")
public class InternalSupplierVerificationController {

    private final SupplierVerificationService supplierVerificationService;

    public InternalSupplierVerificationController(
            SupplierVerificationService supplierVerificationService) {
        this.supplierVerificationService = supplierVerificationService;
    }

    @GetMapping("/by-user/{userId}/verification")
    public ResponseEntity<SupplierVerificationResponse> verificationByUser(
            @PathVariable UUID userId) {
        return ResponseEntity.ok(supplierVerificationService.verifyByUserId(userId));
    }

    @GetMapping("/{supplierId}/verification")
    public ResponseEntity<SupplierVerificationResponse> verificationBySupplier(
            @PathVariable UUID supplierId) {
        return ResponseEntity.ok(supplierVerificationService.verifyBySupplierId(supplierId));
    }
}
