package com.example.rms.service;

import com.example.rms.config.multitenancy.TenantContext;
import com.example.rms.dto.request.ActivateTenantRequest;
import com.example.rms.dto.request.TenantRequest;
import com.example.rms.dto.request.UpdateTenantRequest;
import com.example.rms.dto.response.TenantResponse;
import com.example.rms.dto.response.TenantStatsResponse;
import com.example.rms.exception.ResourceNotFoundException;
import com.example.rms.exception.TenantException;
import com.example.rms.model.entity.Tenant;
import com.example.rms.repository.ResourceRepository;
import com.example.rms.repository.TenantRepository;
import com.example.rms.repository.UserRepository;
import com.example.rms.util.Constants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for tenant management operations
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantService {

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final ResourceRepository resourceRepository;
    private final DataSource dataSource;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Transactional
    public TenantResponse createTenant(TenantRequest request) {
        log.info("Creating new tenant: {}", request.getName());

        // Check if tenant name already exists
        if (tenantRepository.existsByName(request.getName())) {
            throw new TenantException("Tenant with name '" + request.getName() + "' already exists");
        }

        // Create schema name
        String schemaName = Constants.TENANT_SCHEMA_PREFIX + request.getName().toLowerCase();

        // Check if schema already exists
        if (tenantRepository.existsBySchemaName(schemaName)) {
            throw new TenantException("Schema '" + schemaName + "' already exists");
        }

        // Create tenant entity
        Tenant tenant = Tenant.builder()
                .name(request.getName())
                .schemaName(schemaName)
                .maxUsers(request.getMaxUsers())
                .maxResources(request.getMaxResources())
                .active(true)
                .build();

        // Save tenant to master schema
        tenant = tenantRepository.save(tenant);

        // Create dedicated schema for the tenant
        createTenantSchema(schemaName);

        // Create admin user for the tenant
        createAdminUser(tenant, request);

        log.info("Tenant created successfully: {} with schema: {}", tenant.getName(), schemaName);

        return mapToResponse(tenant);
    }

    @Transactional
    public void deleteTenant(Long tenantId) {
        log.info("Deleting tenant with ID: {}", tenantId);

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        // Soft delete the tenant
        tenant.setDeleted(true);
        tenant.setActive(false);
        tenantRepository.save(tenant);

        // Optionally drop the schema (commented out for safety)
        // dropTenantSchema(tenant.getSchemaName());

        log.info("Tenant deleted: {}", tenant.getName());
    }

    @Transactional(readOnly = true)
    public TenantResponse getTenantById(Long tenantId) {
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));
        return mapToResponse(tenant);
    }

    @Transactional(readOnly = true)
    public List<TenantResponse> getAllTenants() {
        return tenantRepository.findAll().stream()
                .filter(tenant -> !tenant.getDeleted())
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private void createTenantSchema(String schemaName) {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {

            // Create schema
            statement.execute("CREATE SCHEMA IF NOT EXISTS " + schemaName);

            // Create tables in the new schema
            statement.execute("CREATE TABLE IF NOT EXISTS " + schemaName + ".users (" +
                    "id BIGSERIAL PRIMARY KEY, " +
                    "username VARCHAR(255) NOT NULL, " +
                    "password VARCHAR(255) NOT NULL, " +
                    "role VARCHAR(50) NOT NULL, " +
                    "tenant_id BIGINT NOT NULL, " +
                    "email VARCHAR(255), " +
                    "full_name VARCHAR(255), " +
                    "active BOOLEAN NOT NULL DEFAULT true, " +
                    "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, " +
                    "updated_at TIMESTAMP, " +
                    "deleted BOOLEAN NOT NULL DEFAULT false, " +
                    "UNIQUE(username, tenant_id)" +
                    ")");

            statement.execute("CREATE TABLE IF NOT EXISTS " + schemaName + ".resources (" +
                    "id BIGSERIAL PRIMARY KEY, " +
                    "name VARCHAR(255) NOT NULL, " +
                    "description TEXT, " +
                    "owner_id BIGINT NOT NULL, " +
                    "tenant_id BIGINT NOT NULL, " +
                    "resource_type VARCHAR(255), " +
                    "metadata TEXT, " +
                    "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, " +
                    "updated_at TIMESTAMP, " +
                    "deleted BOOLEAN NOT NULL DEFAULT false" +
                    ")");

            statement.execute("CREATE INDEX IF NOT EXISTS idx_resource_owner ON " + schemaName + ".resources(owner_id)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_resource_tenant ON " + schemaName + ".resources(tenant_id)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_resource_name ON " + schemaName + ".resources(name)");

            statement.execute("CREATE TABLE IF NOT EXISTS " + schemaName + ".audit_logs (" +
                    "id BIGSERIAL PRIMARY KEY, " +
                    "user_id BIGINT NOT NULL, " +
                    "action VARCHAR(100) NOT NULL, " +
                    "entity_type VARCHAR(100), " +
                    "entity_id BIGINT, " +
                    "details TEXT, " +
                    "ip_address VARCHAR(50), " +
                    "timestamp TIMESTAMP NOT NULL, " +
                    "tenant_id BIGINT NOT NULL" +
                    ")");

            statement.execute("CREATE INDEX IF NOT EXISTS idx_audit_user ON " + schemaName + ".audit_logs(user_id)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_audit_action ON " + schemaName + ".audit_logs(action)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_audit_timestamp ON " + schemaName + ".audit_logs(timestamp)");

            log.info("Schema and tables created successfully for: {}", schemaName);

        } catch (SQLException e) {
            log.error("Failed to create schema: {}", schemaName, e);
            throw new TenantException("Failed to create tenant schema: " + e.getMessage(), e);
        }
    }

    private void dropTenantSchema(String schemaName) {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("DROP SCHEMA IF EXISTS " + schemaName + " CASCADE");
            log.info("Schema dropped successfully: {}", schemaName);
        } catch (SQLException e) {
            log.error("Failed to drop schema: {}", schemaName, e);
            throw new TenantException("Failed to drop tenant schema: " + e.getMessage(), e);
        }
    }

    private void createAdminUser(Tenant tenant, TenantRequest request) {
        log.info("Creating admin user for tenant: {}", tenant.getName());

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {

            // Encode password
            String encodedPassword = passwordEncoder.encode(request.getAdminPassword());

            // Insert admin user directly into tenant schema using raw SQL
            String insertSql = String.format(
                    "INSERT INTO %s.users (username, password, email, full_name, role, tenant_id, active, created_at, deleted) " +
                            "VALUES ('%s', '%s', '%s', 'Administrator', 'ADMIN', %d, true, CURRENT_TIMESTAMP, false)",
                    tenant.getSchemaName(),
                    request.getAdminUsername().replace("'", "''"),  // Escape single quotes
                    encodedPassword.replace("'", "''"),
                    request.getAdminEmail().replace("'", "''"),
                    tenant.getId()
            );

            statement.execute(insertSql);

            log.info("Admin user created successfully for tenant: {}", tenant.getName());

        } catch (SQLException e) {
            log.error("Failed to create admin user for tenant: {}", tenant.getName(), e);
            throw new TenantException("Failed to create admin user: " + e.getMessage(), e);
        }
    }

    @Transactional
    public TenantResponse updateTenant(Long tenantId, UpdateTenantRequest request) {
        log.info("Updating tenant with ID: {}", tenantId);

        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        // Update fields if provided
        if (request.getMaxUsers() != null) {
            tenant.setMaxUsers(request.getMaxUsers());
        }
        if (request.getMaxResources() != null) {
            tenant.setMaxResources(request.getMaxResources());
        }

        tenant = tenantRepository.save(tenant);
        log.info("Tenant updated successfully: {}", tenant.getName());

        return mapToResponse(tenant);
    }

    @Transactional
    public TenantResponse updateTenantStatus(Long tenantId, ActivateTenantRequest request) {
        log.info("Updating tenant status for ID: {} to {}", tenantId, request.getActive());

        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        tenant.setActive(request.getActive());
        tenant = tenantRepository.save(tenant);

        log.info("Tenant status updated: {} is now {}", tenant.getName(), request.getActive() ? "active" : "inactive");

        return mapToResponse(tenant);
    }

    @Transactional(readOnly = true)
    public TenantStatsResponse getTenantStats(Long tenantId) {
        log.info("Getting stats for tenant ID: {}", tenantId);

        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        // Set tenant context for querying tenant-specific data
        TenantContext.setTenantId(tenant.getSchemaName(), tenantId);

        try {
            // Get counts from repositories
            long currentUsers = userRepository.countByTenantIdAndDeletedFalse(tenantId);
            long currentResources = resourceRepository.countByTenantIdAndDeletedFalse(tenantId);

            // Calculate usage percentages
            double userUsagePercentage = (tenant.getMaxUsers() > 0)
                    ? (currentUsers * 100.0) / tenant.getMaxUsers()
                    : 0.0;
            double resourceUsagePercentage = (tenant.getMaxResources() > 0)
                    ? (currentResources * 100.0) / tenant.getMaxResources()
                    : 0.0;

            return TenantStatsResponse.builder()
                    .tenantId(tenant.getId())
                    .tenantName(tenant.getName())
                    .currentUsers(currentUsers)
                    .maxUsers(tenant.getMaxUsers())
                    .currentResources(currentResources)
                    .maxResources(tenant.getMaxResources())
                    .active(tenant.getActive())
                    .userUsagePercentage(Math.round(userUsagePercentage * 100.0) / 100.0)
                    .resourceUsagePercentage(Math.round(resourceUsagePercentage * 100.0) / 100.0)
                    .build();
        } finally {
            TenantContext.clear();
        }
    }

    private TenantResponse mapToResponse(Tenant tenant) {
        return TenantResponse.builder()
                .id(tenant.getId())
                .name(tenant.getName())
                .schemaName(tenant.getSchemaName())
                .maxUsers(tenant.getMaxUsers())
                .maxResources(tenant.getMaxResources())
                .active(tenant.getActive())
                .createdAt(tenant.getCreatedAt())
                .updatedAt(tenant.getUpdatedAt())
                .build();
    }
}
