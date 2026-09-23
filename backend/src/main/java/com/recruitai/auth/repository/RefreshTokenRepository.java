package com.recruitai.auth.repository;

import com.recruitai.auth.entity.RefreshToken;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken,UUID>{
    @Query(value="select * from refresh_tokens where token_hash=:hash",nativeQuery=true)
    Optional<RefreshToken> findByHash(@Param("hash") byte[] hash);
    List<RefreshToken> findBySessionId(UUID sessionId);
    @Modifying @Query("update RefreshToken t set t.revokedAt=:now where t.sessionId=:sessionId and t.revokedAt is null")
    int revokeForSession(@Param("sessionId") UUID sessionId,@Param("now") Instant now);
}
