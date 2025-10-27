package com.example.rms.repository;

import com.example.rms.model.entity.User;
import com.example.rms.model.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for User entity operations
 * Operates on tenant-specific schemas
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsernameAndTenantId(String username, Long tenantId);

    Optional<User> findByIdAndTenantIdAndDeletedFalse(Long id, Long tenantId);

    List<User> findByTenantIdAndDeletedFalse(Long tenantId);

    long countByTenantIdAndDeletedFalse(Long tenantId);

    boolean existsByUsernameAndTenantId(String username, Long tenantId);

    boolean existsByEmailAndTenantId(String email, Long tenantId);

    Optional<User> findByEmailAndTenantId(String email, Long tenantId);

    List<User> findByTenantIdAndRoleAndDeletedFalse(Long tenantId, UserRole role);
}
