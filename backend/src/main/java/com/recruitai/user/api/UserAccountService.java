package com.recruitai.user.api;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface UserAccountService {
    Optional<UserAccount> findByNormalizedEmail(String email);
    Optional<UserAccount> findById(UUID id);
    UserAccount create(CreateUserCommand command);
    UserAccount updatePasswordAndIncrementSecurityVersion(UUID id, String passwordHash, Instant now);
    UserAccount markEmailVerified(UUID id, Instant now);
    UserAccount updateIdentity(UUID id, String firstName, String lastName, Instant now);
}
