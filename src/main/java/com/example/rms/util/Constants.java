package com.example.rms.util;

/**
 * Application-wide constants
 */
public final class Constants {

    private Constants() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }

    // Tenant Header
    public static final String TENANT_HEADER = "X-Tenant-ID";

    // Master Schema
    public static final String MASTER_SCHEMA = "public";

    // Schema Prefix for tenants
    public static final String TENANT_SCHEMA_PREFIX = "tenant_";

    // JWT Constants
    public static final String JWT_HEADER = "Authorization";
    public static final String JWT_PREFIX = "Bearer ";
    public static final String JWT_CLAIM_USER_ID = "userId";
    public static final String JWT_CLAIM_TENANT_ID = "tenantId";
    public static final String JWT_CLAIM_ROLE = "role";

    // Default values
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int DEFAULT_PAGE_NUMBER = 0;

    // Cache names
    public static final String CACHE_TENANTS = "tenants";
    public static final String CACHE_USERS = "users";
    public static final String CACHE_RESOURCES = "resources";

    // Error messages
    public static final String ERROR_TENANT_NOT_FOUND = "Tenant not found";
    public static final String ERROR_USER_NOT_FOUND = "User not found";
    public static final String ERROR_RESOURCE_NOT_FOUND = "Resource not found";
    public static final String ERROR_UNAUTHORIZED = "Unauthorized access";
    public static final String ERROR_TENANT_QUOTA_EXCEEDED = "Tenant quota exceeded";
    public static final String ERROR_USER_QUOTA_EXCEEDED = "User resource quota exceeded";
    public static final String ERROR_INVALID_CREDENTIALS = "Invalid username or password";
}
