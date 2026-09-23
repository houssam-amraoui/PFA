package com.recruitai.auth.repository;

import com.recruitai.auth.entity.AuthSession;
import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface AuthSessionRepository extends JpaRepository<AuthSession,UUID>{
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select s from AuthSession s where s.id=:id")
    Optional<AuthSession> lockById(@Param("id") UUID id);
    List<AuthSession> findByUserId(UUID userId);
}
