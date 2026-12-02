package com.medsupply.auth_service.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterSupplierRequest(
        @NotBlank(message = "Legal business name is required")
        @Size(max = 200, message = "Legal business name must be at most 200 characters")
        String legalBusinessName,

        @NotBlank(message = "Contact first name is required")
        @Size(max = 60, message = "Contact first name must be at most 60 characters")
        String contactFirstName,

        @NotBlank(message = "Contact last name is required")
        @Size(max = 60, message = "Contact last name must be at most 60 characters")
        String contactLastName,

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "Password must be at least 6 characters")
        String password,

        @NotBlank(message = "Confirm password is required")
        @Size(min = 6, message = "Confirm password must be at least 6 characters")
        String confirmPassword
) {}
