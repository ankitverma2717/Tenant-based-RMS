package com.example.rms.service;

import com.example.rms.config.multitenancy.TenantContext;
import com.example.rms.dto.response.AuditLogResponse;
import com.example.rms.exception.ResourceNotFoundException;
import com.example.rms.model.entity.AuditLog;
import com.example.rms.model.entity.Tenant;
import com.example.rms.model.entity.User;
import com.example.rms.model.enums.AuditAction;
import com.example.rms.repository.AuditLogRepository;
import com.example.rms.repository.TenantRepository;
import com.example.rms.repository.UserRepository;
import com.example.rms.util.Constants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Service for audit log operations
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;

    @Transactional
    public void logAction(Long userId, Long tenantId, AuditAction action, String entityType, Long entityId, String details, String ipAddress) {
        log.debug("Logging action: {} by user: {} for entity: {} id: {}", action, userId, entityType, entityId);

        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElse(null);

        if (tenant != null) {
            TenantContext.setTenantId(tenant.getSchemaName());

            AuditLog auditLog = AuditLog.builder()
                    .userId(userId)
                    .action(action)
                    .entityType(entityType)
                    .entityId(entityId)
                    .details(details)
                    .ipAddress(ipAddress)
                    .timestamp(LocalDateTime.now())
                    .tenantId(tenantId)
                    .build();

            auditLogRepository.save(auditLog);
        }
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getAuditLogs(Long tenantId, Pageable pageable) {
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        Page<AuditLog> auditLogs = auditLogRepository.findByTenantId(tenantId, pageable);

        return auditLogs.map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getAuditLogsByUser(Long tenantId, Long userId, Pageable pageable) {
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        Page<AuditLog> auditLogs = auditLogRepository.findByTenantIdAndUserId(tenantId, userId, pageable);

        return auditLogs.map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> getAuditLogsByAction(Long tenantId, AuditAction action, Pageable pageable) {
        Tenant tenant = tenantRepository.findByIdAndDeletedFalse(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(Constants.ERROR_TENANT_NOT_FOUND));

        TenantContext.setTenantId(tenant.getSchemaName());

        Page<AuditLog> auditLogs = auditLogRepository.findByTenantIdAndAction(tenantId, action, pageable);

        return auditLogs.map(this::mapToResponse);
    }

    private AuditLogResponse mapToResponse(AuditLog auditLog) {
        User user = userRepository.findById(auditLog.getUserId()).orElse(null);
        String username = user != null ? user.getUsername() : "Unknown";

        return AuditLogResponse.builder()
                .id(auditLog.getId())
                .userId(auditLog.getUserId())
                .username(username)
                .action(auditLog.getAction())
                .entityType(auditLog.getEntityType())
                .entityId(auditLog.getEntityId())
                .details(auditLog.getDetails())
                .ipAddress(auditLog.getIpAddress())
                .timestamp(auditLog.getTimestamp())
                .tenantId(auditLog.getTenantId())
                .build();
    }
}
