package com.example.rms.config.multitenancy;

import com.example.rms.util.Constants;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * Interceptor to extract tenant ID from request headers
 * and set it in TenantContext before request processing
 * Uses JDBC directly to avoid circular dependency with JPA
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TenantInterceptor implements HandlerInterceptor {

    private final DataSource dataSource;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String tenantIdHeader = request.getHeader(Constants.TENANT_HEADER);

        if (tenantIdHeader != null && !tenantIdHeader.isEmpty()) {
            log.debug("Tenant ID from header: {}", tenantIdHeader);
            try {
                // Look up tenant by ID to get the actual schema name using JDBC
                Long tenantId = Long.parseLong(tenantIdHeader);
                String schemaName = getTenantSchemaName(tenantId);

                if (schemaName != null) {
                    log.debug("Setting tenant schema to: {}", schemaName);
                    TenantContext.setTenantId(schemaName, tenantId);
                } else {
                    log.warn("Tenant not found for ID: {}, using master schema", tenantId);
                    TenantContext.setTenantId(Constants.MASTER_SCHEMA);
                }
            } catch (NumberFormatException e) {
                log.error("Invalid tenant ID format: {}", tenantIdHeader);
                TenantContext.setTenantId(Constants.MASTER_SCHEMA);
            } catch (Exception e) {
                log.error("Error looking up tenant: {}", e.getMessage());
                TenantContext.setTenantId(Constants.MASTER_SCHEMA);
            }
        } else {
            log.debug("No tenant ID in header, using master schema");
            TenantContext.setTenantId(Constants.MASTER_SCHEMA);
        }

        return true;
    }

    /**
     * Query tenant schema name directly using JDBC to avoid triggering JPA/Hibernate multi-tenancy
     */
    private String getTenantSchemaName(Long tenantId) {
        String sql = "SELECT schema_name FROM public.tenants WHERE id = ? AND deleted = false AND active = true";

        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, tenantId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getString("schema_name");
                }
            }
        } catch (Exception e) {
            log.error("Error querying tenant schema name for ID: {}", tenantId, e);
        }

        return null;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView modelAndView) {
        // No action needed
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        TenantContext.clear();
    }
}
