package com.medsupply.supplier_service.dto.request;

import com.medsupply.supplier_service.entity.BusinessType;
import com.medsupply.supplier_service.entity.ProductCategory;
import com.medsupply.supplier_service.entity.UsState;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record SupplierProfileRequest(
        @NotBlank(message = "Legal business name is required")
        @Size(max = 200, message = "Legal business name must be at most 200 characters")
        String legalBusinessName,

        @Size(max = 200, message = "DBA name must be at most 200 characters")
        String dbaName,

        @NotNull(message = "Business type is required")
        BusinessType businessType,

        @NotBlank(message = "Contact first name is required")
        @Size(max = 60, message = "Contact first name must be at most 60 characters")
        String contactFirstName,

        @NotBlank(message = "Contact last name is required")
        @Size(max = 60, message = "Contact last name must be at most 60 characters")
        String contactLastName,

        @NotBlank(message = "Contact email is required")
        @Email(message = "Invalid contact email format")
        String contactEmail,

        @NotBlank(message = "Contact phone is required")
        @Size(max = 30, message = "Contact phone must be at most 30 characters")
        String contactPhone,

        @NotBlank(message = "Address line 1 is required")
        @Size(max = 200, message = "Address line 1 must be at most 200 characters")
        String addressLine1,

        @Size(max = 200, message = "Address line 2 must be at most 200 characters")
        String addressLine2,

        @NotBlank(message = "City is required")
        @Size(max = 100, message = "City must be at most 100 characters")
        String city,

        @NotNull(message = "State is required")
        UsState state,

        @NotBlank(message = "Postal code is required")
        @Size(max = 15, message = "Postal code must be at most 15 characters")
        String postalCode,

        @NotBlank(message = "EIN is required")
        @Pattern(regexp = "^\\d{2}-?\\d{7}$", message = "EIN must be 9 digits, optionally with a dash")
        String ein,

        @NotEmpty(message = "At least one declared state is required")
        Set<UsState> declaredStates,

        @NotEmpty(message = "At least one product category is required")
        Set<ProductCategory> productCategories
) {}
