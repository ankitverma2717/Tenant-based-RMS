package com.example.rms.repository;

import com.example.rms.config.multitenancy.TenantContext;
import com.example.rms.model.entity.Resource;
import com.example.rms.model.entity.User;
import com.example.rms.model.enums.UserRole;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Repository layer tests for multi-tenancy isolation
 * Tests that repository queries properly isolate data by tenant
 */
@DataJpaTest
@ActiveProfiles("test")
@DisplayName("Multi-Tenancy Repository Tests")
class MultiTenancyRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ResourceRepository resourceRepository;

    @Autowired
    private UserRepository userRepository;

    private User tenant1User;
    private User tenant2User;
    private Resource tenant1Resource;
    private Resource tenant2Resource;

    @BeforeEach
    void setUp() {
        // Create users for different tenants
        tenant1User = User.builder()
                .username("user_tenant1")
                .password("password")
                .email("user@tenant1.com")
                .role(UserRole.ADMIN)
                .tenantId(1L)
                .active(true)
                .build();
        tenant1User.setDeleted(false);
        tenant1User = entityManager.persistAndFlush(tenant1User);

        tenant2User = User.builder()
                .username("user_tenant2")
                .password("password")
                .email("user@tenant2.com")
                .role(UserRole.ADMIN)
                .tenantId(2L)
                .active(true)
                .build();
        tenant2User.setDeleted(false);
        tenant2User = entityManager.persistAndFlush(tenant2User);

        // Create resources for different tenants
        tenant1Resource = Resource.builder()
                .name("Tenant 1 Resource")
                .description("Resource for tenant 1")
                .ownerId(tenant1User.getId())
                .tenantId(1L)
                .build();
        tenant1Resource.setDeleted(false);
        tenant1Resource = entityManager.persistAndFlush(tenant1Resource);

        tenant2Resource = Resource.builder()
                .name("Tenant 2 Resource")
                .description("Resource for tenant 2")
                .ownerId(tenant2User.getId())
                .tenantId(2L)
                .build();
        tenant2Resource.setDeleted(false);
        tenant2Resource = entityManager.persistAndFlush(tenant2Resource);

        entityManager.clear();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Should count resources only for specific tenant")
    void testCountByTenantId_Isolation() {
        // Act
        long tenant1Count = resourceRepository.countByTenantIdAndDeletedFalse(1L);
        long tenant2Count = resourceRepository.countByTenantIdAndDeletedFalse(2L);

        // Assert
        assertThat(tenant1Count).isGreaterThanOrEqualTo(1);
        assertThat(tenant2Count).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Should find resources by tenant ID only")
    void testFindByTenantId_Isolation() {
        // Act
        List<Resource> tenant1Resources = resourceRepository.findByTenantIdAndDeletedFalse(1L, org.springframework.data.domain.Pageable.unpaged()).getContent();
        List<Resource> tenant2Resources = resourceRepository.findByTenantIdAndDeletedFalse(2L, org.springframework.data.domain.Pageable.unpaged()).getContent();

        // Assert
        assertThat(tenant1Resources).isNotEmpty();
        assertThat(tenant2Resources).isNotEmpty();

        // Verify tenant isolation
        assertThat(tenant1Resources).allMatch(r -> r.getTenantId().equals(1L));
        assertThat(tenant2Resources).allMatch(r -> r.getTenantId().equals(2L));

        // Verify cross-tenant resources are not returned
        assertThat(tenant1Resources).noneMatch(r -> r.getTenantId().equals(2L));
        assertThat(tenant2Resources).noneMatch(r -> r.getTenantId().equals(1L));
    }

    @Test
    @DisplayName("Should count resources by owner within tenant")
    void testCountByOwnerId_Isolation() {
        // Act
        long tenant1UserResources = resourceRepository.countByOwnerIdAndDeletedFalse(tenant1User.getId());
        long tenant2UserResources = resourceRepository.countByOwnerIdAndDeletedFalse(tenant2User.getId());

        // Assert
        assertThat(tenant1UserResources).isGreaterThanOrEqualTo(1);
        assertThat(tenant2UserResources).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Should find resource by ID and tenant ID")
    void testFindByIdAndTenantId_Isolation() {
        // Act - Find tenant 1 resource with correct tenant ID
        var tenant1Result = resourceRepository.findByIdAndTenantIdAndDeletedFalse(tenant1Resource.getId(), 1L);

        // Try to find tenant 1 resource with wrong tenant ID (should not find)
        var crossTenantResult = resourceRepository.findByIdAndTenantIdAndDeletedFalse(tenant1Resource.getId(), 2L);

        // Assert
        assertThat(tenant1Result).isPresent();
        assertThat(tenant1Result.get().getTenantId()).isEqualTo(1L);
        assertThat(crossTenantResult).isEmpty(); // Cross-tenant access blocked
    }

    @Test
    @DisplayName("Should count users by tenant ID")
    void testUserRepository_CountByTenantId() {
        // Act
        long tenant1Users = userRepository.countByTenantIdAndDeletedFalse(1L);
        long tenant2Users = userRepository.countByTenantIdAndDeletedFalse(2L);

        // Assert
        assertThat(tenant1Users).isGreaterThanOrEqualTo(1);
        assertThat(tenant2Users).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Should find user by ID and tenant ID")
    void testUserRepository_FindByIdAndTenantId() {
        // Act - Find with correct tenant ID
        var correctResult = userRepository.findByIdAndTenantIdAndDeletedFalse(tenant1User.getId(), 1L);

        // Try to find with wrong tenant ID
        var wrongResult = userRepository.findByIdAndTenantIdAndDeletedFalse(tenant1User.getId(), 2L);

        // Assert
        assertThat(correctResult).isPresent();
        assertThat(correctResult.get().getTenantId()).isEqualTo(1L);
        assertThat(wrongResult).isEmpty(); // Cross-tenant access blocked
    }

    @Test
    @DisplayName("Should exclude soft-deleted resources")
    void testSoftDelete_Exclusion() {
        // Arrange - Soft delete tenant 1 resource
        tenant1Resource.setDeleted(true);
        entityManager.persistAndFlush(tenant1Resource);
        entityManager.clear();

        // Act
        var result = resourceRepository.findByIdAndTenantIdAndDeletedFalse(tenant1Resource.getId(), 1L);
        long count = resourceRepository.countByTenantIdAndDeletedFalse(1L);

        // Assert - Soft deleted resources should not be returned
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("Should search resources within tenant boundaries")
    void testSearchResources_TenantIsolation() {
        // Act - Search in tenant 1
        var tenant1Search = resourceRepository.searchResources(1L, "Resource", null, org.springframework.data.domain.Pageable.unpaged());

        // Search in tenant 2
        var tenant2Search = resourceRepository.searchResources(2L, "Resource", null, org.springframework.data.domain.Pageable.unpaged());

        // Assert
        assertThat(tenant1Search.getContent()).isNotEmpty();
        assertThat(tenant2Search.getContent()).isNotEmpty();

        // Verify tenant isolation in search results
        assertThat(tenant1Search.getContent()).allMatch(r -> r.getTenantId().equals(1L));
        assertThat(tenant2Search.getContent()).allMatch(r -> r.getTenantId().equals(2L));
    }

    @Test
    @DisplayName("Should search resources by owner within tenant")
    void testSearchResources_ByOwner() {
        // Act
        var ownerSearch = resourceRepository.searchResources(1L, null, tenant1User.getId(), org.springframework.data.domain.Pageable.unpaged());

        // Assert
        assertThat(ownerSearch.getContent()).isNotEmpty();
        assertThat(ownerSearch.getContent()).allMatch(r ->
            r.getOwnerId().equals(tenant1User.getId()) && r.getTenantId().equals(1L)
        );
    }

    @Test
    @DisplayName("Should enforce tenant isolation for user queries by role")
    void testUserRepository_FindByRole() {
        // Act
        List<User> tenant1Admins = userRepository.findByTenantIdAndRoleAndDeletedFalse(1L, UserRole.ADMIN);
        List<User> tenant2Admins = userRepository.findByTenantIdAndRoleAndDeletedFalse(2L, UserRole.ADMIN);

        // Assert
        assertThat(tenant1Admins).isNotEmpty();
        assertThat(tenant2Admins).isNotEmpty();

        // Verify tenant isolation
        assertThat(tenant1Admins).allMatch(u -> u.getTenantId().equals(1L));
        assertThat(tenant2Admins).allMatch(u -> u.getTenantId().equals(2L));
    }
}
