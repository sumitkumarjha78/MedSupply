package com.medsupply.supplier_service.repository;

import com.medsupply.supplier_service.entity.Supplier;
import com.medsupply.supplier_service.entity.SupplierStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SupplierRepository extends JpaRepository<Supplier, UUID> {

    Optional<Supplier> findByUserId(UUID userId);

    boolean existsByUserId(UUID userId);

    List<Supplier> findByStatusIn(List<SupplierStatus> statuses);
}
