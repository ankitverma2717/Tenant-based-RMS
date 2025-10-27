package com.example.rms.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Tenant response DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantResponse {
    private Long id;
    private String name;
    private String schemaName;
    private Integer maxUsers;
    private Integer maxResources;
    private Boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
