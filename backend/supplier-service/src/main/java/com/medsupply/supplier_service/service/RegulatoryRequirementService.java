package com.medsupply.supplier_service.service;

import com.medsupply.supplier_service.dto.response.RequirementRuleResponse;
import com.medsupply.supplier_service.entity.RequirementRule;
import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.repository.RequirementRuleRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

@Service
public class RegulatoryRequirementService {

    public static final String FEDERAL_JURISDICTION = "FEDERAL";

    private final RequirementRuleRepository requirementRuleRepository;

    public RegulatoryRequirementService(RequirementRuleRepository requirementRuleRepository) {
        this.requirementRuleRepository = requirementRuleRepository;
    }

    public List<RequirementRuleResponse> resolveForSupplier(Supplier supplier) {
        return resolve(supplier, requirementRuleRepository.findAll());
    }

    public List<RequirementRuleResponse> resolve(Supplier supplier, List<RequirementRule> rules) {
        List<RequirementRule> matching = rules.stream()
                .filter(rule -> matchesBusinessType(rule, supplier))
                .filter(rule -> matchesJurisdiction(rule, supplier))
                .filter(rule -> matchesProductCategory(rule, supplier))
                .toList();

        Map<String, RequirementAccumulator> grouped = new LinkedHashMap<>();
        for (RequirementRule rule : matching) {
            String key = rule.getDocumentType().name() + "|"
                    + (rule.getProductCategory() != null ? rule.getProductCategory().name() : "ALL");
            grouped.computeIfAbsent(key, ignored -> new RequirementAccumulator(rule)).add(rule);
        }

        List<RequirementRuleResponse> responses = new ArrayList<>();
        for (RequirementAccumulator accumulator : grouped.values()) {
            responses.add(accumulator.toResponse());
        }
        responses.sort(Comparator
                .comparing(RequirementRuleResponse::documentType)
                .thenComparing(r -> r.productCategory() != null ? r.productCategory().name() : ""));
        return responses;
    }

    private boolean matchesBusinessType(RequirementRule rule, Supplier supplier) {
        return rule.getBusinessType() == null
                || rule.getBusinessType() == supplier.getBusinessType();
    }

    private boolean matchesJurisdiction(RequirementRule rule, Supplier supplier) {
        return rule.getJurisdiction() == null
                || (supplier.getDeclaredStates() != null
                && supplier.getDeclaredStates().contains(rule.getJurisdiction()));
    }

    private boolean matchesProductCategory(RequirementRule rule, Supplier supplier) {
        return rule.getProductCategory() == null
                || (supplier.getProductCategories() != null
                && supplier.getProductCategories().contains(rule.getProductCategory()));
    }

    private static final class RequirementAccumulator {
        private final RequirementRule first;
        private final TreeSet<String> jurisdictions = new TreeSet<>();
        private boolean mandatory;
        private int validityMonths;

        private RequirementAccumulator(RequirementRule first) {
            this.first = first;
            this.mandatory = first.isMandatory();
            this.validityMonths = first.getValidityMonths();
        }

        private void add(RequirementRule rule) {
            jurisdictions.add(rule.getJurisdiction() != null
                    ? rule.getJurisdiction().name()
                    : FEDERAL_JURISDICTION);
            mandatory = mandatory || rule.isMandatory();
            if (rule.getValidityMonths() > 0
                    && (validityMonths <= 0 || rule.getValidityMonths() < validityMonths)) {
                validityMonths = rule.getValidityMonths();
            }
            if (first.getJurisdiction() != null && rule.getJurisdiction() == null) {
                // Keep the federal code for a scope merged across federal and state rules.
                return;
            }
        }

        private RequirementRuleResponse toResponse() {
            return new RequirementRuleResponse(
                    first.getCode(),
                    first.getDocumentType(),
                    first.getDocumentName(),
                    first.getProductCategory(),
                    mandatory,
                    validityMonths,
                    first.getDescription(),
                    new ArrayList<>(jurisdictions)
            );
        }
    }
}
