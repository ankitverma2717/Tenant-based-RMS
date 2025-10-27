package com.example.rms.controller;

import com.example.rms.dto.request.*;
import com.example.rms.dto.response.*;
import com.example.rms.service.AuthService;
import com.example.rms.util.Constants;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * Controller for authentication operations
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Authentication APIs")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "User login", description = "Authenticate user and generate JWT token. Requires X-Tenant-ID header.")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/register")
    @Operation(summary = "User registration", description = "Register a new user account. Requires X-Tenant-ID header.")
    public ResponseEntity<RegisterResponse> register(
            @Valid @RequestBody RegisterRequest request,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId) {
        RegisterResponse response = authService.register(request, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Refresh access token", description = "Generate new access token using refresh token. Requires X-Tenant-ID header.")
    public ResponseEntity<RefreshTokenResponse> refreshToken(
            @Valid @RequestBody RefreshTokenRequest request,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId) {
        RefreshTokenResponse response = authService.refreshToken(request, tenantId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/change-password")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Change password", description = "Change password for authenticated user. Requires authentication and X-Tenant-ID header.")
    public ResponseEntity<MessageResponse> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId,
            Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        MessageResponse response = authService.changePassword(request, userId, tenantId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Forgot password", description = "Request password reset token. Requires X-Tenant-ID header.")
    public ResponseEntity<ForgotPasswordResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId) {
        ForgotPasswordResponse response = authService.forgotPassword(request, tenantId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password", description = "Reset password using reset token. Requires X-Tenant-ID header.")
    public ResponseEntity<MessageResponse> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            @RequestHeader(Constants.TENANT_HEADER) Long tenantId) {
        MessageResponse response = authService.resetPassword(request, tenantId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "User logout", description = "Logout user (invalidate token). In stateless JWT, client should discard token.")
    public ResponseEntity<MessageResponse> logout() {
        MessageResponse response = authService.logout();
        return ResponseEntity.ok(response);
    }
}
