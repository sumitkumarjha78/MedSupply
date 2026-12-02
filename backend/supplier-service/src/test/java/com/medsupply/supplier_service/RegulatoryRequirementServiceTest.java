package com.medsupply.supplier_service;

import com.medsupply.supplier_service.dto.response.RequirementRuleResponse;
import com.medsupply.supplier_service.entity.BusinessType;
import com.medsupply.supplier_service.entity.DocumentType;
import com.medsupply.supplier_service.entity.ProductCategory;
import com.medsupply.supplier_service.entity.RequirementRule;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.UsState;
import com.medsupply.supplier_service.repository.RequirementRuleRepository;
import com.medsupply.supplier_service.service.RegulatoryRequirementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegulatoryRequirementServiceTest {

    @Mock
    private RequirementRuleRepository requirementRuleRepository;

    private RegulatoryRequirementService service;

    @BeforeEach
    void setUp() {
        service = new RegulatoryRequirementService(requirementRuleRepository);
    }

    @Test
    void resolvesFederalAndDeclaredStateRulesForControlledSubstances() {
        Supplier supplier = supplier(
                BusinessType.WHOLESALE_DISTRIBUTOR,
                Set.of(UsState.CA),
                Set.of(ProductCategory.CONTROLLED_SUBSTANCES, ProductCategory.PPE));

        List<RequirementRule> rules = List.of(
                rule("FED-LIABILITY", null, null, null,
                        DocumentType.LIABILITY_INSURANCE),
                rule("FED-DEA", null, null, ProductCategory.CONTROLLED_SUBSTANCES,
                        DocumentType.DEA_REGISTRATION),
                rule("CA-WD", BusinessType.WHOLESALE_DISTRIBUTOR, UsState.CA, null,
                        DocumentType.STATE_WHOLESALE_DISTRIBUTOR_LICENSE),
                rule("NY-WD", BusinessType.WHOLESALE_DISTRIBUTOR, UsState.NY, null,
                        DocumentType.STATE_WHOLESALE_DISTRIBUTOR_LICENSE)
        );

        List<RequirementRuleResponse> resolved = service.resolve(supplier, rules);

        assertThat(resolved).extracting(RequirementRuleResponse::documentType)
                .containsExactlyInAnyOrder(
                        DocumentType.LIABILITY_INSURANCE,
                        DocumentType.DEA_REGISTRATION,
                        DocumentType.STATE_WHOLESALE_DISTRIBUTOR_LICENSE);
        assertThat(resolved)
                .filteredOn(r -> r.documentType() == DocumentType.DEA_REGISTRATION)
                .singleElement()
                .satisfies(r -> assertThat(r.jurisdictions()).containsExactly("FEDERAL"));
    }

    @Test
    void deduplicatesSameDocumentAcrossJurisdictionsWithAllJurisdictionsListed() {
        Supplier supplier = supplier(
                BusinessType.WHOLESALE_DISTRIBUTOR,
                Set.of(UsState.CA, UsState.NY, UsState.TX),
                Set.of(ProductCategory.PPE));

        List<RequirementRule> rules = List.of(
                rule("FED-LICENSE", null, null, null, DocumentType.BUSINESS_LICENSE),
                rule("CA-LICENSE", null, UsState.CA, null, DocumentType.BUSINESS_LICENSE),
                rule("NY-LICENSE", null, UsState.NY, null, DocumentType.BUSINESS_LICENSE)
        );

        List<RequirementRuleResponse> resolved = service.resolve(supplier, rules);

        assertThat(resolved).hasSize(1);
        assertThat(resolved.get(0).jurisdictions())
                .containsExactly("CA", "FEDERAL", "NY");
    }

    @Test
    void excludesControlledSubstanceRulesForOtcCategory() {
        Supplier supplier = supplier(
                BusinessType.WHOLESALE_DISTRIBUTOR,
                Set.of(UsState.CA),
                Set.of(ProductCategory.OTC));

        List<RequirementRule> rules = List.of(
                rule("FED-DEA", null, null, ProductCategory.CONTROLLED_SUBSTANCES,
                        DocumentType.DEA_REGISTRATION),
                rule("FED-BUSINESS", null, null, null, DocumentType.BUSINESS_LICENSE)
        );

        List<RequirementRuleResponse> resolved = service.resolve(supplier, rules);

        assertThat(resolved).extracting(RequirementRuleResponse::documentType)
                .containsExactly(DocumentType.BUSINESS_LICENSE);
    }

    @Test
    void excludesRulesForBusinessTypesTheSupplierIsNot() {
        Supplier supplier = supplier(
                BusinessType.WHOLESALE_DISTRIBUTOR,
                Set.of(UsState.CA),
                Set.of(ProductCategory.PHARMACEUTICALS));

        List<RequirementRule> rules = List.of(
                rule("CA-RETAIL", BusinessType.RETAIL_PHARMACY, UsState.CA, null,
                        DocumentType.PHARMACY_LICENSE),
                rule("CA-WD", BusinessType.WHOLESALE_DISTRIBUTOR, UsState.CA, null,
                        DocumentType.STATE_WHOLESALE_DISTRIBUTOR_LICENSE)
        );

        List<RequirementRuleResponse> resolved = service.resolve(supplier, rules);

        assertThat(resolved).extracting(RequirementRuleResponse::documentType)
                .containsExactly(DocumentType.STATE_WHOLESALE_DISTRIBUTOR_LICENSE);
    }

    private Supplier supplier(
            BusinessType businessType,
            Set<UsState> states,
            Set<ProductCategory> categories) {
        Supplier supplier = new Supplier(UUID.randomUUID());
        supplier.setBusinessType(businessType);
        supplier.setDeclaredStates(new java.util.HashSet<>(states));
        supplier.setProductCategories(new java.util.HashSet<>(categories));
        return supplier;
    }

    private RequirementRule rule(
            String code,
            BusinessType businessType,
            UsState jurisdiction,
            ProductCategory category,
            DocumentType documentType) {
        return new RequirementRule(code, businessType, jurisdiction, category, documentType,
                documentType.name(), true, 12, "requirement " + code);
    }
}
