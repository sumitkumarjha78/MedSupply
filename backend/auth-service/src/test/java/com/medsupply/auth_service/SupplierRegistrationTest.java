package com.medsupply.auth_service;

import com.medsupply.auth_service.config.JwtUtil;
import com.medsupply.auth_service.dto.request.CreateStaffRequest;
import com.medsupply.auth_service.dto.request.LoginRequest;
import com.medsupply.auth_service.dto.request.RegisterSupplierRequest;
import com.medsupply.auth_service.dto.response.AuthResponse;
import com.medsupply.auth_service.dto.response.UserResponse;
import com.medsupply.auth_service.entity.Role;
import com.medsupply.auth_service.entity.User;
import com.medsupply.auth_service.exception.DuplicateEmailException;
import com.medsupply.auth_service.repository.HospitalRepository;
import com.medsupply.auth_service.repository.UserRepository;
import com.medsupply.auth_service.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupplierRegistrationTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private HospitalRepository hospitalRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, hospitalRepository, passwordEncoder, jwtUtil);
    }

    @Test
    void registerSupplierPersistsSupplierWithoutHospital() {
        RegisterSupplierRequest request = new RegisterSupplierRequest(
                "Acme Medical Supply",
                "Ada",
                "Lovelace",
                "  Sales@Acme.Example  ",
                "secret123",
                "secret123"
        );

        when(userRepository.existsByEmail("sales@acme.example")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(UUID.randomUUID());
            return user;
        });

        UserResponse response = authService.registerSupplier(request);

        assertThat(response.role()).isEqualTo(Role.SUPPLIER);
        assertThat(response.email()).isEqualTo("sales@acme.example");
        assertThat(response.hospitalId()).isNull();
        assertThat(response.hospitalName()).isNull();

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getRole()).isEqualTo(Role.SUPPLIER);
        assertThat(userCaptor.getValue().getName()).isEqualTo("Ada Lovelace");
        verify(hospitalRepository, never()).save(any());
    }

    @Test
    void registerSupplierRejectsDuplicateEmail() {
        RegisterSupplierRequest request = new RegisterSupplierRequest(
                "Acme Medical Supply",
                "Ada",
                "Lovelace",
                "sales@acme.example",
                "secret123",
                "secret123"
        );
        when(userRepository.existsByEmail("sales@acme.example")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerSupplier(request))
                .isInstanceOf(DuplicateEmailException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerSupplierRejectsPasswordMismatch() {
        RegisterSupplierRequest request = new RegisterSupplierRequest(
                "Acme Medical Supply",
                "Ada",
                "Lovelace",
                "sales@acme.example",
                "secret123",
                "different"
        );

        assertThatThrownBy(() -> authService.registerSupplier(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("do not match");
        verify(userRepository, never()).save(any());
    }

    @Test
    void supplierLoginDoesNotRequireHospital() {
        User supplier = new User("Ada Lovelace", "sales@acme.example", "encoded", Role.SUPPLIER);
        supplier.setId(UUID.randomUUID());
        when(userRepository.findByEmail("sales@acme.example")).thenReturn(Optional.of(supplier));
        when(passwordEncoder.matches("secret123", "encoded")).thenReturn(true);
        when(jwtUtil.generateToken(supplier, null)).thenReturn("supplier-token");

        AuthResponse response = authService.login(new LoginRequest("sales@acme.example", "secret123"));

        assertThat(response.token()).isEqualTo("supplier-token");
        assertThat(response.role()).isEqualTo(Role.SUPPLIER);
        assertThat(response.hospitalId()).isNull();
        verify(hospitalRepository, never()).findByUserId(any());
    }

    @Test
    void adminCanCreateComplianceOfficerButNotSupplier() {
        User admin = new User("Admin", "admin@medsupply.io", "encoded", Role.ADMIN);
        admin.setId(UUID.randomUUID());

        io.jsonwebtoken.Claims claims = io.jsonwebtoken.Jwts.claims()
                .subject("admin@medsupply.io")
                .add("role", "ADMIN")
                .build();
        when(jwtUtil.parseClaims(anyString())).thenReturn(claims);
        when(userRepository.existsByEmail("officer@medsupply.io")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(UUID.randomUUID());
            return user;
        });

        UserResponse created = authService.createStaffUser(
                "Bearer admin-token",
                new CreateStaffRequest("Officer", "officer@medsupply.io", "secret123",
                        Role.COMPLIANCE_OFFICER));

        assertThat(created.role()).isEqualTo(Role.COMPLIANCE_OFFICER);

        assertThatThrownBy(() -> authService.createStaffUser(
                "Bearer admin-token",
                new CreateStaffRequest("Supplier", "supplier@acme.example", "secret123",
                        Role.SUPPLIER)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Staff role");
    }
}
