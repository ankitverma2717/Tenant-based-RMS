package com.example.rms.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for activating/deactivating user
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActivateUserRequest {

    @NotNull(message = "Active status is required")
    private Boolean active;
}
