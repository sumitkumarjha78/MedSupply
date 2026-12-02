package com.medsupply.supplier_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReviewDecisionRequest(
        @NotBlank(message = "A reason is required")
        @Size(max = 2000, message = "Reason must be at most 2000 characters")
        String reason
) {}
