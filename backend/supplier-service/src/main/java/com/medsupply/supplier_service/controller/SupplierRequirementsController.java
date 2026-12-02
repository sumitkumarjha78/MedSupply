package com.medsupply.supplier_service.controller;

import com.medsupply.supplier_service.dto.response.RequirementRuleResponse;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.security.RequestIdentity;
import com.medsupply.supplier_service.service.RegulatoryRequirementService;
import com.medsupply.supplier_service.service.SupplierProfileService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/suppliers/me")
public class SupplierRequirementsController {

    private final SupplierProfileService supplierProfileService;
    private final RegulatoryRequirementService regulatoryRequirementService;

    public SupplierRequirementsController(
            SupplierProfileService supplierProfileService,
            RegulatoryRequirementService regulatoryRequirementService) {
        this.supplierProfileService = supplierProfileService;
        this.regulatoryRequirementService = regulatoryRequirementService;
    }

    @GetMapping("/requirements")
    public ResponseEntity<List<RequirementRuleResponse>> getMyRequirements(
            HttpServletRequest request) {
        RequestIdentity identity = RequestIdentity.from(request);
        Supplier supplier = supplierProfileService.requireSupplier(identity);
        return ResponseEntity.ok(regulatoryRequirementService.resolveForSupplier(supplier));
    }
}
