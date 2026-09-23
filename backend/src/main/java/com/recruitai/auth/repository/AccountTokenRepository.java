package com.recruitai.auth.repository;

import com.recruitai.auth.entity.*;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface AccountTokenRepository extends JpaRepository<AccountToken,UUID>{
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(value="select * from account_tokens where token_hash=:hash and purpose=:purpose",nativeQuery=true)
    Optional<AccountToken> lockByHashAndPurpose(@Param("hash") byte[] hash,@Param("purpose") String purpose);
    @Modifying @Query("update AccountToken t set t.revokedAt=:now where t.userId=:userId and t.purpose=:purpose and t.consumedAt is null and t.revokedAt is null")
    int revokeLive(@Param("userId") UUID userId,@Param("purpose") AccountTokenPurpose purpose,@Param("now") Instant now);
}
