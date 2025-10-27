package com.example.rms.repository;

import com.example.rms.model.entity.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for Tenant entity operations
 * Operates on the master schema (public)
 */
@Repository
public interface TenantRepository extends JpaRepository<Tenant, Long> {

    Optional<Tenant> findByName(String name);

    Optional<Tenant> findBySchemaName(String schemaName);

    boolean existsByName(String name);

    boolean existsBySchemaName(String schemaName);

    Optional<Tenant> findByIdAndDeletedFalse(Long id);
}
