package com.medsupply.supplier_service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(
        name = "suppliers",
        uniqueConstraints = @UniqueConstraint(name = "uk_suppliers_user_id", columnNames = "user_id")
)
@Getter
@Setter
@NoArgsConstructor
public class Supplier {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "legal_business_name", length = 200)
    private String legalBusinessName;

    @Column(name = "dba_name", length = 200)
    private String dbaName;

    @Enumerated(EnumType.STRING)
    @Column(name = "business_type", length = 40)
    private BusinessType businessType;

    @Column(name = "contact_first_name", length = 60)
    private String contactFirstName;

    @Column(name = "contact_last_name", length = 60)
    private String contactLastName;

    @Column(name = "contact_email", length = 150)
    private String contactEmail;

    @Column(name = "contact_phone", length = 30)
    private String contactPhone;

    @Column(name = "address_line1", length = 200)
    private String addressLine1;

    @Column(name = "address_line2", length = 200)
    private String addressLine2;

    @Column(length = 100)
    private String city;

    @Enumerated(EnumType.STRING)
    @Column(length = 2)
    private UsState state;

    @Column(name = "postal_code", length = 15)
    private String postalCode;

    @Column(length = 2)
    private String country = "US";

    @Column(length = 20)
    private String ein;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "supplier_declared_states",
            joinColumns = @JoinColumn(name = "supplier_id"))
    @Column(name = "state", length = 2)
    @Enumerated(EnumType.STRING)
    private Set<UsState> declaredStates = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "supplier_product_categories",
            joinColumns = @JoinColumn(name = "supplier_id"))
    @Column(name = "category", length = 40)
    @Enumerated(EnumType.STRING)
    private Set<ProductCategory> productCategories = new HashSet<>();

    @Column(name = "completion_percentage", nullable = false)
    private int completionPercentage;

    @Column(name = "business_identity_complete", nullable = false)
    private boolean businessIdentityComplete;

    @Column(name = "contact_complete", nullable = false)
    private boolean contactComplete;

    @Column(name = "address_complete", nullable = false)
    private boolean addressComplete;

    @Column(name = "regulatory_scope_complete", nullable = false)
    private boolean regulatoryScopeComplete;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SupplierStatus status = SupplierStatus.DRAFT;

    @Column(name = "reviewer_reason", columnDefinition = "TEXT")
    private String reviewerReason;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = SupplierStatus.DRAFT;
        }
        if (this.country == null) {
            this.country = "US";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Supplier(UUID userId) {
        this.userId = userId;
    }
}
