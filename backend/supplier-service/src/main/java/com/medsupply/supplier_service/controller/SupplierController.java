package com.medsupply.supplier_service.controller;

import com.medsupply.supplier_service.dto.request.SupplierProfileRequest;
import com.medsupply.supplier_service.dto.response.SupplierProfileResponse;
import com.medsupply.supplier_service.security.RequestIdentity;
import com.medsupply.supplier_service.service.SupplierProfileService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {

    private final SupplierProfileService supplierProfileService;

    public SupplierController(SupplierProfileService supplierProfileService) {
        this.supplierProfileService = supplierProfileService;
    }

    @GetMapping("/me")
    public ResponseEntity<SupplierProfileResponse> getMyProfile(HttpServletRequest request) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.ok(supplierProfileService.getMyProfile(identity));
    }

    @PutMapping("/me")
    public ResponseEntity<SupplierProfileResponse> saveMyProfile(
            HttpServletRequest request,
            @Valid @RequestBody SupplierProfileRequest body) {
        RequestIdentity identity = RequestIdentity.from(request);
        return ResponseEntity.ok(supplierProfileService.saveMyProfile(identity, body));
    }
}
