package com.example.rms.service;

import com.example.rms.config.multitenancy.TenantContext;
import com.example.rms.dto.request.ActivateUserRequest;
import com.example.rms.dto.request.UpdateUserRequest;
import com.example.rms.dto.request.UserRequest;
import com.example.rms.dto.response.UserResponse;
import com.example.rms.exception.QuotaExceededException;
import com.example.rms.exception.ResourceNotFoundException;
import com.example.rms.exception.TenantException;
import com.example.rms.model.entity.Tenant;
import com.example.rms.model.entity.User;
import com.example.rms.model.enums.UserRole;
import com.example.rms.repository.TenantRepository;
import com.example.rms.repository.UserRepository;
import com.example.rms.util.Constants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for user management operations
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.tenant.max-users:50}")
    private int defaultMaxUsers;

    @Transactional
    public UserResponse createUser(UserRequest request, Long tenantId) {
        log.info("Creating user: {} for tenant: {}", request.getUsername(), tenantId);

        // Get tenant and validate quota
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        // Set tenant context
        TenantContext.setTenantId(tenant.getSchemaName());

        // Check user quota
        long currentUserCount = userRepository.countByTenantIdAndDeletedFalse(tenantId);
        if (currentUserCount >= tenant.getMaxUsers()) {
            throw new QuotaExceededException("User", (int) currentUserCount, tenant.getMaxUsers());
        }

        // Check if username already exists for this tenant
        if (userRepository.existsByUsernameAndTenantId(request.getUsername(), tenantId)) {
            throw new TenantException("Username already exists in this tenant");
        }

        // Create user entity
        User user = User.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(request.getRole())
                .tenantId(tenantId)
                .email(request.getEmail())
                .fullName(request.getFullName())
                .active(true)
                .build();

        user = userRepository.save(user);

        log.info("User created successfully: {}", user.getUsername());

        return mapToResponse(user);
    }

    @Transactional
    public void deleteUser(Long userId, Long tenantId) {
        log.info("Deleting user with ID: {} from tenant: {}", userId, tenantId);

        // Get tenant and set context
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        // Find and soft delete user
        User user = userRepository.findByIdAndTenantIdAndDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_USER_NOT_FOUND));

        user.setDeleted(true);
        user.setActive(false);
        userRepository.save(user);

        log.info("User deleted: {}", user.getUsername());
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long userId, Long tenantId) {
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        User user = userRepository.findByIdAndTenantIdAndDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_USER_NOT_FOUND));

        return mapToResponse(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers(Long tenantId) {
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        return userRepository.findByTenantIdAndDeletedFalse(tenantId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public UserResponse updateUser(Long userId, UpdateUserRequest request, Long tenantId) {
        log.info("Updating user with ID: {} in tenant: {}", userId, tenantId);

        // Get tenant and set context
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        // Find user
        User user = userRepository.findByIdAndTenantIdAndDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_USER_NOT_FOUND));

        // Update fields if provided
        if (request.getEmail() != null) {
            user.setEmail(request.getEmail());
        }
        if (request.getFullName() != null) {
            user.setFullName(request.getFullName());
        }
        if (request.getRole() != null) {
            user.setRole(request.getRole());
        }

        user = userRepository.save(user);
        log.info("User updated successfully: {}", user.getUsername());

        return mapToResponse(user);
    }

    @Transactional
    public UserResponse updateUserStatus(Long userId, ActivateUserRequest request, Long tenantId) {
        log.info("Updating user status for ID: {} to {} in tenant: {}", userId, request.getActive(), tenantId);

        // Get tenant and set context
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        // Find user
        User user = userRepository.findByIdAndTenantIdAndDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_USER_NOT_FOUND));

        user.setActive(request.getActive());
        user = userRepository.save(user);

        log.info("User status updated: {} is now {}", user.getUsername(), request.getActive() ? "active" : "inactive");

        return mapToResponse(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getUsersByRole(UserRole role, Long tenantId) {
        log.info("Getting users by role: {} in tenant: {}", role, tenantId);

        // Get tenant and set context
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        return userRepository.findByTenantIdAndRoleAndDeletedFalse(tenantId, role).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private UserResponse mapToResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .role(user.getRole())
                .tenantId(user.getTenantId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .active(user.getActive())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }
}
