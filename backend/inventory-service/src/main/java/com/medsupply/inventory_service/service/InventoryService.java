
package com.medsupply.inventory_service.service;

import com.medsupply.inventory_service.client.SupplierVerificationClient;
import com.medsupply.inventory_service.dto.request.*;
import com.medsupply.inventory_service.dto.response.InventoryResponse;
import com.medsupply.inventory_service.dto.response.SupplierVerificationResponse;
import com.medsupply.inventory_service.entity.Inventory;
import com.medsupply.inventory_service.exception.*;
import com.medsupply.inventory_service.repository.InventoryRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final SupplierVerificationClient supplierVerificationClient;

    @Autowired
    public InventoryService(
            InventoryRepository inventoryRepository,
            SupplierVerificationClient supplierVerificationClient) {
        this.inventoryRepository = inventoryRepository;
        this.supplierVerificationClient = supplierVerificationClient;
    }

    public InventoryService(InventoryRepository inventoryRepository) {
        this(inventoryRepository, null);
    }

    // 1. Initialize inventory
    @Transactional
    public InventoryResponse createInventory(InventoryRequest request) {
        return createInventory(request, null, null);
    }

    @Transactional
    public InventoryResponse createInventory(
            InventoryRequest request, String role, UUID userId) {

        if (inventoryRepository.existsByProductId(request.getProductId())) {
            throw new DuplicateInventoryException(
                    "Inventory already exists for this product"
            );
        }

        UUID supplierId = resolveSupplierId(request.getSupplierId(), role, userId);
        Inventory inventory = new Inventory(
                request.getProductId(),
                request.getQuantity(),
                supplierId
        );

        try {
            Inventory saved = inventoryRepository.saveAndFlush(inventory);
            return InventoryResponse.fromEntity(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateInventoryException(
                    "Inventory already exists for this product"
            );
        }
    }

    // 2. Retrieve all inventory
    @Transactional(readOnly = true)
    public List<InventoryResponse> getAllInventory() {

        return inventoryRepository.findAll()
                .stream()
                .map(InventoryResponse::fromEntity)
                .toList();
    }

    // 3. Retrieve inventory by product ID
    @Transactional(readOnly = true)
    public InventoryResponse getInventoryByProductId(UUID productId) {

        Inventory inventory = inventoryRepository.findByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Inventory not found for product: " + productId
                ));

        return InventoryResponse.fromEntity(inventory);
    }

    // 4. Update inventory quantity
    @Transactional
    public InventoryResponse updateInventory(
            UUID productId,
            InventoryUpdateRequest request) {
        return updateInventory(productId, request, null, null);
    }

    @Transactional
    public InventoryResponse updateInventory(
            UUID productId,
            InventoryUpdateRequest request,
            String role,
            UUID userId) {

        Inventory inventory = inventoryRepository
                .findByProductIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Inventory not found for product: " + productId
                ));

        inventory.setSupplierId(resolveSupplierIdForUpdate(
                inventory.getSupplierId(), null, role, userId));
        inventory.setAvailableQuantity(request.getQuantity());

        Inventory updated = inventoryRepository.save(inventory);

        return InventoryResponse.fromEntity(updated);
    }

    // 5. Deduct inventory
    @Transactional
    public InventoryResponse deductInventory(
            UUID productId,
            StockDeductionRequest request) {

        Inventory inventory = inventoryRepository
                .findByProductIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Inventory not found for product: " + productId
                ));

        int available = inventory.getAvailableQuantity();
        int requested = request.getQuantity();

        if (available < requested) {
            throw new InsufficientStockException(
                    "Insufficient stock. Available: " + available
                            + ", Requested: " + requested
            );
        }

        inventory.setAvailableQuantity(available - requested);

        Inventory updated = inventoryRepository.save(inventory);

        return InventoryResponse.fromEntity(updated);
    }

    @Transactional
    public InventoryResponse restoreStock(UUID productId, Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException(
                    "Restore quantity must be greater than zero");
        }

        Inventory inventory = inventoryRepository.findByProductIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Inventory not found for product: " + productId));

        inventory.setAvailableQuantity(
                inventory.getAvailableQuantity() + quantity);

        Inventory savedInventory = inventoryRepository.save(inventory);

        return InventoryResponse.fromEntity(savedInventory);
    }

    private UUID resolveSupplierId(UUID requestedSupplierId, String role, UUID userId) {
        if ("SUPPLIER".equals(role)) {
            if (userId == null) {
                throw new ForbiddenOperationException(
                        "Authenticated supplier user id is required");
            }
            requireVerifiedSupplier(userId);
            return userId;
        }
        if (role != null && !Set.of("ADMIN", "INVENTORY_MANAGER").contains(role)) {
            throw new ForbiddenOperationException(
                    "Only ADMIN, INVENTORY_MANAGER or SUPPLIER accounts may manage inventory");
        }
        if (requestedSupplierId != null) {
            requireVerifiedSupplier(requestedSupplierId);
            return requestedSupplierId;
        }
        return null;
    }

    private UUID resolveSupplierIdForUpdate(
            UUID existingSupplierId, UUID requestedSupplierId, String role, UUID userId) {
        if ("SUPPLIER".equals(role)) {
            if (userId == null) {
                throw new ForbiddenOperationException(
                        "Authenticated supplier user id is required");
            }
            if (existingSupplierId != null && !existingSupplierId.equals(userId)) {
                throw new ForbiddenOperationException(
                        "Suppliers may only update their own inventory");
            }
            requireVerifiedSupplier(userId);
            return userId;
        }
        if (role != null && !Set.of("ADMIN", "INVENTORY_MANAGER").contains(role)) {
            throw new ForbiddenOperationException(
                    "Only ADMIN, INVENTORY_MANAGER or SUPPLIER accounts may manage inventory");
        }
        if (requestedSupplierId != null) {
            requireVerifiedSupplier(requestedSupplierId);
            return requestedSupplierId;
        }
        return existingSupplierId;
    }

    private void requireVerifiedSupplier(UUID supplierUserId) {
        if (supplierVerificationClient == null) {
            throw new ExternalServiceException("Supplier verification is not configured");
        }
        SupplierVerificationResponse verification =
                supplierVerificationClient.verify(supplierUserId);
        if (!verification.verified()) {
            String missing = verification.missingRequirementCodes() == null
                    ? ""
                    : String.join(", ", verification.missingRequirementCodes());
            throw new SupplierNotVerifiedException(
                    "Supplier is not compliance verified (status: " + verification.status()
                            + (missing.isBlank() ? "" : "; outstanding: " + missing) + ")");
        }
    }
}
