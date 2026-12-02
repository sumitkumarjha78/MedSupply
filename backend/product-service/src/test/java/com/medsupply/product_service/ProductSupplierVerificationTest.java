package com.medsupply.product_service;

import com.medsupply.product_service.client.SupplierVerificationClient;
import com.medsupply.product_service.dto.request.ProductRequest;
import com.medsupply.product_service.dto.response.ProductResponse;
import com.medsupply.product_service.dto.response.SupplierVerificationResponse;
import com.medsupply.product_service.entity.Product;
import com.medsupply.product_service.exception.ForbiddenOperationException;
import com.medsupply.product_service.exception.SupplierNotVerifiedException;
import com.medsupply.product_service.repository.ProductRepository;
import com.medsupply.product_service.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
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
class ProductSupplierVerificationTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private SupplierVerificationClient supplierVerificationClient;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository, supplierVerificationClient);
    }

    @Test
    void supplierProductCreationRejectedWhenSupplierUnverified() {
        UUID supplierUserId = UUID.randomUUID();
        when(supplierVerificationClient.verify(supplierUserId))
                .thenReturn(verification(supplierUserId, false));

        assertThatThrownBy(() -> productService.createProduct(
                request(null), "SUPPLIER", supplierUserId))
                .isInstanceOf(SupplierNotVerifiedException.class)
                .hasMessageContaining("LICENSE");
        verify(productRepository, never()).save(any());
    }

    @Test
    void supplierProductGetsSupplierIdFromIdentityAndIgnoresBody() {
        UUID supplierUserId = UUID.randomUUID();
        when(supplierVerificationClient.verify(supplierUserId))
                .thenReturn(verification(supplierUserId, true));
        when(productRepository.existsBySku("SKU-1")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

        ProductResponse response = productService.createProduct(
                request(UUID.randomUUID()), "SUPPLIER", supplierUserId);

        assertThat(response.supplierId()).isEqualTo(supplierUserId);
    }

    @Test
    void adminProductWithoutSupplierRemainsUnattributed() {
        when(productRepository.existsBySku("SKU-1")).thenReturn(false);
        when(productRepository.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

        ProductResponse response = productService.createProduct(
                request(null), "ADMIN", UUID.randomUUID());

        assertThat(response.supplierId()).isNull();
    }

    @Test
    void supplierCannotUpdateAnotherSuppliersProduct() {
        UUID supplierUserId = UUID.randomUUID();
        Product existing = new Product("Product", "SKU-1", null, "PPE",
                BigDecimal.TEN, "BOX", true);
        existing.setId(UUID.randomUUID());
        existing.setSupplierId(UUID.randomUUID());
        when(productRepository.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(productRepository.existsBySku("SKU-1")).thenReturn(true);

        assertThatThrownBy(() -> productService.updateProduct(
                existing.getId(), request(null), "SUPPLIER", supplierUserId))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    private ProductRequest request(UUID supplierId) {
        return new ProductRequest("Product", "SKU-1", "desc", "PPE",
                BigDecimal.TEN, "box", true, supplierId);
    }

    private SupplierVerificationResponse verification(UUID userId, boolean verified) {
        return new SupplierVerificationResponse(
                UUID.randomUUID(), userId, "Acme Medical", verified ? "APPROVED" : "SUBMITTED",
                verified, 100, LocalDate.now().plusMonths(6), null, null,
                verified ? List.of() : List.of("LICENSE")
        );
    }
}
