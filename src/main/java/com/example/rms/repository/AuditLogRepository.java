package com.example.rms.repository;

import com.example.rms.model.entity.AuditLog;
import com.example.rms.model.enums.AuditAction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository for AuditLog entity operations
 * Operates on tenant-specific schemas
 */
@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    Page<AuditLog> findByTenantId(Long tenantId, Pageable pageable);

    Page<AuditLog> findByTenantIdAndUserId(Long tenantId, Long userId, Pageable pageable);

    Page<AuditLog> findByTenantIdAndAction(Long tenantId, AuditAction action, Pageable pageable);

    List<AuditLog> findByTenantIdAndTimestampBetween(
            Long tenantId,
            LocalDateTime start,
            LocalDateTime end
    );

    long countByTenantId(Long tenantId);
}
