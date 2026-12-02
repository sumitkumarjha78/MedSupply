package com.medsupply.supplier_service.exception;

public class DocumentValidationException extends RuntimeException {

    private final boolean payloadTooLarge;

    public DocumentValidationException(String message) {
        this(message, false);
    }

    private DocumentValidationException(String message, boolean payloadTooLarge) {
        super(message);
        this.payloadTooLarge = payloadTooLarge;
    }

    public static DocumentValidationException payloadTooLarge(String message) {
        return new DocumentValidationException(message, true);
    }

    public boolean isPayloadTooLarge() {
        return payloadTooLarge;
    }
}
