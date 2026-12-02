package com.medsupply.supplier_service.controller;

import com.medsupply.supplier_service.dto.response.ComplianceChecklistResponse;
import com.medsupply.supplier_service.dto.response.SupplierProfileResponse;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.security.RequestIdentity;
import com.medsupply.supplier_service.service.ComplianceReadinessService;
import com.medsupply.supplier_service.service.SupplierProfileService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/suppliers/me")
public class SupplierComplianceController {

    private final SupplierProfileService supplierProfileService;
    private final ComplianceReadinessService complianceReadinessService;

    public SupplierComplianceController(
            SupplierProfileService supplierProfileService,
            ComplianceReadinessService complianceReadinessService) {
        this.supplierProfileService = supplierProfileService;
        this.complianceReadinessService = complianceReadinessService;
    }

    @GetMapping("/checklist")
    public ResponseEntity<ComplianceChecklistResponse> getChecklist(HttpServletRequest request) {
        RequestIdentity identity = RequestIdentity.from(request);
        Supplier supplier = supplierProfileService.requireSupplier(identity);
        return ResponseEntity.ok(complianceReadinessService.computeChecklist(supplier));
    }

    @PostMapping("/submit")
    public ResponseEntity<SupplierProfileResponse> submit(HttpServletRequest request) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.ok(supplierProfileService.submitForReview(identity));
    }
}
