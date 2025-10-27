package com.example.rms.model.enums;

/**
 * Enum representing user roles in the multi-tenant system
 * ADMIN: Can manage users and resources within their tenant
 * MANAGER: Can manage resources but cannot manage users
 * EMPLOYEE: Can view resources only
 */
public enum UserRole {
    ADMIN,
    MANAGER,
    EMPLOYEE
}
