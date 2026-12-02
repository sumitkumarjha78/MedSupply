package com.medsupply.supplier_service.repository;

import com.medsupply.supplier_service.entity.SupplierDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SupplierDocumentRepository extends JpaRepository<SupplierDocument, UUID> {

    List<SupplierDocument> findBySupplierIdOrderByUploadedAtDesc(UUID supplierId);

    List<SupplierDocument> findBySupplierId(UUID supplierId);

    Optional<SupplierDocument> findByIdAndSupplierId(UUID id, UUID supplierId);
}
