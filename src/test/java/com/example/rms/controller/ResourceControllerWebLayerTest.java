package com.example.rms.controller;

import com.example.rms.dto.request.ResourceRequest;
import com.example.rms.dto.response.ResourceResponse;
import com.example.rms.model.enums.UserRole;
import com.example.rms.service.ResourceService;
import com.example.rms.util.Constants;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Arrays;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web layer integration tests for ResourceController
 * Tests the controller layer with mocked service
 */
@WebMvcTest(ResourceController.class)
@DisplayName("ResourceController Web Layer Tests")
class ResourceControllerWebLayerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ResourceService resourceService;

    private ResourceResponse resourceResponse;
    private ResourceRequest resourceRequest;

    @BeforeEach
    void setUp() {
        resourceResponse = ResourceResponse.builder()
                .id(1L)
                .name("Test Resource")
                .description("Test Description")
                .ownerId(1L)
                .ownerUsername("testuser")
                .tenantId(1L)
                .resourceType("server")
                .createdAt(LocalDateTime.now())
                .build();

        resourceRequest = new ResourceRequest();
        resourceRequest.setName("New Resource");
        resourceRequest.setDescription("New Description");
        resourceRequest.setResourceType("server");
    }

    @Test
    @DisplayName("POST /api/resources - Should create resource with ADMIN role")
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void testCreateResource_Admin_Success() throws Exception {
        // Arrange
        when(resourceService.createResource(any(ResourceRequest.class), anyLong(), anyLong()))
                .thenReturn(resourceResponse);

        // Act & Assert
        mockMvc.perform(post("/api/resources")
                        .with(csrf())
                        .header(Constants.TENANT_HEADER, "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resourceRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Test Resource"))
                .andExpect(jsonPath("$.tenantId").value(1));
    }

    @Test
    @DisplayName("POST /api/resources - Should create resource with MANAGER role")
    @WithMockUser(username = "manager", roles = {"MANAGER"})
    void testCreateResource_Manager_Success() throws Exception {
        // Arrange
        when(resourceService.createResource(any(ResourceRequest.class), anyLong(), anyLong()))
                .thenReturn(resourceResponse);

        // Act & Assert
        mockMvc.perform(post("/api/resources")
                        .with(csrf())
                        .header(Constants.TENANT_HEADER, "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resourceRequest)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("POST /api/resources - Should return 403 with EMPLOYEE role")
    @WithMockUser(username = "employee", roles = {"EMPLOYEE"})
    void testCreateResource_Employee_Forbidden() throws Exception {
        // Act & Assert
        mockMvc.perform(post("/api/resources")
                        .with(csrf())
                        .header(Constants.TENANT_HEADER, "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resourceRequest)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/resources/{id} - Should retrieve resource by ID")
    @WithMockUser(username = "user", roles = {"EMPLOYEE"})
    void testGetResourceById_Success() throws Exception {
        // Arrange
        when(resourceService.getResourceById(1L, 1L)).thenReturn(resourceResponse);

        // Act & Assert
        mockMvc.perform(get("/api/resources/1")
                        .header(Constants.TENANT_HEADER, "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Test Resource"));
    }

    @Test
    @DisplayName("GET /api/resources - Should list resources with pagination")
    @WithMockUser(username = "user", roles = {"EMPLOYEE"})
    void testGetAllResources_WithPagination() throws Exception {
        // Arrange
        Page<ResourceResponse> page = new PageImpl<>(Arrays.asList(resourceResponse));
        when(resourceService.getAllResources(anyLong(), any(PageRequest.class)))
                .thenReturn(page);

        // Act & Assert
        mockMvc.perform(get("/api/resources")
                        .header(Constants.TENANT_HEADER, "1")
                        .param("page", "0")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].id").value(1));
    }

    @Test
    @DisplayName("PUT /api/resources/{id} - Should update resource with ADMIN role")
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void testUpdateResource_Admin_Success() throws Exception {
        // Arrange
        when(resourceService.updateResource(anyLong(), any(ResourceRequest.class), anyLong(), anyLong(), any(UserRole.class)))
                .thenReturn(resourceResponse);

        // Act & Assert
        mockMvc.perform(put("/api/resources/1")
                        .with(csrf())
                        .header(Constants.TENANT_HEADER, "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resourceRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    @DisplayName("PUT /api/resources/{id} - Should return 403 with EMPLOYEE role")
    @WithMockUser(username = "employee", roles = {"EMPLOYEE"})
    void testUpdateResource_Employee_Forbidden() throws Exception {
        // Act & Assert
        mockMvc.perform(put("/api/resources/1")
                        .with(csrf())
                        .header(Constants.TENANT_HEADER, "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(resourceRequest)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("DELETE /api/resources/{id} - Should delete resource with ADMIN role")
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void testDeleteResource_Admin_Success() throws Exception {
        // Act & Assert
        mockMvc.perform(delete("/api/resources/1")
                        .with(csrf())
                        .header(Constants.TENANT_HEADER, "1"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("DELETE /api/resources/{id} - Should return 403 with EMPLOYEE role")
    @WithMockUser(username = "employee", roles = {"EMPLOYEE"})
    void testDeleteResource_Employee_Forbidden() throws Exception {
        // Act & Assert
        mockMvc.perform(delete("/api/resources/1")
                        .with(csrf())
                        .header(Constants.TENANT_HEADER, "1"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/resources/search - Should search resources")
    @WithMockUser(username = "user", roles = {"EMPLOYEE"})
    void testSearchResources_Success() throws Exception {
        // Arrange
        Page<ResourceResponse> page = new PageImpl<>(Arrays.asList(resourceResponse));
        when(resourceService.searchResources(anyLong(), anyString(), anyLong(), any(PageRequest.class)))
                .thenReturn(page);

        // Act & Assert
        mockMvc.perform(get("/api/resources/search")
                        .header(Constants.TENANT_HEADER, "1")
                        .param("name", "Test")
                        .param("ownerId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @DisplayName("Should require authentication for resource endpoints")
    void testResourceEndpoints_RequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/resources")
                        .header(Constants.TENANT_HEADER, "1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should require tenant header")
    @WithMockUser(username = "user", roles = {"EMPLOYEE"})
    void testResourceEndpoints_RequireTenantHeader() throws Exception {
        mockMvc.perform(get("/api/resources"))
                .andExpect(status().isBadRequest());
    }
}
