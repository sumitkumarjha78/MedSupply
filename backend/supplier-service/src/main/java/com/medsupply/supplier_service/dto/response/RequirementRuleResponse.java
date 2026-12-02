package com.medsupply.supplier_service.dto.response;

import com.medsupply.supplier_service.entity.DocumentType;
import com.medsupply.supplier_service.entity.ProductCategory;

import java.util.List;

public record RequirementRuleResponse(
        String code,
        DocumentType documentType,
        String documentName,
        ProductCategory productCategory,
        boolean mandatory,
        int validityMonths,
        String description,
        List<String> jurisdictions
) {}
