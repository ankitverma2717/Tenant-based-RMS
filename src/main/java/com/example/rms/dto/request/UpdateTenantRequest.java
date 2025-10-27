package com.example.rms.dto.request;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for updating tenant information
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTenantRequest {

    @Min(value = 1, message = "Maximum users must be at least 1")
    private Integer maxUsers;

    @Min(value = 1, message = "Maximum resources must be at least 1")
    private Integer maxResources;
}
