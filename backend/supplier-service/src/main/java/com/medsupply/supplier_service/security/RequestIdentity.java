package com.medsupply.supplier_service.security;

import com.medsupply.supplier_service.exception.ForbiddenOperationException;
import jakarta.servlet.http.HttpServletRequest;

import java.util.UUID;

public record RequestIdentity(UUID userId, String role, String email) {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLE = "X-User-Role";
    public static final String HEADER_USER_EMAIL = "X-User-Email";

    public static RequestIdentity from(HttpServletRequest request) {
        String rawUserId = request.getHeader(HEADER_USER_ID);
        String role = request.getHeader(HEADER_USER_ROLE);
        String email = request.getHeader(HEADER_USER_EMAIL);

        if (rawUserId == null || rawUserId.isBlank() || role == null || role.isBlank()) {
            throw new ForbiddenOperationException("Missing authenticated identity headers");
        }

        try {
            return new RequestIdentity(UUID.fromString(rawUserId.trim()), role.trim(), email);
        } catch (IllegalArgumentException ex) {
            throw new ForbiddenOperationException("Invalid authenticated user identity");
        }
    }

    public boolean isSupplier() {
        return "SUPPLIER".equals(role);
    }

    public boolean isComplianceOfficer() {
        return "COMPLIANCE_OFFICER".equals(role);
    }

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
