package com.medsupply.supplier_service.repository;

import com.medsupply.supplier_service.entity.RequirementRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RequirementRuleRepository extends JpaRepository<RequirementRule, UUID> {

    Optional<RequirementRule> findByCode(String code);
}
