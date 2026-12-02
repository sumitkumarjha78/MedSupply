package com.medsupply.supplier_service.config;

import com.medsupply.supplier_service.entity.BusinessType;
import com.medsupply.supplier_service.entity.DocumentType;
import com.medsupply.supplier_service.entity.ProductCategory;
import com.medsupply.supplier_service.entity.RequirementRule;
import com.medsupply.supplier_service.entity.UsState;
import com.medsupply.supplier_service.repository.RequirementRuleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
public class RequirementRuleSeeder implements CommandLineRunner {

    private final RequirementRuleRepository requirementRuleRepository;

    public RequirementRuleSeeder(RequirementRuleRepository requirementRuleRepository) {
        this.requirementRuleRepository = requirementRuleRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (requirementRuleRepository.count() > 0) {
            return;
        }
        requirementRuleRepository.saveAll(defaultRules());
    }

    public static List<RequirementRule> defaultRules() {
        return List.of(
                federal("FED-BUSINESS-LICENSE", DocumentType.BUSINESS_LICENSE,
                        "Federal business registration",
                        "Federal baseline: a valid US business registration is required."),
                federal("FED-LIABILITY-INSURANCE", DocumentType.LIABILITY_INSURANCE,
                        "General liability insurance",
                        "Federal baseline: active general liability insurance coverage."),
                federal("FED-FDA-ESTABLISHMENT", DocumentType.FDA_ESTABLISHMENT_REGISTRATION,
                        "FDA establishment registration",
                        "Federal baseline: FDA establishment registration for medical products."),
                federal("FED-DEA-REGISTRATION", ProductCategory.CONTROLLED_SUBSTANCES,
                        DocumentType.DEA_REGISTRATION,
                        "DEA registration",
                        "Required to handle, store or distribute controlled substances."),
                federal("FED-CONTROLLED-HANDLING", ProductCategory.CONTROLLED_SUBSTANCES,
                        DocumentType.CONTROLLED_SUBSTANCE_HANDLING,
                        "Controlled substance handling policy",
                        "Written controls for storage, reconciliation and diversion prevention."),
                state("CA-WD-LICENSE", UsState.CA, BusinessType.WHOLESALE_DISTRIBUTOR,
                        DocumentType.STATE_WHOLESALE_DISTRIBUTOR_LICENSE,
                        "California wholesale distributor license",
                        "California Board of Pharmacy wholesale distributor license."),
                state("NY-WD-LICENSE", UsState.NY, BusinessType.WHOLESALE_DISTRIBUTOR,
                        DocumentType.STATE_WHOLESALE_DISTRIBUTOR_LICENSE,
                        "New York wholesale distributor license",
                        "New York State wholesale distributor registration."),
                state("TX-WD-LICENSE", UsState.TX, BusinessType.WHOLESALE_DISTRIBUTOR,
                        DocumentType.STATE_WHOLESALE_DISTRIBUTOR_LICENSE,
                        "Texas wholesale distributor license",
                        "Texas Department of State Health Services wholesale license."),
                state("FL-WD-LICENSE", UsState.FL, BusinessType.WHOLESALE_DISTRIBUTOR,
                        DocumentType.STATE_WHOLESALE_DISTRIBUTOR_LICENSE,
                        "Florida wholesale distributor license",
                        "Florida Department of Health wholesale distributor permit."),
                state("IL-WD-LICENSE", UsState.IL, BusinessType.WHOLESALE_DISTRIBUTOR,
                        DocumentType.STATE_WHOLESALE_DISTRIBUTOR_LICENSE,
                        "Illinois wholesale distributor license",
                        "Illinois wholesale distributor registration."),
                state("WA-WD-LICENSE", UsState.WA, BusinessType.WHOLESALE_DISTRIBUTOR,
                        DocumentType.STATE_WHOLESALE_DISTRIBUTOR_LICENSE,
                        "Washington wholesale distributor license",
                        "Washington State pharmacy wholesale distributor license."),
                state("CA-PHARMACY-LICENSE", UsState.CA, BusinessType.RETAIL_PHARMACY,
                        DocumentType.PHARMACY_LICENSE,
                        "California pharmacy license",
                        "California pharmacy permit for retail dispensing."),
                state("NY-PHARMACY-LICENSE", UsState.NY, BusinessType.RETAIL_PHARMACY,
                        DocumentType.PHARMACY_LICENSE,
                        "New York pharmacy license",
                        "New York pharmacy registration for retail dispensing.")
        );
    }

    private static RequirementRule federal(
            String code, DocumentType documentType, String name, String description) {
        return new RequirementRule(code, null, null, null, documentType, name,
                true, 12, description);
    }

    private static RequirementRule federal(
            String code, ProductCategory category, DocumentType documentType,
            String name, String description) {
        return new RequirementRule(code, null, null, category, documentType, name,
                true, 12, description);
    }

    private static RequirementRule state(
            String code, UsState state, BusinessType businessType,
            DocumentType documentType, String name, String description) {
        return new RequirementRule(code, businessType, state, null, documentType, name,
                true, 12, description);
    }
}
