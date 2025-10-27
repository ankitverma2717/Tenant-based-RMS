package com.example.rms.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Tenant creation/update request DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TenantRequest {

    @NotBlank(message = "Tenant name is required")
    @Pattern(regexp = "^[a-zA-Z0-9_-]+$", message = "Tenant name must contain only alphanumeric characters, hyphens, and underscores")
    private String name;

    @Min(value = 1, message = "Maximum users must be at least 1")
    private Integer maxUsers = 50;

    @Min(value = 1, message = "Maximum resources must be at least 1")
    private Integer maxResources = 500;

    @NotBlank(message = "Admin username is required")
    @Size(min = 3, max = 50, message = "Admin username must be between 3 and 50 characters")
    private String adminUsername;

    @NotBlank(message = "Admin password is required")
    @Size(min = 6, message = "Admin password must be at least 6 characters")
    private String adminPassword;

    @NotBlank(message = "Admin email is required")
    @Email(message = "Admin email should be valid")
    private String adminEmail;
}
