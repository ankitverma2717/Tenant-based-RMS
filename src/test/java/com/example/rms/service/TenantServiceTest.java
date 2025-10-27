package com.example.rms.service;

import com.example.rms.dto.request.TenantRequest;
import com.example.rms.dto.request.UpdateTenantRequest;
import com.example.rms.dto.request.ActivateTenantRequest;
import com.example.rms.dto.response.TenantResponse;
import com.example.rms.dto.response.TenantStatsResponse;
import com.example.rms.exception.ResourceNotFoundException;
import com.example.rms.exception.TenantException;
import com.example.rms.model.entity.Tenant;
import com.example.rms.repository.ResourceRepository;
import com.example.rms.repository.TenantRepository;
import com.example.rms.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for TenantService
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TenantService Unit Tests")
class TenantServiceTest {

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResourceRepository resourceRepository;

    @Mock
    private DataSource dataSource;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private Connection connection;

    @Mock
    private Statement statement;

    @InjectMocks
    private TenantService tenantService;

    private Tenant tenant1;
    private TenantRequest tenantRequest;

    @BeforeEach
    void setUp() {
        tenant1 = Tenant.builder()
                .name("TestTenant")
                .schemaName("tenant_testtenant")
                .maxUsers(50)
                .maxResources(500)
                .active(true)
                .build();
        tenant1.setId(1L);
        tenant1.setCreatedAt(LocalDateTime.now());
        tenant1.setDeleted(false);

        tenantRequest = new TenantRequest();
        tenantRequest.setName("TestTenant");
        tenantRequest.setMaxUsers(50);
        tenantRequest.setMaxResources(500);
        tenantRequest.setAdminUsername("admin");
        tenantRequest.setAdminPassword("password");
        tenantRequest.setAdminEmail("admin@test.com");
    }

    @Test
    @DisplayName("Should create tenant successfully")
    void testCreateTenant_Success() throws SQLException {
        // Arrange
        when(tenantRepository.existsByName("TestTenant")).thenReturn(false);
        when(tenantRepository.existsBySchemaName("tenant_testtenant")).thenReturn(false);
        when(tenantRepository.save(any(Tenant.class))).thenReturn(tenant1);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        when(passwordEncoder.encode(anyString())).thenReturn("encodedPassword");

        // Act
        TenantResponse response = tenantService.createTenant(tenantRequest);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getName()).isEqualTo("TestTenant");
        assertThat(response.getSchemaName()).isEqualTo("tenant_testtenant");
        verify(tenantRepository).save(any(Tenant.class));
        verify(statement, atLeastOnce()).execute(anyString());
    }

    @Test
    @DisplayName("Should throw exception when tenant name already exists")
    void testCreateTenant_NameExists() {
        // Arrange
        when(tenantRepository.existsByName("TestTenant")).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> tenantService.createTenant(tenantRequest))
                .isInstanceOf(TenantException.class)
                .hasMessageContaining("already exists");

        verify(tenantRepository, never()).save(any(Tenant.class));
    }

    @Test
    @DisplayName("Should throw exception when schema already exists")
    void testCreateTenant_SchemaExists() {
        // Arrange
        when(tenantRepository.existsByName("TestTenant")).thenReturn(false);
        when(tenantRepository.existsBySchemaName("tenant_testtenant")).thenReturn(true);

        // Act & Assert
        assertThatThrownBy(() -> tenantService.createTenant(tenantRequest))
                .isInstanceOf(TenantException.class)
                .hasMessageContaining("Schema");

        verify(tenantRepository, never()).save(any(Tenant.class));
    }

    @Test
    @DisplayName("Should soft delete tenant successfully")
    void testDeleteTenant_Success() {
        // Arrange
        when(tenantRepository.findById(1L)).thenReturn(Optional.of(tenant1));
        when(tenantRepository.save(any(Tenant.class))).thenReturn(tenant1);

        // Act
        tenantService.deleteTenant(1L);

        // Assert
        verify(tenantRepository).save(argThat(tenant ->
                tenant.getDeleted() == true && tenant.getActive() == false
        ));
    }

    @Test
    @DisplayName("Should throw exception when deleting non-existent tenant")
    void testDeleteTenant_NotFound() {
        // Arrange
        when(tenantRepository.findById(1L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> tenantService.deleteTenant(1L))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(tenantRepository, never()).save(any(Tenant.class));
    }

    @Test
    @DisplayName("Should get tenant by ID successfully")
    void testGetTenantById_Success() {
        // Arrange
        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));

        // Act
        TenantResponse response = tenantService.getTenantById(1L);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getName()).isEqualTo("TestTenant");
    }

    @Test
    @DisplayName("Should throw exception when tenant not found")
    void testGetTenantById_NotFound() {
        // Arrange
        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> tenantService.getTenantById(1L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Should get all tenants excluding deleted ones")
    void testGetAllTenants_Success() {
        // Arrange
        Tenant tenant2 = Tenant.builder()
                .name("Tenant2")
                .schemaName("tenant_tenant2")
                .maxUsers(50)
                .maxResources(500)
                .active(true)
                .build();
        tenant2.setId(2L);
        tenant2.setDeleted(false);

        Tenant deletedTenant = Tenant.builder()
                .name("DeletedTenant")
                .schemaName("tenant_deleted")
                .build();
        deletedTenant.setId(3L);
        deletedTenant.setDeleted(true);

        when(tenantRepository.findAll()).thenReturn(Arrays.asList(tenant1, tenant2, deletedTenant));

        // Act
        List<TenantResponse> response = tenantService.getAllTenants();

        // Assert
        assertThat(response).hasSize(2);
        assertThat(response).extracting(TenantResponse::getName)
                .containsExactlyInAnyOrder("TestTenant", "Tenant2");
    }

    @Test
    @DisplayName("Should update tenant successfully")
    void testUpdateTenant_Success() {
        // Arrange
        UpdateTenantRequest request = new UpdateTenantRequest();
        request.setMaxUsers(100);
        request.setMaxResources(1000);

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(tenantRepository.save(any(Tenant.class))).thenReturn(tenant1);

        // Act
        TenantResponse response = tenantService.updateTenant(1L, request);

        // Assert
        assertThat(response).isNotNull();
        verify(tenantRepository).save(argThat(tenant ->
                tenant.getMaxUsers() == 100 && tenant.getMaxResources() == 1000
        ));
    }

    @Test
    @DisplayName("Should update tenant status successfully")
    void testUpdateTenantStatus_Success() {
        // Arrange
        ActivateTenantRequest request = new ActivateTenantRequest();
        request.setActive(false);

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(tenantRepository.save(any(Tenant.class))).thenReturn(tenant1);

        // Act
        TenantResponse response = tenantService.updateTenantStatus(1L, request);

        // Assert
        assertThat(response).isNotNull();
        verify(tenantRepository).save(argThat(tenant ->
                tenant.getActive() == false
        ));
    }

    @Test
    @DisplayName("Should get tenant stats successfully")
    void testGetTenantStats_Success() {
        // Arrange
        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(userRepository.countByTenantIdAndDeletedFalse(1L)).thenReturn(25L);
        when(resourceRepository.countByTenantIdAndDeletedFalse(1L)).thenReturn(250L);

        // Act
        TenantStatsResponse response = tenantService.getTenantStats(1L);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.getCurrentUsers()).isEqualTo(25L);
        assertThat(response.getCurrentResources()).isEqualTo(250L);
        assertThat(response.getMaxUsers()).isEqualTo(50);
        assertThat(response.getMaxResources()).isEqualTo(500);
        assertThat(response.getUserUsagePercentage()).isEqualTo(50.0);
        assertThat(response.getResourceUsagePercentage()).isEqualTo(50.0);
    }

    @Test
    @DisplayName("Should calculate usage percentage correctly when at maximum capacity")
    void testGetTenantStats_MaxCapacity() {
        // Arrange
        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(tenant1));
        when(userRepository.countByTenantIdAndDeletedFalse(1L)).thenReturn(50L);
        when(resourceRepository.countByTenantIdAndDeletedFalse(1L)).thenReturn(500L);

        // Act
        TenantStatsResponse response = tenantService.getTenantStats(1L);

        // Assert
        assertThat(response.getUserUsagePercentage()).isEqualTo(100.0);
        assertThat(response.getResourceUsagePercentage()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("Should handle zero capacity gracefully")
    void testGetTenantStats_ZeroCapacity() {
        // Arrange
        Tenant zeroCapacityTenant = Tenant.builder()
                .name("ZeroTenant")
                .schemaName("tenant_zero")
                .maxUsers(0)
                .maxResources(0)
                .active(true)
                .build();
        zeroCapacityTenant.setId(1L);
        zeroCapacityTenant.setDeleted(false);

        when(tenantRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(zeroCapacityTenant));
        when(userRepository.countByTenantIdAndDeletedFalse(1L)).thenReturn(0L);
        when(resourceRepository.countByTenantIdAndDeletedFalse(1L)).thenReturn(0L);

        // Act
        TenantStatsResponse response = tenantService.getTenantStats(1L);

        // Assert
        assertThat(response.getUserUsagePercentage()).isEqualTo(0.0);
        assertThat(response.getResourceUsagePercentage()).isEqualTo(0.0);
    }
}
