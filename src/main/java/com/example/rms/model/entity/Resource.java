package com.example.rms.model.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * Resource entity representing resources managed by users within a tenant
 * Stored in tenant-specific schemas
 */
@Entity
@Table(name = "resources", indexes = {
        @Index(name = "idx_resource_owner", columnList = "owner_id"),
        @Index(name = "idx_resource_tenant", columnList = "tenant_id"),
        @Index(name = "idx_resource_name", columnList = "name")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Resource extends BaseEntity {

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", insertable = false, updatable = false)
    private User owner;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "resource_type")
    private String resourceType;

    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;
}
