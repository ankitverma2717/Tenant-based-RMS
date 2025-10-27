package com.example.rms.service;

import com.example.rms.config.multitenancy.TenantContext;
import com.example.rms.dto.request.ResourceRequest;
import com.example.rms.dto.response.ResourceResponse;
import com.example.rms.exception.QuotaExceededException;
import com.example.rms.exception.ResourceNotFoundException;
import com.example.rms.exception.UnauthorizedException;
import com.example.rms.model.entity.Resource;
import com.example.rms.model.entity.Tenant;
import com.example.rms.model.entity.User;
import com.example.rms.model.enums.UserRole;
import com.example.rms.repository.ResourceRepository;
import com.example.rms.repository.TenantRepository;
import com.example.rms.repository.UserRepository;
import com.example.rms.util.Constants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service for resource management operations
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResourceService {

    private final ResourceRepository resourceRepository;
    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;

    @Value("${app.tenant.max-resources:500}")
    private int defaultTenantMaxResources;

    @Value("${app.user.max-resources:10}")
    private int maxResourcesPerUser;

    @Transactional
    @CacheEvict(value = Constants.CACHE_RESOURCES, allEntries = true)
    public ResourceResponse createResource(ResourceRequest request, Long userId, Long tenantId) {
        log.info("Creating resource: {} for user: {} in tenant: {}", request.getName(), userId, tenantId);

        // Get tenant and set context
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        // Verify user exists and belongs to the tenant
        User user = userRepository.findByIdAndTenantIdAndDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_USER_NOT_FOUND));

        // Check tenant resource quota
        long tenantResourceCount = resourceRepository.countByTenantIdAndDeletedFalse(tenantId);
        if (tenantResourceCount >= tenant.getMaxResources()) {
            throw new QuotaExceededException("Tenant resource", (int) tenantResourceCount, tenant.getMaxResources());
        }

        // Check user resource quota
        long userResourceCount = resourceRepository.countByOwnerIdAndDeletedFalse(userId);
        if (userResourceCount >= maxResourcesPerUser) {
            throw new QuotaExceededException("User resource", (int) userResourceCount, maxResourcesPerUser);
        }

        // Create resource
        Resource resource = Resource.builder()
                .name(request.getName())
                .description(request.getDescription())
                .ownerId(userId)
                .tenantId(tenantId)
                .resourceType(request.getResourceType())
                .metadata(request.getMetadata())
                .build();

        resource = resourceRepository.save(resource);

        log.info("Resource created successfully: {}", resource.getName());

        return mapToResponse(resource, user.getUsername());
    }

    @Transactional
    @CacheEvict(value = Constants.CACHE_RESOURCES, allEntries = true)
    public ResourceResponse updateResource(Long resourceId, ResourceRequest request, Long userId, Long tenantId, UserRole userRole) {
        log.info("Updating resource: {} by user: {}", resourceId, userId);

        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        Resource resource = resourceRepository.findByIdAndTenantIdAndDeletedFalse(resourceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_RESOURCE_NOT_FOUND));

        // Check ownership (only owner can update unless admin)
        if (!resource.getOwnerId().equals(userId) && userRole != UserRole.ADMIN) {
            throw new UnauthorizedException("You can only update your own resources");
        }

        // Update fields
        resource.setName(request.getName());
        resource.setDescription(request.getDescription());
        resource.setResourceType(request.getResourceType());
        resource.setMetadata(request.getMetadata());

        resource = resourceRepository.save(resource);

        User owner = userRepository.findById(resource.getOwnerId()).orElse(null);
        String ownerUsername = owner != null ? owner.getUsername() : "Unknown";

        log.info("Resource updated successfully: {}", resource.getName());

        return mapToResponse(resource, ownerUsername);
    }

    @Transactional
    @CacheEvict(value = Constants.CACHE_RESOURCES, allEntries = true)
    public void deleteResource(Long resourceId, Long userId, Long tenantId, UserRole userRole) {
        log.info("Deleting resource: {} by user: {}", resourceId, userId);

        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        Resource resource = resourceRepository.findByIdAndTenantIdAndDeletedFalse(resourceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_RESOURCE_NOT_FOUND));

        // Check ownership (only owner can delete unless admin)
        if (!resource.getOwnerId().equals(userId) && userRole != UserRole.ADMIN) {
            throw new UnauthorizedException("You can only delete your own resources");
        }

        // Soft delete
        resource.setDeleted(true);
        resourceRepository.save(resource);

        log.info("Resource deleted: {}", resource.getName());
    }

    @Transactional(readOnly = true)
    @Cacheable(value = Constants.CACHE_RESOURCES, key = "#resourceId + '_' + #tenantId")
    public ResourceResponse getResourceById(Long resourceId, Long tenantId) {
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        Resource resource = resourceRepository.findByIdAndTenantIdAndDeletedFalse(resourceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_RESOURCE_NOT_FOUND));

        User owner = userRepository.findById(resource.getOwnerId()).orElse(null);
        String ownerUsername = owner != null ? owner.getUsername() : "Unknown";

        return mapToResponse(resource, ownerUsername);
    }

    @Transactional(readOnly = true)
    @Cacheable(value = Constants.CACHE_RESOURCES, key = "#tenantId + '_page_' + #pageable.pageNumber")
    public Page<ResourceResponse> getAllResources(Long tenantId, Pageable pageable) {
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        Page<Resource> resources = resourceRepository.findByTenantIdAndDeletedFalse(tenantId, pageable);

        return resources.map(resource -> {
            User owner = userRepository.findById(resource.getOwnerId()).orElse(null);
            String ownerUsername = owner != null ? owner.getUsername() : "Unknown";
            return mapToResponse(resource, ownerUsername);
        });
    }

    @Transactional(readOnly = true)
    public Page<ResourceResponse> searchResources(Long tenantId, String name, Long ownerId, Pageable pageable) {
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        Page<Resource> resources = resourceRepository.searchResources(tenantId, name, ownerId, pageable);

        return resources.map(resource -> {
            User owner = userRepository.findById(resource.getOwnerId()).orElse(null);
            String ownerUsername = owner != null ? owner.getUsername() : "Unknown";
            return mapToResponse(resource, ownerUsername);
        });
    }

    private ResourceResponse mapToResponse(Resource resource, String ownerUsername) {
        return ResourceResponse.builder()
                .id(resource.getId())
                .name(resource.getName())
                .description(resource.getDescription())
                .ownerId(resource.getOwnerId())
                .ownerUsername(ownerUsername)
                .tenantId(resource.getTenantId())
                .resourceType(resource.getResourceType())
                .metadata(resource.getMetadata())
                .createdAt(resource.getCreatedAt())
                .updatedAt(resource.getUpdatedAt())
                .build();
    }
}
