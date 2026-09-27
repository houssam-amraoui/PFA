package com.recruitai.user.service;

import com.recruitai.user.api.*;
import com.recruitai.user.entity.User;
import com.recruitai.user.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;

@Service
public class JpaUserAccountService implements UserAccountService {
    private final UserRepository repository;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public JpaUserAccountService(UserRepository repository, Clock clock, ApplicationEventPublisher events) {
        this.repository = repository; this.clock = clock; this.events = events;
    }

    @Override @Transactional(readOnly=true)
    public Optional<UserAccount> findByNormalizedEmail(String email) {
        return repository.findByEmail(email).map(User::snapshot);
    }

    @Override @Transactional(readOnly=true)
    public Optional<UserAccount> findById(UUID id) { return repository.findById(id).map(User::snapshot); }

    @Override @Transactional
    public UserAccount create(CreateUserCommand command) {
        Instant now = clock.instant();
        UserAccount created = repository.save(new User(command, now)).snapshot();
        events.publishEvent(new UserCreated(created.id(), created.role(), now));
        return created;
    }

    @Override @Transactional
    public UserAccount updatePasswordAndIncrementSecurityVersion(UUID id, String hash, Instant now) {
        User user = repository.findById(id).orElseThrow(); user.changePassword(hash, now); return user.snapshot();
    }

    @Override @Transactional
    public UserAccount markEmailVerified(UUID id, Instant now) {
        User user = repository.findById(id).orElseThrow(); user.markVerified(now); return user.snapshot();
    }

    @Override @Transactional
    public UserAccount updateIdentity(UUID id, String firstName, String lastName, Instant now) {
        User user = repository.findById(id).orElseThrow();
        user.updateIdentity(firstName, lastName, now);
        return user.snapshot();
    }
}
