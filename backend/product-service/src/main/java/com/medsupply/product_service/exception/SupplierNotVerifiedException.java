package com.medsupply.product_service.exception;

public class SupplierNotVerifiedException extends RuntimeException {
    public SupplierNotVerifiedException(String message) {
        super(message);
    }
}
