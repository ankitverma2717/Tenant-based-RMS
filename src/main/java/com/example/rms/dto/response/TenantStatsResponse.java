package com.example.rms.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for tenant statistics
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantStatsResponse {
    private Long tenantId;
    private String tenantName;
    private Long currentUsers;
    private Integer maxUsers;
    private Long currentResources;
    private Integer maxResources;
    private Boolean active;
    private Double userUsagePercentage;
    private Double resourceUsagePercentage;
}
