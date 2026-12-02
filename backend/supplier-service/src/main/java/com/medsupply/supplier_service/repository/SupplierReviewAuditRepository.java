package com.medsupply.supplier_service.repository;

import com.medsupply.supplier_service.entity.SupplierReviewAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SupplierReviewAuditRepository extends JpaRepository<SupplierReviewAudit, UUID> {

    List<SupplierReviewAudit> findBySupplierIdOrderByCreatedAtAsc(UUID supplierId);
}
