package com.example.rms.integration;

import com.example.rms.dto.request.ResourceRequest;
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
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for Resource API endpoints
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Resource API Integration Tests")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResourceApiIntegrationTest {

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

    private Tenant tenant;
    private User adminUser;
    private User managerUser;
    private User employeeUser;
    private String adminToken;
    private String managerToken;
    private String employeeToken;

    @BeforeAll
    void setupTestData() {
        // Create tenant
        tenant = Tenant.builder()
                .name("TestTenant")
                .schemaName("tenant_testtenant")
                .maxUsers(50)
                .maxResources(500)
                .active(true)
                .build();
        tenant.setDeleted(false);
        tenant = tenantRepository.save(tenant);

        // Create admin user
        adminUser = User.builder()
                .username("admin")
                .password(passwordEncoder.encode("password"))
                .email("admin@test.com")
                .role(UserRole.ADMIN)
                .tenantId(tenant.getId())
                .active(true)
                .build();
        adminUser.setDeleted(false);
        adminUser = userRepository.save(adminUser);

        // Create manager user
        managerUser = User.builder()
                .username("manager")
                .password(passwordEncoder.encode("password"))
                .email("manager@test.com")
                .role(UserRole.MANAGER)
                .tenantId(tenant.getId())
                .active(true)
                .build();
        managerUser.setDeleted(false);
        managerUser = userRepository.save(managerUser);

        // Create employee user
        employeeUser = User.builder()
                .username("employee")
                .password(passwordEncoder.encode("password"))
                .email("employee@test.com")
                .role(UserRole.EMPLOYEE)
                .tenantId(tenant.getId())
                .active(true)
                .build();
        employeeUser.setDeleted(false);
        employeeUser = userRepository.save(employeeUser);

        // Generate tokens
        adminToken = jwtUtil.generateToken(adminUser);
        managerToken = jwtUtil.generateToken(managerUser);
        employeeToken = jwtUtil.generateToken(employeeUser);
    }

    @Test
    @DisplayName("POST /api/resources - Admin should create resource successfully")
    @Transactional
    void testCreateResource_Admin_Success() throws Exception {
        // Arrange
        ResourceRequest request = new ResourceRequest();
        request.setName("Test Resource");
        request.setDescription("Test Description");
        request.setResourceType("server");
        request.setMetadata("{\"cpu\": \"4 cores\"}");

        // Act & Assert
        MvcResult result = mockMvc.perform(post("/api/resources")
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Test Resource"))
                .andExpect(jsonPath("$.description").value("Test Description"))
                .andExpect(jsonPath("$.tenantId").value(tenant.getId()))
                .andExpect(jsonPath("$.ownerId").value(adminUser.getId()))
                .andReturn();

        ResourceResponse response = objectMapper.readValue(
                result.getResponse().getContentAsString(),
                ResourceResponse.class
        );

        assertThat(response.getId()).isNotNull();
    }

    @Test
    @DisplayName("POST /api/resources - Manager should create resource successfully")
    @Transactional
    void testCreateResource_Manager_Success() throws Exception {
        // Arrange
        ResourceRequest request = new ResourceRequest();
        request.setName("Manager Resource");
        request.setDescription("Created by manager");

        // Act & Assert
        mockMvc.perform(post("/api/resources")
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ownerId").value(managerUser.getId()));
    }

    @Test
    @DisplayName("POST /api/resources - Employee should NOT be able to create resource")
    void testCreateResource_Employee_Forbidden() throws Exception {
        // Arrange
        ResourceRequest request = new ResourceRequest();
        request.setName("Employee Resource");
        request.setDescription("Should not be created");

        // Act & Assert
        mockMvc.perform(post("/api/resources")
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/resources/{id} - Should retrieve resource by ID")
    @Transactional
    void testGetResourceById_Success() throws Exception {
        // Arrange - Create a resource
        Resource resource = Resource.builder()
                .name("Get Test Resource")
                .description("For retrieval test")
                .ownerId(adminUser.getId())
                .tenantId(tenant.getId())
                .build();
        resource.setDeleted(false);
        resource = resourceRepository.save(resource);

        // Act & Assert
        mockMvc.perform(get("/api/resources/" + resource.getId())
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(resource.getId()))
                .andExpect(jsonPath("$.name").value("Get Test Resource"));
    }

    @Test
    @DisplayName("GET /api/resources/{id} - Should return 404 for non-existent resource")
    void testGetResourceById_NotFound() throws Exception {
        // Act & Assert
        mockMvc.perform(get("/api/resources/99999")
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/resources - Should list all resources with pagination")
    @Transactional
    void testGetAllResources_Pagination() throws Exception {
        // Arrange - Create multiple resources
        for (int i = 0; i < 5; i++) {
            Resource resource = Resource.builder()
                    .name("Resource " + i)
                    .ownerId(adminUser.getId())
                    .tenantId(tenant.getId())
                    .build();
            resource.setDeleted(false);
            resourceRepository.save(resource);
        }

        // Act & Assert
        mockMvc.perform(get("/api/resources")
                        .param("page", "0")
                        .param("size", "10")
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @DisplayName("PUT /api/resources/{id} - Owner should update their resource")
    @Transactional
    void testUpdateResource_Owner_Success() throws Exception {
        // Arrange
        Resource resource = Resource.builder()
                .name("Original Name")
                .description("Original Description")
                .ownerId(managerUser.getId())
                .tenantId(tenant.getId())
                .build();
        resource.setDeleted(false);
        resource = resourceRepository.save(resource);

        ResourceRequest updateRequest = new ResourceRequest();
        updateRequest.setName("Updated Name");
        updateRequest.setDescription("Updated Description");

        // Act & Assert
        mockMvc.perform(put("/api/resources/" + resource.getId())
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Name"))
                .andExpect(jsonPath("$.description").value("Updated Description"));
    }

    @Test
    @DisplayName("PUT /api/resources/{id} - Admin should update any resource")
    @Transactional
    void testUpdateResource_Admin_Success() throws Exception {
        // Arrange - Manager creates resource, admin updates it
        Resource resource = Resource.builder()
                .name("Manager Resource")
                .ownerId(managerUser.getId())
                .tenantId(tenant.getId())
                .build();
        resource.setDeleted(false);
        resource = resourceRepository.save(resource);

        ResourceRequest updateRequest = new ResourceRequest();
        updateRequest.setName("Admin Updated");
        updateRequest.setDescription("Updated by admin");

        // Act & Assert
        mockMvc.perform(put("/api/resources/" + resource.getId())
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Admin Updated"));
    }

    @Test
    @DisplayName("PUT /api/resources/{id} - Non-owner employee should NOT update resource")
    @Transactional
    void testUpdateResource_NonOwner_Unauthorized() throws Exception {
        // Arrange
        Resource resource = Resource.builder()
                .name("Manager Resource")
                .ownerId(managerUser.getId())
                .tenantId(tenant.getId())
                .build();
        resource.setDeleted(false);
        resource = resourceRepository.save(resource);

        ResourceRequest updateRequest = new ResourceRequest();
        updateRequest.setName("Hacked Name");

        // Act & Assert
        mockMvc.perform(put("/api/resources/" + resource.getId())
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("DELETE /api/resources/{id} - Should soft delete resource")
    @Transactional
    void testDeleteResource_Success() throws Exception {
        // Arrange
        Resource resource = Resource.builder()
                .name("To Delete")
                .ownerId(adminUser.getId())
                .tenantId(tenant.getId())
                .build();
        resource.setDeleted(false);
        resource = resourceRepository.save(resource);

        Long resourceId = resource.getId();

        // Act & Assert
        mockMvc.perform(delete("/api/resources/" + resourceId)
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // Verify soft delete
        Resource deletedResource = resourceRepository.findById(resourceId).orElseThrow();
        assertThat(deletedResource.getDeleted()).isTrue();
    }

    @Test
    @DisplayName("GET /api/resources/search - Should search resources by name")
    @Transactional
    void testSearchResources_ByName() throws Exception {
        // Arrange
        Resource resource1 = Resource.builder()
                .name("Database Server")
                .ownerId(adminUser.getId())
                .tenantId(tenant.getId())
                .build();
        resource1.setDeleted(false);
        resourceRepository.save(resource1);

        Resource resource2 = Resource.builder()
                .name("Web Server")
                .ownerId(adminUser.getId())
                .tenantId(tenant.getId())
                .build();
        resource2.setDeleted(false);
        resourceRepository.save(resource2);

        // Act & Assert
        mockMvc.perform(get("/api/resources/search")
                        .param("name", "Server")
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @DisplayName("GET /api/resources/search - Should search resources by ownerId")
    @Transactional
    void testSearchResources_ByOwnerId() throws Exception {
        // Arrange
        Resource resource = Resource.builder()
                .name("Admin Resource")
                .ownerId(adminUser.getId())
                .tenantId(tenant.getId())
                .build();
        resource.setDeleted(false);
        resourceRepository.save(resource);

        // Act & Assert
        mockMvc.perform(get("/api/resources/search")
                        .param("ownerId", adminUser.getId().toString())
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @DisplayName("POST /api/resources - Should enforce user resource quota")
    @Transactional
    void testCreateResource_UserQuotaExceeded() throws Exception {
        // Arrange - Create 10 resources (max per user)
        for (int i = 0; i < 10; i++) {
            Resource resource = Resource.builder()
                    .name("Quota Resource " + i)
                    .ownerId(managerUser.getId())
                    .tenantId(tenant.getId())
                    .build();
            resource.setDeleted(false);
            resourceRepository.save(resource);
        }

        ResourceRequest request = new ResourceRequest();
        request.setName("Exceeds Quota");

        // Act & Assert - 11th resource should fail
        mockMvc.perform(post("/api/resources")
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("quota")));
    }

    @Test
    @DisplayName("Should require authentication for all resource endpoints")
    void testResourceEndpoints_RequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/resources")
                        .header(Constants.TENANT_HEADER, tenant.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/resources")
                        .header(Constants.TENANT_HEADER, tenant.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
