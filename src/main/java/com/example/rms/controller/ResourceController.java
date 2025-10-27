package com.example.rms.controller;

import com.example.rms.aspect.Auditable;
import com.example.rms.dto.request.ResourceRequest;
import com.example.rms.dto.response.ResourceResponse;
import com.example.rms.model.enums.AuditAction;
import com.example.rms.model.enums.UserRole;
import com.example.rms.service.ResourceService;
import com.example.rms.util.Constants;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

/**
 * Controller for resource management operations
 */
@RestController
@RequestMapping("/api/resources")
@RequiredArgsConstructor
@Tag(name = "Resource Management", description = "Resource management APIs")
@SecurityRequirement(name = "Bearer Authentication")
public class ResourceController {

    private final ResourceService resourceService;

    @PostMapping
    @Operation(summary = "Create a new resource", description = "Add a new resource (Admin/Manager only)")
    @Auditable(action = AuditAction.CREATED_RESOURCE, entityType = "Resource")
    public ResponseEntity<ResourceResponse> createResource(
            @Valid @RequestBody ResourceRequest request,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId,
            Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        ResourceResponse response = resourceService.createResource(request, userId, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a resource", description = "Update an existing resource (Admin/Manager only, or owner)")
    @Auditable(action = AuditAction.UPDATED_RESOURCE, entityType = "Resource")
    public ResponseEntity<ResourceResponse> updateResource(
            @PathVariable Long id,
            @Valid @RequestBody ResourceRequest request,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId,
            Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        UserRole role = extractUserRole(authentication);
        ResourceResponse response = resourceService.updateResource(id, request, userId, tenantId, role);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a resource", description = "Remove a resource (Admin/Manager only, or owner)")
    @Auditable(action = AuditAction.DELETED_RESOURCE, entityType = "Resource")
    public ResponseEntity<Void> deleteResource(
            @PathVariable Long id,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId,
            Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        UserRole role = extractUserRole(authentication);
        resourceService.deleteResource(id, userId, tenantId, role);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get resource by ID", description = "Retrieve resource information by ID")
    public ResponseEntity<ResourceResponse> getResourceById(
            @PathVariable Long id,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId) {
        ResourceResponse response = resourceService.getResourceById(id, tenantId);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    @Operation(summary = "Get all resources", description = "List all resources within the tenant with pagination")
    public ResponseEntity<Page<ResourceResponse>> getAllResources(
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId,
            @Parameter(description = "Page number (0-indexed)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Sort by field") @RequestParam(defaultValue = "id") String sortBy,
            @Parameter(description = "Sort direction (asc/desc)") @RequestParam(defaultValue = "desc") String direction) {

        Sort.Direction sortDirection = direction.equalsIgnoreCase("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(sortDirection, sortBy));

        Page<ResourceResponse> resources = resourceService.getAllResources(tenantId, pageable);
        return ResponseEntity.ok(resources);
    }

    @GetMapping("/search")
    @Operation(summary = "Search resources", description = "Search resources by name and/or owner with pagination")
    public ResponseEntity<Page<ResourceResponse>> searchResources(
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId,
            @Parameter(description = "Resource name (partial match)") @RequestParam(required = false) String name,
            @Parameter(description = "Owner ID") @RequestParam(required = false) Long ownerId,
            @Parameter(description = "Page number (0-indexed)") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Sort by field") @RequestParam(defaultValue = "id") String sortBy,
            @Parameter(description = "Sort direction (asc/desc)") @RequestParam(defaultValue = "desc") String direction) {

        Sort.Direction sortDirection = direction.equalsIgnoreCase("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(sortDirection, sortBy));

        Page<ResourceResponse> resources = resourceService.searchResources(tenantId, name, ownerId, pageable);
        return ResponseEntity.ok(resources);
    }

    private UserRole extractUserRole(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(auth -> auth.startsWith("ROLE_"))
                .map(auth -> auth.substring(5))
                .map(UserRole::valueOf)
                .findFirst()
                .orElse(UserRole.EMPLOYEE);
    }
}
