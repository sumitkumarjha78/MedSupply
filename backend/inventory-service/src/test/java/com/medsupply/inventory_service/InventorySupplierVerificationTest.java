package com.medsupply.inventory_service;

import com.medsupply.inventory_service.client.SupplierVerificationClient;
import com.medsupply.inventory_service.dto.request.InventoryRequest;
import com.medsupply.inventory_service.dto.response.InventoryResponse;
import com.medsupply.inventory_service.dto.response.SupplierVerificationResponse;
import com.medsupply.inventory_service.entity.Inventory;
import com.medsupply.inventory_service.exception.ForbiddenOperationException;
import com.medsupply.inventory_service.exception.SupplierNotVerifiedException;
import com.medsupply.inventory_service.repository.InventoryRepository;
import com.medsupply.inventory_service.service.InventoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventorySupplierVerificationTest {

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private SupplierVerificationClient supplierVerificationClient;

    private InventoryService inventoryService;

    @BeforeEach
    void setUp() {
        inventoryService = new InventoryService(inventoryRepository, supplierVerificationClient);
    }

    @Test
    void supplierInventoryCreationRejectedWhenSupplierUnverified() {
        UUID supplierUserId = UUID.randomUUID();
        when(supplierVerificationClient.verify(supplierUserId))
                .thenReturn(verification(supplierUserId, false));

        assertThatThrownBy(() -> inventoryService.createInventory(
                request(UUID.randomUUID()), "SUPPLIER", supplierUserId))
                .isInstanceOf(SupplierNotVerifiedException.class);
        verify(inventoryRepository, never()).saveAndFlush(any());
    }

    @Test
    void supplierInventoryGetsSupplierIdFromIdentity() {
        UUID supplierUserId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        when(supplierVerificationClient.verify(supplierUserId))
                .thenReturn(verification(supplierUserId, true));
        when(inventoryRepository.existsByProductId(productId)).thenReturn(false);
        when(inventoryRepository.saveAndFlush(any(Inventory.class)))
                .thenAnswer(i -> i.getArgument(0));

        InventoryResponse response = inventoryService.createInventory(
                request(productId), "SUPPLIER", supplierUserId);

        assertThat(response.getSupplierId()).isEqualTo(supplierUserId);
    }

    @Test
    void supplierCannotUpdateAnotherSuppliersInventory() {
        UUID supplierUserId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Inventory inventory = new Inventory(productId, 10, UUID.randomUUID());
        when(inventoryRepository.findByProductIdForUpdate(productId))
                .thenReturn(Optional.of(inventory));

        com.medsupply.inventory_service.dto.request.InventoryUpdateRequest update =
                new com.medsupply.inventory_service.dto.request.InventoryUpdateRequest();
        update.setQuantity(20);

        assertThatThrownBy(() -> inventoryService.updateInventory(
                productId, update, "SUPPLIER", supplierUserId))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    private InventoryRequest request(UUID productId) {
        InventoryRequest request = new InventoryRequest();
        request.setProductId(productId);
        request.setQuantity(10);
        return request;
    }

    private SupplierVerificationResponse verification(UUID userId, boolean verified) {
        return new SupplierVerificationResponse(
                UUID.randomUUID(), userId, "Acme Medical", verified ? "APPROVED" : "SUBMITTED",
                verified, 100, LocalDate.now().plusMonths(6), null, null,
                verified ? List.of() : List.of("LICENSE")
        );
    }
}
