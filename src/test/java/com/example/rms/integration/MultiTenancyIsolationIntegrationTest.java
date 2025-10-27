package com.example.rms.integration;

import com.example.rms.dto.request.LoginRequest;
import com.example.rms.dto.request.ResourceRequest;
import com.example.rms.dto.response.LoginResponse;
import com.example.rms.dto.response.ResourceResponse;
import com.example.rms.model.entity.Resource;
import com.example.rms.model.entity.Tenant;
import com.example.rms.model.entity.User;
import com.example.rms.model.enums.UserRole;
import com.example.rms.repository.ResourceRepository;
import com.example.rms.repository.TenantRepository;
import com.example.rms.repository.UserRepository;
import com.example.rms.security.JwtUtil;
import com.example.rms.util.Constants;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for multi-tenancy isolation
 * Tests that users from one tenant cannot access resources from another tenant
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Multi-Tenancy Isolation Integration Tests")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MultiTenancyIsolationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ResourceRepository resourceRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    private Tenant tenant1;
    private Tenant tenant2;
    private User user1Tenant1;
    private User user2Tenant1;
    private User user1Tenant2;
    private Resource resource1Tenant1;
    private Resource resource1Tenant2;
    private String token1Tenant1;
    private String token2Tenant1;
    private String token1Tenant2;

    @BeforeAll
    void setupTestData() {
        // Create tenant 1
        tenant1 = Tenant.builder()
                .name("Tenant1")
                .schemaName("tenant_tenant1")
                .maxUsers(50)
                .maxResources(500)
                .active(true)
                .build();
        tenant1.setDeleted(false);
        tenant1 = tenantRepository.save(tenant1);

        // Create tenant 2
        tenant2 = Tenant.builder()
                .name("Tenant2")
                .schemaName("tenant_tenant2")
                .maxUsers(50)
                .maxResources(500)
                .active(true)
                .build();
        tenant2.setDeleted(false);
        tenant2 = tenantRepository.save(tenant2);

        // Create users for tenant 1
        user1Tenant1 = User.builder()
                .username("user1_tenant1")
                .password(passwordEncoder.encode("password123"))
                .email("user1@tenant1.com")
                .role(UserRole.ADMIN)
                .tenantId(tenant1.getId())
                .active(true)
                .build();
        user1Tenant1.setDeleted(false);
        user1Tenant1 = userRepository.save(user1Tenant1);

        user2Tenant1 = User.builder()
                .username("user2_tenant1")
                .password(passwordEncoder.encode("password123"))
                .email("user2@tenant1.com")
                .role(UserRole.EMPLOYEE)
                .tenantId(tenant1.getId())
                .active(true)
                .build();
        user2Tenant1.setDeleted(false);
        user2Tenant1 = userRepository.save(user2Tenant1);

        // Create user for tenant 2
        user1Tenant2 = User.builder()
                .username("user1_tenant2")
                .password(passwordEncoder.encode("password123"))
                .email("user1@tenant2.com")
                .role(UserRole.ADMIN)
                .tenantId(tenant2.getId())
                .active(true)
                .build();
        user1Tenant2.setDeleted(false);
        user1Tenant2 = userRepository.save(user1Tenant2);

        // Create resources for tenant 1
        resource1Tenant1 = Resource.builder()
                .name("Resource 1 - Tenant 1")
                .description("Description for tenant 1 resource")
                .ownerId(user1Tenant1.getId())
                .tenantId(tenant1.getId())
                .build();
        resource1Tenant1.setDeleted(false);
        resource1Tenant1 = resourceRepository.save(resource1Tenant1);

        // Create resource for tenant 2
        resource1Tenant2 = Resource.builder()
                .name("Resource 1 - Tenant 2")
                .description("Description for tenant 2 resource")
                .ownerId(user1Tenant2.getId())
                .tenantId(tenant2.getId())
                .build();
        resource1Tenant2.setDeleted(false);
        resource1Tenant2 = resourceRepository.save(resource1Tenant2);

        // Generate JWT tokens
        token1Tenant1 = jwtUtil.generateToken(user1Tenant1);
        token2Tenant1 = jwtUtil.generateToken(user2Tenant1);
        token1Tenant2 = jwtUtil.generateToken(user1Tenant2);
    }

    @Test
    @DisplayName("User from Tenant 1 should NOT be able to access resources from Tenant 2")
    void testTenantIsolation_CrossTenantResourceAccess() throws Exception {
        // Act & Assert - User from tenant 1 trying to access tenant 2's resource
        mockMvc.perform(get("/api/resources/" + resource1Tenant2.getId())
                        .header(Constants.TENANT_HEADER, tenant1.getId())
                        .header("Authorization", "Bearer " + token1Tenant1))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("User from Tenant 2 should NOT be able to access resources from Tenant 1")
    void testTenantIsolation_ReverseCrossTenantAccess() throws Exception {
        // Act & Assert - User from tenant 2 trying to access tenant 1's resource
        mockMvc.perform(get("/api/resources/" + resource1Tenant1.getId())
                        .header(Constants.TENANT_HEADER, tenant2.getId())
                        .header("Authorization", "Bearer " + token1Tenant2))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("User should successfully access resources from their own tenant")
    void testTenantIsolation_SameTenantAccess() throws Exception {
        // Act & Assert - User from tenant 1 accessing tenant 1's resource
        MvcResult result = mockMvc.perform(get("/api/resources/" + resource1Tenant1.getId())
                        .header(Constants.TENANT_HEADER, tenant1.getId())
                        .header("Authorization", "Bearer " + token1Tenant1))
                .andExpect(status().isOk())
                .andReturn();

        ResourceResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                ResourceResponse.class
        );

        assertThat(response.getId()).isEqualTo(resource1Tenant1.getId());
        assertThat(response.getTenantId()).isEqualTo(tenant1.getId());
    }

    @Test
    @DisplayName("User from Tenant 1 should NOT see resources from Tenant 2 in list")
    void testTenantIsolation_ListResources() throws Exception {
        // Act
        MvcResult result = mockMvc.perform(get("/api/resources")
                        .header(Constants.TENANT_HEADER, tenant1.getId())
                        .header("Authorization", "Bearer " + token1Tenant1))
                .andExpect(status().isOk())
                .andReturn();

        // Assert - Response should only contain tenant 1 resources
        String responseBody = result.getResponse().getContentAsString();
        assertThat(responseBody).contains("Resource 1 - Tenant 1");
        assertThat(responseBody).doesNotContain("Resource 1 - Tenant 2");
    }

    @Test
    @DisplayName("User from Tenant 1 should NOT be able to update Tenant 2's resource")
    @Transactional
    void testTenantIsolation_UpdateCrossTenantResource() throws Exception {
        // Arrange
        ResourceRequest updateRequest = new ResourceRequest();
        updateRequest.setName("Hacked Resource");
        updateRequest.setDescription("Should not be allowed");

        // Act & Assert
        mockMvc.perform(put("/api/resources/" + resource1Tenant2.getId())
                        .header(Constants.TENANT_HEADER, tenant1.getId())
                        .header("Authorization", "Bearer " + token1Tenant1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isNotFound());

        // Verify resource was not updated
        Resource unchangedResource = resourceRepository.findById(resource1Tenant2.getId()).orElseThrow();
        assertThat(unchangedResource.getName()).isNotEqualTo("Hacked Resource");
    }

    @Test
    @DisplayName("User from Tenant 1 should NOT be able to delete Tenant 2's resource")
    @Transactional
    void testTenantIsolation_DeleteCrossTenantResource() throws Exception {
        // Act & Assert
        mockMvc.perform(delete("/api/resources/" + resource1Tenant2.getId())
                        .header(Constants.TENANT_HEADER, tenant1.getId())
                        .header("Authorization", "Bearer " + token1Tenant1))
                .andExpect(status().isNotFound());

        // Verify resource was not deleted
        Resource existingResource = resourceRepository.findById(resource1Tenant2.getId()).orElseThrow();
        assertThat(existingResource.getDeleted()).isFalse();
    }

    @Test
    @DisplayName("JWT token with wrong tenant ID should be rejected")
    void testTenantIsolation_JwtTenantMismatch() throws Exception {
        // Act & Assert - Using tenant 1 token but with tenant 2 header
        mockMvc.perform(get("/api/resources/" + resource1Tenant1.getId())
                        .header(Constants.TENANT_HEADER, tenant2.getId())  // Wrong tenant header
                        .header("Authorization", "Bearer " + token1Tenant1))  // Tenant 1 token
                .andExpect(status().isNotFound());  // Should fail due to tenant isolation
    }

    @Test
    @DisplayName("Creating resource should enforce tenant isolation")
    @Transactional
    void testTenantIsolation_CreateResourceInDifferentTenant() throws Exception {
        // Arrange
        ResourceRequest createRequest = new ResourceRequest();
        createRequest.setName("New Resource");
        createRequest.setDescription("Test resource");

        // Act - User from tenant 1 creates a resource
        MvcResult result = mockMvc.perform(post("/api/resources")
                        .header(Constants.TENANT_HEADER, tenant1.getId())
                        .header("Authorization", "Bearer " + token1Tenant1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andReturn();

        ResourceResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                ResourceResponse.class
        );

        // Assert - Resource should belong to tenant 1
        assertThat(response.getTenantId()).isEqualTo(tenant1.getId());
        assertThat(response.getTenantId()).isNotEqualTo(tenant2.getId());

        // Verify tenant 2 user cannot see this resource
        mockMvc.perform(get("/api/resources/" + response.getId())
                        .header(Constants.TENANT_HEADER, tenant2.getId())
                        .header("Authorization", "Bearer " + token1Tenant2))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Search should respect tenant boundaries")
    void testTenantIsolation_SearchAcrossTenants() throws Exception {
        // Act & Assert - Tenant 1 user searches for resources
        MvcResult result = mockMvc.perform(get("/api/resources/search")
                        .param("name", "Resource")
                        .header(Constants.TENANT_HEADER, tenant1.getId())
                        .header("Authorization", "Bearer " + token1Tenant1))
                .andExpect(status().isOk())
                .andReturn();

        // Assert - Should only return tenant 1 resources
        String responseBody = result.getResponse().getContentAsString();
        assertThat(responseBody).contains("Tenant 1");
        assertThat(responseBody).doesNotContain("Tenant 2");
    }

    @Test
    @DisplayName("Admin from Tenant 1 should NOT be able to access Tenant 2 users")
    void testTenantIsolation_UserManagement() throws Exception {
        // Act & Assert - Admin from tenant 1 trying to access tenant 2 user
        mockMvc.perform(get("/api/users/" + user1Tenant2.getId())
                        .header(Constants.TENANT_HEADER, tenant1.getId())
                        .header("Authorization", "Bearer " + token1Tenant1))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Resource count should be isolated per tenant")
    @Transactional
    void testTenantIsolation_ResourceCounts() throws Exception {
        // Arrange - Create multiple resources for each tenant
        for (int i = 0; i < 3; i++) {
            Resource r1 = Resource.builder()
                    .name("Tenant1 Resource " + i)
                    .ownerId(user1Tenant1.getId())
                    .tenantId(tenant1.getId())
                    .build();
            r1.setDeleted(false);
            resourceRepository.save(r1);

            Resource r2 = Resource.builder()
                    .name("Tenant2 Resource " + i)
                    .ownerId(user1Tenant2.getId())
                    .tenantId(tenant2.getId())
                    .build();
            r2.setDeleted(false);
            resourceRepository.save(r2);
        }

        // Act - Get resource count for tenant 1
        long tenant1Count = resourceRepository.countByTenantIdAndDeletedFalse(tenant1.getId());
        long tenant2Count = resourceRepository.countByTenantIdAndDeletedFalse(tenant2.getId());

        // Assert - Each tenant should have their own count
        assertThat(tenant1Count).isGreaterThanOrEqualTo(3);
        assertThat(tenant2Count).isGreaterThanOrEqualTo(3);
    }
}
