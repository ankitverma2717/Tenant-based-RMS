package com.example.rms.security;

import com.example.rms.model.entity.User;
import com.example.rms.model.enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for JwtUtil
 */
@DisplayName("JwtUtil Unit Tests")
class JwtUtilTest {

    private JwtUtil jwtUtil;
    private User testUser;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();

        // Set test properties
        ReflectionTestUtils.setField(jwtUtil, "secret", "test-secret-key-that-is-long-enough-for-hs512-algorithm-requirements-minimum-512-bits");
        ReflectionTestUtils.setField(jwtUtil, "expiration", 3600000L); // 1 hour
        ReflectionTestUtils.setField(jwtUtil, "refreshExpiration", 86400000L); // 24 hours

        // Create test user
        testUser = User.builder()
                .username("testuser")
                .password("password")
                .role(UserRole.ADMIN)
                .tenantId(1L)
                .active(true)
                .build();
        testUser.setId(100L);
    }

    @Test
    @DisplayName("Should generate valid JWT token with user details")
    void testGenerateToken_Success() {
        // Act
        String token = jwtUtil.generateToken(testUser);

        // Assert
        assertThat(token).isNotNull();
        assertThat(token).isNotEmpty();
        assertThat(jwtUtil.validateToken(token)).isTrue();
    }

    @Test
    @DisplayName("Should extract username from token correctly")
    void testExtractUsername_Success() {
        // Arrange
        String token = jwtUtil.generateToken(testUser);

        // Act
        String username = jwtUtil.extractUsername(token);

        // Assert
        assertThat(username).isEqualTo("testuser");
    }

    @Test
    @DisplayName("Should extract userId from token correctly")
    void testExtractUserId_Success() {
        // Arrange
        String token = jwtUtil.generateToken(testUser);

        // Act
        Long userId = jwtUtil.extractUserId(token);

        // Assert
        assertThat(userId).isEqualTo(100L);
    }

    @Test
    @DisplayName("Should extract tenantId from token correctly")
    void testExtractTenantId_Success() {
        // Arrange
        String token = jwtUtil.generateToken(testUser);

        // Act
        Long tenantId = jwtUtil.extractTenantId(token);

        // Assert
        assertThat(tenantId).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should extract role from token correctly")
    void testExtractRole_Success() {
        // Arrange
        String token = jwtUtil.generateToken(testUser);

        // Act
        String role = jwtUtil.extractRole(token);

        // Assert
        assertThat(role).isEqualTo("ADMIN");
    }

    @Test
    @DisplayName("Should extract all claims from token correctly")
    void testExtractAllClaims_Success() {
        // Arrange
        String token = jwtUtil.generateToken(testUser);

        // Act
        Claims claims = jwtUtil.extractAllClaims(token);

        // Assert
        assertThat(claims).isNotNull();
        assertThat(claims.getSubject()).isEqualTo("testuser");
        assertThat(claims.get("userId")).isEqualTo(100);
        assertThat(claims.get("tenantId")).isEqualTo(1);
        assertThat(claims.get("role")).isEqualTo("ADMIN");
    }

    @Test
    @DisplayName("Should generate valid refresh token")
    void testGenerateRefreshToken_Success() {
        // Act
        String refreshToken = jwtUtil.generateRefreshToken(testUser);

        // Assert
        assertThat(refreshToken).isNotNull();
        assertThat(refreshToken).isNotEmpty();
        assertThat(jwtUtil.validateToken(refreshToken)).isTrue();

        // Verify it contains refresh token type
        Claims claims = jwtUtil.extractAllClaims(refreshToken);
        assertThat(claims.get("tokenType")).isEqualTo("refresh");
    }

    @Test
    @DisplayName("Should generate valid reset password token")
    void testGenerateResetPasswordToken_Success() {
        // Act
        String resetToken = jwtUtil.generateResetPasswordToken(testUser);

        // Assert
        assertThat(resetToken).isNotNull();
        assertThat(resetToken).isNotEmpty();
        assertThat(jwtUtil.validateToken(resetToken)).isTrue();

        // Verify it contains reset token type
        Claims claims = jwtUtil.extractAllClaims(resetToken);
        assertThat(claims.get("tokenType")).isEqualTo("reset");
    }

    @Test
    @DisplayName("Should validate token correctly")
    void testValidateToken_ValidToken() {
        // Arrange
        String token = jwtUtil.generateToken(testUser);

        // Act
        boolean isValid = jwtUtil.validateToken(token);

        // Assert
        assertThat(isValid).isTrue();
    }

    @Test
    @DisplayName("Should return false for invalid token")
    void testValidateToken_InvalidToken() {
        // Arrange
        String invalidToken = "invalid.token.here";

        // Act
        boolean isValid = jwtUtil.validateToken(invalidToken);

        // Assert
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("Should return false for malformed token")
    void testValidateToken_MalformedToken() {
        // Arrange
        String malformedToken = "malformed-token-without-proper-structure";

        // Act
        boolean isValid = jwtUtil.validateToken(malformedToken);

        // Assert
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("Should detect expired token correctly")
    void testIsTokenExpired_ExpiredToken() {
        // Arrange - Create a token with very short expiration
        ReflectionTestUtils.setField(jwtUtil, "expiration", -1000L); // Negative expiration
        String expiredToken = jwtUtil.generateToken(testUser);

        // Reset expiration back to normal
        ReflectionTestUtils.setField(jwtUtil, "expiration", 3600000L);

        // Act
        boolean isExpired = jwtUtil.isTokenExpired(expiredToken);

        // Assert
        assertThat(isExpired).isTrue();
    }

    @Test
    @DisplayName("Should return false for non-expired token")
    void testIsTokenExpired_ValidToken() {
        // Arrange
        String token = jwtUtil.generateToken(testUser);

        // Act
        boolean isExpired = jwtUtil.isTokenExpired(token);

        // Assert
        assertThat(isExpired).isFalse();
    }

    @Test
    @DisplayName("Should generate different tokens for different users")
    void testGenerateToken_DifferentUsers() {
        // Arrange
        User user1 = User.builder()
                .username("user1")
                .role(UserRole.ADMIN)
                .tenantId(1L)
                .build();
        user1.setId(1L);

        User user2 = User.builder()
                .username("user2")
                .role(UserRole.EMPLOYEE)
                .tenantId(2L)
                .build();
        user2.setId(2L);

        // Act
        String token1 = jwtUtil.generateToken(user1);
        String token2 = jwtUtil.generateToken(user2);

        // Assert
        assertThat(token1).isNotEqualTo(token2);
        assertThat(jwtUtil.extractUserId(token1)).isEqualTo(1L);
        assertThat(jwtUtil.extractUserId(token2)).isEqualTo(2L);
        assertThat(jwtUtil.extractTenantId(token1)).isEqualTo(1L);
        assertThat(jwtUtil.extractTenantId(token2)).isEqualTo(2L);
    }

    @Test
    @DisplayName("Should include tenant awareness in JWT claims")
    void testGenerateToken_TenantAwareness() {
        // Arrange
        User userTenant1 = User.builder()
                .username("user1")
                .role(UserRole.MANAGER)
                .tenantId(1L)
                .build();
        userTenant1.setId(1L);

        User userTenant2 = User.builder()
                .username("user2")
                .role(UserRole.MANAGER)
                .tenantId(2L)
                .build();
        userTenant2.setId(2L);

        // Act
        String token1 = jwtUtil.generateToken(userTenant1);
        String token2 = jwtUtil.generateToken(userTenant2);

        // Assert - Verify tenant isolation in JWT
        assertThat(jwtUtil.extractTenantId(token1)).isEqualTo(1L);
        assertThat(jwtUtil.extractTenantId(token2)).isEqualTo(2L);
        assertThat(jwtUtil.extractTenantId(token1)).isNotEqualTo(jwtUtil.extractTenantId(token2));
    }

    @Test
    @DisplayName("Should handle different roles correctly")
    void testGenerateToken_DifferentRoles() {
        // Arrange
        User admin = User.builder().username("admin").role(UserRole.ADMIN).tenantId(1L).build();
        admin.setId(1L);

        User manager = User.builder().username("manager").role(UserRole.MANAGER).tenantId(1L).build();
        manager.setId(2L);

        User employee = User.builder().username("employee").role(UserRole.EMPLOYEE).tenantId(1L).build();
        employee.setId(3L);

        // Act
        String adminToken = jwtUtil.generateToken(admin);
        String managerToken = jwtUtil.generateToken(manager);
        String employeeToken = jwtUtil.generateToken(employee);

        // Assert
        assertThat(jwtUtil.extractRole(adminToken)).isEqualTo("ADMIN");
        assertThat(jwtUtil.extractRole(managerToken)).isEqualTo("MANAGER");
        assertThat(jwtUtil.extractRole(employeeToken)).isEqualTo("EMPLOYEE");
    }
}
