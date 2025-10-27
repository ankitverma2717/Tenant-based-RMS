package com.example.rms.model.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * Tenant entity representing an organization in the multi-tenant system
 * Stored in the master schema (public)
 */
@Entity
@Table(name = "tenants", schema = "public")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tenant extends BaseEntity {

    @Column(name = "name", nullable = false, unique = true)
    private String name;

    @Column(name = "schema_name", nullable = false, unique = true)
    private String schemaName;

    @Column(name = "max_users", nullable = false)
    @Builder.Default
    private Integer maxUsers = 50;

    @Column(name = "max_resources", nullable = false)
    @Builder.Default
    private Integer maxResources = 500;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;
}
