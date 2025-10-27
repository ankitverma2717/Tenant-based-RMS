package com.example.rms.controller;

import com.example.rms.aspect.Auditable;
import com.example.rms.dto.request.UserRequest;
import com.example.rms.dto.response.UserResponse;
import com.example.rms.model.enums.AuditAction;
import com.example.rms.service.UserService;
import com.example.rms.util.Constants;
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
 * Controller for user management operations (Admin only)
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "User Management", description = "User management APIs for Admins")
@SecurityRequirement(name = "Bearer Authentication")
public class UserController {

    private final UserService userService;

    @PostMapping
    @Operation(summary = "Create a new user", description = "Add a new user within the tenant (Admin only)")
    @Auditable(action = AuditAction.CREATED_USER, entityType = "User")
    public ResponseEntity<UserResponse> createUser(
            @Valid @RequestBody UserRequest request,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId) {
        UserResponse response = userService.createUser(request, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a user", description = "Remove a user from the tenant (Admin only)")
    @Auditable(action = AuditAction.DELETED_USER, entityType = "User")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long id,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId) {
        userService.deleteUser(id, tenantId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get user by ID", description = "Retrieve user information by ID")
    public ResponseEntity<UserResponse> getUserById(
            @PathVariable Long id,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId) {
        UserResponse response = userService.getUserById(id, tenantId);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    @Operation(summary = "Get all users", description = "Retrieve all users in the tenant")
    public ResponseEntity<List<UserResponse>> getAllUsers(
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId) {
        List<UserResponse> users = userService.getAllUsers(tenantId);
        return ResponseEntity.ok(users);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update user", description = "Update user information (Admin only)")
    @Auditable(action = AuditAction.UPDATED_USER, entityType = "User")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody com.example.rms.dto.request.UpdateUserRequest request,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId) {
        UserResponse response = userService.updateUser(id, request, tenantId);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update user status", description = "Activate or deactivate a user (Admin only)")
    @Auditable(action = AuditAction.UPDATED_USER, entityType = "User")
    public ResponseEntity<UserResponse> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody com.example.rms.dto.request.ActivateUserRequest request,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId) {
        UserResponse response = userService.updateUserStatus(id, request, tenantId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/role/{role}")
    @Operation(summary = "Get users by role", description = "Retrieve all users with a specific role in the tenant")
    public ResponseEntity<List<UserResponse>> getUsersByRole(
            @PathVariable com.example.rms.model.enums.UserRole role,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId) {
        List<UserResponse> users = userService.getUsersByRole(role, tenantId);
        return ResponseEntity.ok(users);
    }
}
