package com.example.rms.config.multitenancy;

import com.example.rms.util.Constants;
import lombok.extern.slf4j.Slf4j;

/**
 * Thread-local storage for the current tenant identifier
 */
@Slf4j
public class TenantContext {

    private static final ThreadLocal<String> CURRENT_TENANT = new ThreadLocal<>();
    private static final ThreadLocal<Long> CURRENT_TENANT_ID = new ThreadLocal<>();

    public static void setTenantId(String tenantId) {
        log.debug("Setting tenant to: {}", tenantId);
        CURRENT_TENANT.set(tenantId);
    }

    public static void setTenantId(String tenantId, Long tenantIdLong) {
        log.debug("Setting tenant to: {} (ID: {})", tenantId, tenantIdLong);
        CURRENT_TENANT.set(tenantId);
        CURRENT_TENANT_ID.set(tenantIdLong);
    }

    public static String getTenantId() {
        String tenantId = CURRENT_TENANT.get();
        log.debug("Getting tenant: {}", tenantId);
        return tenantId != null ? tenantId : Constants.MASTER_SCHEMA;
    }

    public static Long getTenantIdLong() {
        return CURRENT_TENANT_ID.get();
    }

    public static void clear() {
        log.debug("Clearing tenant context");
        CURRENT_TENANT.remove();
        CURRENT_TENANT_ID.remove();
    }

    public static boolean hasTenant() {
        return CURRENT_TENANT.get() != null;
    }
}
