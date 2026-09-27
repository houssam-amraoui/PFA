package com.recruitai.user.repository;

import com.recruitai.user.entity.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.List;
import com.recruitai.user.api.UserRole;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {
    Optional<User> findByEmail(String email);
    long countByEnabled(boolean enabled);
    long countByRoleAndEnabled(UserRole role, boolean enabled);

    interface RoleCount { String getRole(); long getTotal(); }
    @Query(value = "select role, count(*) as total from users group by role", nativeQuery = true)
    List<RoleCount> countByRole();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> lockById(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.role = :role and u.enabled = true order by u.id")
    List<User> lockEnabledByRole(@Param("role") UserRole role);
}
