package com.example.rms.controller;

import com.example.rms.aspect.Auditable;
import com.example.rms.dto.request.TenantRequest;
import com.example.rms.dto.response.TenantResponse;
import com.example.rms.model.enums.AuditAction;
import com.example.rms.service.TenantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller for tenant management operations (Super Admin only)
 */
@RestController
@RequestMapping("/api/tenants")
@RequiredArgsConstructor
@Tag(name = "Tenant Management", description = "Tenant management APIs for Super Admin")
@SecurityRequirement(name = "Bearer Authentication")
public class TenantController {

    private final TenantService tenantService;

    @PostMapping
    @Operation(summary = "Create a new tenant", description = "Add a new tenant to the system (Super Admin only)")
    @Auditable(action = AuditAction.CREATED_TENANT, entityType = "Tenant")
    public ResponseEntity<TenantResponse> createTenant(@Valid @RequestBody TenantRequest request) {
        TenantResponse response = tenantService.createTenant(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a tenant", description = "Remove a tenant and all associated data (Super Admin only)")
    @Auditable(action = AuditAction.DELETED_TENANT, entityType = "Tenant")
    public ResponseEntity<Void> deleteTenant(@PathVariable Long id) {
        tenantService.deleteTenant(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get tenant by ID", description = "Retrieve tenant information by ID")
    public ResponseEntity<TenantResponse> getTenantById(@PathVariable Long id) {
        TenantResponse response = tenantService.getTenantById(id);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    @Operation(summary = "Get all tenants", description = "Retrieve all tenants in the system")
    public ResponseEntity<List<TenantResponse>> getAllTenants() {
        List<TenantResponse> tenants = tenantService.getAllTenants();
        return ResponseEntity.ok(tenants);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update tenant", description = "Update tenant limits (Super Admin only)")
    @Auditable(action = AuditAction.UPDATED_TENANT, entityType = "Tenant")
    public ResponseEntity<TenantResponse> updateTenant(
            @PathVariable Long id,
            @Valid @RequestBody com.example.rms.dto.request.UpdateTenantRequest request) {
        TenantResponse response = tenantService.updateTenant(id, request);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update tenant status", description = "Activate or deactivate a tenant (Super Admin only)")
    @Auditable(action = AuditAction.UPDATED_TENANT, entityType = "Tenant")
    public ResponseEntity<TenantResponse> updateTenantStatus(
            @PathVariable Long id,
            @Valid @RequestBody com.example.rms.dto.request.ActivateTenantRequest request) {
        TenantResponse response = tenantService.updateTenantStatus(id, request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/stats")
    @Operation(summary = "Get tenant statistics", description = "Retrieve usage statistics for a tenant")
    public ResponseEntity<com.example.rms.dto.response.TenantStatsResponse> getTenantStats(@PathVariable Long id) {
        com.example.rms.dto.response.TenantStatsResponse response = tenantService.getTenantStats(id);
        return ResponseEntity.ok(response);
    }
}
