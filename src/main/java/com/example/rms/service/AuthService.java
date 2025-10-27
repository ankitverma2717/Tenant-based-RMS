package com.example.rms.service;

import com.example.rms.config.multitenancy.TenantContext;
import com.example.rms.dto.request.LoginRequest;
import com.example.rms.dto.response.LoginResponse;
import com.example.rms.exception.InvalidCredentialsException;
import com.example.rms.exception.ResourceNotFoundException;
import com.example.rms.model.entity.Tenant;
import com.example.rms.model.entity.User;
import com.example.rms.repository.TenantRepository;
import com.example.rms.repository.UserRepository;
import com.example.rms.security.JwtUtil;
import com.example.rms.util.Constants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service for authentication operations
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        // Get tenant ID from request body or from context (header)
        Long tenantId = request.getTenantId();
        if (tenantId == null) {
            tenantId = TenantContext.getTenantIdLong();
        }

        if (tenantId == null) {
            throw new InvalidCredentialsException("Tenant ID is required either in request body or X-Tenant-ID header");
        }

        log.info("Login attempt for user: {} in tenant: {}", request.getUsername(), tenantId);

        // Find tenant and set context
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        if (!tenant.getActive()) {
            throw new InvalidCredentialsException("Tenant is not active");
        }

        // Set tenant context for database operations
        TenantContext.setTenantId(tenant.getSchemaName(), tenantId);

        // Find user
        User user = userRepository.findByUsernameAndTenantId(request.getUsername(), tenantId)
                .orElseThrow(() -> new InvalidCredentialsException());

        // Check if user is active and not deleted
        if (!user.getActive() || user.getDeleted()) {
            throw new InvalidCredentialsException("User account is not active");
        }

        // Verify password
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new InvalidCredentialsException();
        }

        // Generate JWT token and refresh token
        String token = jwtUtil.generateToken(user);
        String refreshToken = jwtUtil.generateRefreshToken(user);

        log.info("Login successful for user: {}", request.getUsername());

        return LoginResponse.builder()
                .token(token)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .userId(user.getId())
                .username(user.getUsername())
                .role(user.getRole().name())
                .tenantId(user.getTenantId())
                .build();
    }

    @Transactional
    public com.example.rms.dto.response.RegisterResponse register(com.example.rms.dto.request.RegisterRequest request, Long tenantId) {
        log.info("Registering new user: {} in tenant: {}", request.getUsername(), tenantId);

        // Validate tenant exists and is active
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        if (!tenant.getActive()) {
            throw new InvalidCredentialsException("Tenant is not active");
        }

        // Set tenant context
        TenantContext.setTenantId(tenant.getSchemaName(), tenantId);

        // Check if username already exists in this tenant
        if (userRepository.existsByUsernameAndTenantId(request.getUsername(), tenantId)) {
            throw new InvalidCredentialsException("Username already exists in this tenant");
        }

        // Check if email already exists in this tenant
        if (userRepository.existsByEmailAndTenantId(request.getEmail(), tenantId)) {
            throw new InvalidCredentialsException("Email already exists in this tenant");
        }

        // Create new user
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setEmail(request.getEmail());
        user.setFullName(request.getFullName());
        user.setRole(request.getRole());
        user.setTenantId(tenantId);
        user.setActive(true);
        user.setDeleted(false);

        user = userRepository.save(user);

        log.info("User registered successfully: {}", user.getUsername());

        return com.example.rms.dto.response.RegisterResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .role(user.getRole().name())
                .tenantId(user.getTenantId())
                .createdAt(user.getCreatedAt())
                .message("User registered successfully. Please login to continue.")
                .build();
    }

    @Transactional(readOnly = true)
    public com.example.rms.dto.response.RefreshTokenResponse refreshToken(com.example.rms.dto.request.RefreshTokenRequest request, Long tenantId) {
        log.info("Refreshing token for tenant: {}", tenantId);

        String refreshToken = request.getRefreshToken();

        // Validate refresh token
        if (!jwtUtil.validateToken(refreshToken)) {
            throw new InvalidCredentialsException("Invalid or expired refresh token");
        }

        // Extract user information from refresh token
        Long userId = jwtUtil.extractUserId(refreshToken);
        Long tokenTenantId = jwtUtil.extractTenantId(refreshToken);

        // Validate tenant ID matches the token
        if (!tokenTenantId.equals(tenantId)) {
            throw new InvalidCredentialsException("Tenant ID mismatch");
        }

        // Find tenant and set context
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName(), tenantId);

        // Find user
        User user = userRepository.findByIdAndTenantIdAndDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new InvalidCredentialsException("User not found"));

        // Verify user is still active
        if (!user.getActive() || user.getDeleted()) {
            throw new InvalidCredentialsException("User account is not active");
        }

        // Generate new tokens
        String newToken = jwtUtil.generateToken(user);
        String newRefreshToken = jwtUtil.generateRefreshToken(user);

        log.info("Token refreshed successfully for user: {}", user.getUsername());

        return com.example.rms.dto.response.RefreshTokenResponse.builder()
                .token(newToken)
                .refreshToken(newRefreshToken)
                .tokenType("Bearer")
                .build();
    }

    @Transactional
    public com.example.rms.dto.response.MessageResponse changePassword(com.example.rms.dto.request.ChangePasswordRequest request, Long userId, Long tenantId) {
        log.info("Changing password for user ID: {}", userId);

        // Find tenant and set context
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName(), tenantId);

        // Find user
        User user = userRepository.findByIdAndTenantIdAndDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Verify current password
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new InvalidCredentialsException("Current password is incorrect");
        }

        // Update password
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        log.info("Password changed successfully for user: {}", user.getUsername());

        return com.example.rms.dto.response.MessageResponse.builder()
                .message("Password changed successfully")
                .build();
    }

    @Transactional(readOnly = true)
    public com.example.rms.dto.response.ForgotPasswordResponse forgotPassword(com.example.rms.dto.request.ForgotPasswordRequest request, Long tenantId) {
        log.info("Processing forgot password request for email: {}", request.getEmail());

        // Find tenant and set context
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName(), tenantId);

        // Find user by email
        User user = userRepository.findByEmailAndTenantId(request.getEmail(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User with this email not found"));

        // Generate reset token
        String resetToken = jwtUtil.generateResetPasswordToken(user);

        // In production, send email with reset link
        // For now, just return the token for testing
        log.info("Password reset token generated for user: {}", user.getUsername());

        return com.example.rms.dto.response.ForgotPasswordResponse.builder()
                .message("Password reset instructions have been sent to your email")
                .resetToken(resetToken) // Remove this in production
                .build();
    }

    @Transactional
    public com.example.rms.dto.response.MessageResponse resetPassword(com.example.rms.dto.request.ResetPasswordRequest request, Long tenantId) {
        log.info("Processing password reset for tenant: {}", tenantId);

        String resetToken = request.getResetToken();

        // Validate reset token
        if (!jwtUtil.validateToken(resetToken)) {
            throw new InvalidCredentialsException("Invalid or expired reset token");
        }

        // Extract user information from reset token
        Long userId = jwtUtil.extractUserId(resetToken);
        Long tokenTenantId = jwtUtil.extractTenantId(resetToken);

        // Validate tenant ID matches the token
        if (!tokenTenantId.equals(tenantId)) {
            throw new InvalidCredentialsException("Tenant ID mismatch");
        }

        // Find tenant and set context
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName(), tenantId);

        // Find user
        User user = userRepository.findByIdAndTenantIdAndDeletedFalse(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Update password
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        log.info("Password reset successfully for user: {}", user.getUsername());

        return com.example.rms.dto.response.MessageResponse.builder()
                .message("Password has been reset successfully. Please login with your new password.")
                .build();
    }

    @Transactional(readOnly = true)
    public com.example.rms.dto.response.MessageResponse logout() {
        // In a stateless JWT setup, logout is typically handled client-side by discarding the token
        // For enhanced security, you could implement token blacklisting using Redis
        log.info("Logout request processed");

        return com.example.rms.dto.response.MessageResponse.builder()
                .message("Logged out successfully")
                .build();
    }
}
