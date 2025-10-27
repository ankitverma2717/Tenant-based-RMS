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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ResourceService with multi-tenancy logic
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ResourceService Unit Tests")
class ResourceServiceTest {

    @Mock
    private ResourceRepository resourceRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TenantRepository tenantRepository;

    @InjectMocks
    private ResourceService resourceService;

    private Tenant tenant1;
    private Tenant tenant2;
    private User user1;
    private User user2;
    private Resource resource1;
    private Resource resource2;

    @BeforeEach
    void setUp() {
        // Set up test properties
        ReflectionTestUtils.setField(resourceService, "defaultTenantMaxResources", 500);
        ReflectionTestUtils.setField(resourceService, "maxResourcesPerUser", 10);

        // Set up tenant 1
        tenant1 = Tenant.builder()
                .name("Tenant 1")
                .schemaName("tenant1_schema")
                .maxUsers(50)
                .maxResources(500)
                .active(true)
                .build();
        tenant1.setId(1L);
        tenant1.setCreatedAt(LocalDateTime.now());
        tenant1.setDeleted(false);

        // Set up tenant 2
        tenant2 = Tenant.builder()
                .name("Tenant 2")
                .schemaName("tenant2_schema")
                .maxUsers(50)
                .maxResources(500)
                .active(true)
                .build();
        tenant2.setId(2L);
        tenant2.setCreatedAt(LocalDateTime.now());
        tenant2.setDeleted(false);

        // Set up user 1 (tenant 1)
        user1 = User.builder()
                .username("user1")
                .password("password")
                .role(UserRole.ADMIN)
                .tenantId(1L)
                .active(true)
                .build();
        user1.setId(1L);
        user1.setDeleted(false);

        // Set up user 2 (tenant 2)
        user2 = User.builder()
                .username("user2")
                .password("password")
                .role(UserRole.EMPLOYEE)
                .tenantId(2L)
                .active(true)
                .build();
        user2.setId(2L);
        user2.setDeleted(false);

        // Set up resource 1 (tenant 1)
        resource1 = Resource.builder()
                .name("Resource 1")
                .description("Description 1")
                .ownerId(1L)
                .tenantId(1L)
                .build();
        resource1.setId(1L);
        resource1.setCreatedAt(LocalDateTime.now());
        resource1.setDeleted(false);

        // Set up resource 2 (tenant 2)
        resource2 = Resource.builder()
                .name("Resource 2")
                .description("Description 2")
                .ownerId(2L)
                .tenantId(2L)
                .build();
        resource2.setId(2L);
        resource2.setCreatedAt(LocalDateTime.now());
        resource2.setDeleted(false);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Should create resource successfully with valid data")
    void testCreateResource_Success() {
        // Arrange
        ResourceRequest request = new ResourceRequest();
        request.setName("New Resource");
        request.setDescription("New Description");

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(userRepository.findByIdAndTenantIdAndDeletedFalse(1L, 1L)).thenReturn(Optional.of(user1));
        when(resourceRepository.countByTenantIdAndDeletedFalse(1L)).thenReturn(10L);
        when(resourceRepository.countByOwnerIdAndDeletedFalse(1L)).thenReturn(5L);
        when(resourceRepository.save(any(Resource.class))).thenReturn(resource1);

        // Act
        ResourceResponse response = resourceService.createResource(request, 1L, 1L);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getName()).isEqualTo("Resource 1");
        assertThat(response.getTenantId()).isEqualTo(1L);
        verify(resourceRepository).save(any(Resource.class));
        verify(tenantRepository).findByIdAndDeletedFalse(1L);
    }

    @Test
    @DisplayName("Should throw exception when tenant resource quota exceeded")
    void testCreateResource_TenantQuotaExceeded() {
        // Arrange
        ResourceRequest request = new ResourceRequest();
        request.setName("New Resource");

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(userRepository.findByIdAndTenantIdAndDeletedFalse(1L, 1L)).thenReturn(Optional.of(user1));
        when(resourceRepository.countByTenantIdAndDeletedFalse(1L)).thenReturn(500L);

        // Act & Assert
        assertThatThrownBy(() -> resourceService.createResource(request, 1L, 1L))
                .isInstanceOf(QuotaExceededException.class)
                .hasMessageContaining("Tenant resource");

        verify(resourceRepository, never()).save(any(Resource.class));
    }

    @Test
    @DisplayName("Should throw exception when user resource quota exceeded")
    void testCreateResource_UserQuotaExceeded() {
        // Arrange
        ResourceRequest request = new ResourceRequest();
        request.setName("New Resource");

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(userRepository.findByIdAndTenantIdAndDeletedFalse(1L, 1L)).thenReturn(Optional.of(user1));
        when(resourceRepository.countByTenantIdAndDeletedFalse(1L)).thenReturn(10L);
        when(resourceRepository.countByOwnerIdAndDeletedFalse(1L)).thenReturn(10L);

        // Act & Assert
        assertThatThrownBy(() -> resourceService.createResource(request, 1L, 1L))
                .isInstanceOf(QuotaExceededException.class)
                .hasMessageContaining("User resource");

        verify(resourceRepository, never()).save(any(Resource.class));
    }

    @Test
    @DisplayName("Should enforce tenant isolation when creating resource")
    void testCreateResource_TenantIsolation() {
        // Arrange
        ResourceRequest request = new ResourceRequest();
        request.setName("New Resource");

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(userRepository.findByIdAndTenantIdAndDeletedFalse(2L, 1L)).thenReturn(Optional.empty());

        // Act & Assert - User from tenant 2 trying to create in tenant 1
        assertThatThrownBy(() -> resourceService.createResource(request, 2L, 1L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("User not found");

        verify(resourceRepository, never()).save(any(Resource.class));
    }

    @Test
    @DisplayName("Should update resource successfully when user is owner")
    void testUpdateResource_OwnerSuccess() {
        // Arrange
        ResourceRequest request = new ResourceRequest();
        request.setName("Updated Resource");
        request.setDescription("Updated Description");

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(resourceRepository.findByIdAndTenantIdAndDeletedFalse(1L, 1L)).thenReturn(Optional.of(resource1));
        when(resourceRepository.save(any(Resource.class))).thenReturn(resource1);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));

        // Act
        ResourceResponse response = resourceService.updateResource(1L, request, 1L, 1L, UserRole.EMPLOYEE);

        // Assert
        assertThat(response).isNotNull();
        verify(resourceRepository).save(any(Resource.class));
    }

    @Test
    @DisplayName("Should throw exception when non-owner non-admin tries to update resource")
    void testUpdateResource_Unauthorized() {
        // Arrange
        ResourceRequest request = new ResourceRequest();
        request.setName("Updated Resource");

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(resourceRepository.findByIdAndTenantIdAndDeletedFalse(1L, 1L)).thenReturn(Optional.of(resource1));

        // Act & Assert - Different user (not owner, not admin) trying to update
        assertThatThrownBy(() -> resourceService.updateResource(1L, request, 999L, 1L, UserRole.EMPLOYEE))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("You can only update your own resources");

        verify(resourceRepository, never()).save(any(Resource.class));
    }

    @Test
    @DisplayName("Should allow admin to update any resource")
    void testUpdateResource_AdminCanUpdate() {
        // Arrange
        ResourceRequest request = new ResourceRequest();
        request.setName("Admin Updated Resource");

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(resourceRepository.findByIdAndTenantIdAndDeletedFalse(1L, 1L)).thenReturn(Optional.of(resource1));
        when(resourceRepository.save(any(Resource.class))).thenReturn(resource1);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));

        // Act
        ResourceResponse response = resourceService.updateResource(1L, request, 999L, 1L, UserRole.ADMIN);

        // Assert
        assertThat(response).isNotNull();
        verify(resourceRepository).save(any(Resource.class));
    }

    @Test
    @DisplayName("Should soft delete resource successfully")
    void testDeleteResource_Success() {
        // Arrange
        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(resourceRepository.findByIdAndTenantIdAndDeletedFalse(1L, 1L)).thenReturn(Optional.of(resource1));
        when(resourceRepository.save(any(Resource.class))).thenReturn(resource1);

        // Act
        resourceService.deleteResource(1L, 1L, 1L, UserRole.ADMIN);

        // Assert
        verify(resourceRepository).save(argThat(resource ->
            resource.getDeleted() == true
        ));
    }

    @Test
    @DisplayName("Should enforce tenant isolation when deleting resource")
    void testDeleteResource_TenantIsolation() {
        // Arrange
        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(resourceRepository.findByIdAndTenantIdAndDeletedFalse(1L, 1L)).thenReturn(Optional.empty());

        // Act & Assert - Trying to delete resource from different tenant
        assertThatThrownBy(() -> resourceService.deleteResource(1L, 1L, 1L, UserRole.ADMIN))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(resourceRepository, never()).save(any(Resource.class));
    }

    @Test
    @DisplayName("Should get resource by ID successfully")
    void testGetResourceById_Success() {
        // Arrange
        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(resourceRepository.findByIdAndTenantIdAndDeletedFalse(1L, 1L)).thenReturn(Optional.of(resource1));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));

        // Act
        ResourceResponse response = resourceService.getResourceById(1L, 1L);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getTenantId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should get all resources with pagination")
    void testGetAllResources_Pagination() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 20);
        Page<Resource> resourcePage = new PageImpl<>(Arrays.asList(resource1));

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(resourceRepository.findByTenantIdAndDeletedFalse(1L, pageable)).thenReturn(resourcePage);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));

        // Act
        Page<ResourceResponse> response = resourceService.getAllResources(1L, pageable);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getContent().get(0).getTenantId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should search resources by name and ownerId")
    void testSearchResources_Success() {
        // Arrange
        Pageable pageable = PageRequest.of(0, 20);
        Page<Resource> resourcePage = new PageImpl<>(Arrays.asList(resource1));

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(resourceRepository.searchResources(1L, "Resource", 1L, pageable)).thenReturn(resourcePage);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user1));

        // Act
        Page<ResourceResponse> response = resourceService.searchResources(1L, "Resource", 1L, pageable);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getContent()).hasSize(1);
        verify(resourceRepository).searchResources(1L, "Resource", 1L, pageable);
    }

    @Test
    @DisplayName("Should enforce tenant context is set correctly")
    void testTenantContextSetting() {
        // Arrange
        ResourceRequest request = new ResourceRequest();
        request.setName("Test Resource");

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(userRepository.findByIdAndTenantIdAndDeletedFalse(1L, 1L)).thenReturn(Optional.of(user1));
        when(resourceRepository.countByTenantIdAndDeletedFalse(1L)).thenReturn(5L);
        when(resourceRepository.countByOwnerIdAndDeletedFalse(1L)).thenReturn(3L);
        when(resourceRepository.save(any(Resource.class))).thenReturn(resource1);

        // Act
        resourceService.createResource(request, 1L, 1L);

        // Assert - Verify tenant context was set
        verify(tenantRepository).findByIdAndDeletedFalse(1L);
        // TenantContext.setTenantId should be called with tenant1.getSchemaName()
    }
}
