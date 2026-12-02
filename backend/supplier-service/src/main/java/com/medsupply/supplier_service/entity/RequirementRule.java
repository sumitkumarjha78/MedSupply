package com.medsupply.supplier_service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(
        name = "requirement_rules",
        uniqueConstraints = @UniqueConstraint(name = "uk_requirement_rules_code", columnNames = "code")
)
@Getter
@Setter
@NoArgsConstructor
public class RequirementRule {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 60)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "business_type", length = 40)
    private BusinessType businessType;

    @Enumerated(EnumType.STRING)
    @Column(length = 2)
    private UsState jurisdiction;

    @Enumerated(EnumType.STRING)
    @Column(name = "product_category", length = 40)
    private ProductCategory productCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 60)
    private DocumentType documentType;

    @Column(name = "document_name", nullable = false, length = 120)
    private String documentName;

    @Column(nullable = false)
    private boolean mandatory;

    @Column(name = "validity_months", nullable = false)
    private int validityMonths;

    @Column(columnDefinition = "TEXT")
    private String description;

    public RequirementRule(
            String code,
            BusinessType businessType,
            UsState jurisdiction,
            ProductCategory productCategory,
            DocumentType documentType,
            String documentName,
            boolean mandatory,
            int validityMonths,
            String description) {
        this.code = code;
        this.businessType = businessType;
        this.jurisdiction = jurisdiction;
        this.productCategory = productCategory;
        this.documentType = documentType;
        this.documentName = documentName;
        this.mandatory = mandatory;
        this.validityMonths = validityMonths;
        this.description = description;
    }
}
