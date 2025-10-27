package com.example.rms.repository;

import com.example.rms.model.entity.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for Resource entity operations
 * Operates on tenant-specific schemas
 */
@Repository
public interface ResourceRepository extends JpaRepository<Resource, Long> {

    Optional<Resource> findByIdAndTenantIdAndDeletedFalse(Long id, Long tenantId);

    Page<Resource> findByTenantIdAndDeletedFalse(Long tenantId, Pageable pageable);

    List<Resource> findByOwnerIdAndDeletedFalse(Long ownerId);

    long countByOwnerIdAndDeletedFalse(Long ownerId);

    long countByTenantIdAndDeletedFalse(Long tenantId);

    @Query("SELECT r FROM Resource r WHERE r.tenantId = :tenantId AND r.deleted = false " +
           "AND (:name IS NULL OR LOWER(r.name) LIKE LOWER(CONCAT('%', :name, '%'))) " +
           "AND (:ownerId IS NULL OR r.ownerId = :ownerId)")
    Page<Resource> searchResources(
            @Param("tenantId") Long tenantId,
            @Param("name") String name,
            @Param("ownerId") Long ownerId,
            Pageable pageable
    );
}
