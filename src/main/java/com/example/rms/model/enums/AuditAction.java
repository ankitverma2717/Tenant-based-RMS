package com.example.rms.model.enums;

/**
 * Enum representing audit actions that are logged in the system
 */
public enum AuditAction {
    // User actions
    CREATED_USER,
    UPDATED_USER,
    DELETED_USER,

    // Resource actions
    CREATED_RESOURCE,
    UPDATED_RESOURCE,
    DELETED_RESOURCE,

    // Tenant actions
    CREATED_TENANT,
    UPDATED_TENANT,
    DELETED_TENANT,

    // Authentication actions
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    LOGOUT
}
