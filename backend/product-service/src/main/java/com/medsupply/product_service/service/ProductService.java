package com.medsupply.product_service.service;

import com.medsupply.product_service.client.SupplierVerificationClient;
import com.medsupply.product_service.dto.request.ProductRequest;
import com.medsupply.product_service.dto.response.ProductResponse;
import com.medsupply.product_service.dto.response.SupplierVerificationResponse;
import com.medsupply.product_service.entity.Product;
import com.medsupply.product_service.exception.DuplicateSkuException;
import com.medsupply.product_service.exception.ForbiddenOperationException;
import com.medsupply.product_service.exception.ResourceNotFoundException;
import com.medsupply.product_service.exception.SupplierNotVerifiedException;
import com.medsupply.product_service.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final SupplierVerificationClient supplierVerificationClient;

    public ProductService(
            ProductRepository productRepository,
            SupplierVerificationClient supplierVerificationClient) {
        this.productRepository = productRepository;
        this.supplierVerificationClient = supplierVerificationClient;
    }

    public ProductResponse createProduct(ProductRequest request) {
        return createProduct(request, null, null);
    }

    public ProductResponse createProduct(
            ProductRequest request, String role, UUID userId) {
        String normalizedSku = request.sku().trim().toUpperCase();
        if (productRepository.existsBySku(normalizedSku)) {
            throw new DuplicateSkuException("Product with SKU already exists: " + normalizedSku);
        }

        UUID supplierId = resolveSupplierId(request.supplierId(), role, userId);
        Product product = new Product(
                request.productName().trim(),
                normalizedSku,
                request.description() != null ? request.description().trim() : null,
                request.category().trim(),
                request.unitPrice(),
                request.unitOfMeasurement().trim().toUpperCase(),
                request.active() != null ? request.active() : true
        );
        product.setSupplierId(supplierId);
        return toResponse(productRepository.save(product));
    }

    public List<ProductResponse> getAllProducts() {
        return productRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public ProductResponse getProductById(UUID id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
        return toResponse(product);
    }

    public ProductResponse updateProduct(UUID id, ProductRequest request) {
        return updateProduct(id, request, null, null);
    }

    public ProductResponse updateProduct(
            UUID id, ProductRequest request, String role, UUID userId) {
        Product existing = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));

        String normalizedSku = request.sku().trim().toUpperCase();
        if (!existing.getSku().equals(normalizedSku) && productRepository.existsBySku(normalizedSku)) {
            throw new DuplicateSkuException("Product with SKU already exists: " + normalizedSku);
        }

        existing.setProductName(request.productName().trim());
        existing.setSku(normalizedSku);
        existing.setDescription(request.description() != null ? request.description().trim() : null);
        existing.setCategory(request.category().trim());
        existing.setUnitPrice(request.unitPrice());
        existing.setUnitOfMeasurement(request.unitOfMeasurement().trim().toUpperCase());
        existing.setSupplierId(resolveSupplierIdForUpdate(
                existing.getSupplierId(), request.supplierId(), role, userId));
        if (request.active() != null) {
            existing.setActive(request.active());
        }

        return toResponse(productRepository.save(existing));
    }

    public void deleteProduct(UUID id) {
        if (!productRepository.existsById(id)) {
            throw new ResourceNotFoundException("Product not found with id: " + id);
        }
        productRepository.deleteById(id);
    }

    private ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getProductName(),
                product.getSku(),
                product.getDescription(),
                product.getCategory(),
                product.getUnitPrice(),
                product.getUnitOfMeasurement(),
                product.getActive(),
                product.getSupplierId(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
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
        if (role != null && !"ADMIN".equals(role)) {
            throw new ForbiddenOperationException(
                    "Only ADMIN or SUPPLIER accounts may manage products");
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
                        "Suppliers may only update their own products");
            }
            requireVerifiedSupplier(userId);
            return userId;
        }
        if (role != null && !"ADMIN".equals(role)) {
            throw new ForbiddenOperationException(
                    "Only ADMIN or SUPPLIER accounts may manage products");
        }
        if (requestedSupplierId != null) {
            requireVerifiedSupplier(requestedSupplierId);
            return requestedSupplierId;
        }
        return existingSupplierId;
    }

    private void requireVerifiedSupplier(UUID supplierUserId) {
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
