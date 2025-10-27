package com.example.rms.model.entity;

import com.example.rms.model.enums.UserRole;
import jakarta.persistence.*;
import lombok.*;

/**
 * User entity representing users within a tenant
 * Stored in tenant-specific schemas
 */
@Entity
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"username", "tenant_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity {

    @Column(name = "username", nullable = false)
    private String username;

    @Column(name = "password", nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private UserRole role;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "email")
    private String email;

    @Column(name = "full_name")
    private String fullName;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;
}
