package com.medsupply.supplier_service.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "supplier_review_audits")
@Getter
@Setter
@NoArgsConstructor
public class SupplierReviewAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "supplier_id", nullable = false)
    private UUID supplierId;

    @Column(name = "actor_id", nullable = false)
    private UUID actorId;

    @Column(name = "actor_role", nullable = false, length = 40)
    private String actorRole;

    @Column(nullable = false, length = 60)
    private String action;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 30)
    private SupplierStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", length = 30)
    private SupplierStatus newStatus;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "document_id")
    private UUID documentId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public SupplierReviewAudit(
            UUID supplierId,
            UUID actorId,
            String actorRole,
            String action,
            SupplierStatus previousStatus,
            SupplierStatus newStatus,
            String reason) {
        this(supplierId, actorId, actorRole, action, previousStatus, newStatus, reason, null);
    }

    public SupplierReviewAudit(
            UUID supplierId,
            UUID actorId,
            String actorRole,
            String action,
            SupplierStatus previousStatus,
            SupplierStatus newStatus,
            String reason,
            UUID documentId) {
        this.supplierId = supplierId;
        this.actorId = actorId;
        this.actorRole = actorRole;
        this.action = action;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.reason = reason;
        this.documentId = documentId;
    }
}
