package com.recruitai.user.entity;

import com.recruitai.user.api.CreateUserCommand;
import com.recruitai.user.api.UserAccount;
import com.recruitai.user.api.UserRole;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {
    @Id private UUID id;
    @Column(name="first_name", nullable=false, length=100) private String firstName;
    @Column(name="last_name", nullable=false, length=100) private String lastName;
    @Column(nullable=false, unique=true, length=254) private String email;
    @Column(name="password_hash", nullable=false, length=255) private String passwordHash;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=32) private UserRole role;
    @Column(nullable=false) private boolean enabled;
    @Column(name="email_verified_at") private Instant emailVerifiedAt;
    @Column(name="security_version", nullable=false) private long securityVersion;
    @Column(name="terms_version", nullable=false, length=100) private String termsVersion;
    @Column(name="terms_accepted_at", nullable=false) private Instant termsAcceptedAt;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    @Column(name="updated_at", nullable=false) private Instant updatedAt;
    @Version @Column(nullable=false) private long version;

    protected User() {}

    public User(CreateUserCommand command, Instant now) {
        id = UUID.randomUUID(); firstName = command.firstName(); lastName = command.lastName();
        email = command.normalizedEmail(); passwordHash = command.passwordHash(); role = command.role();
        enabled = true; emailVerifiedAt = command.emailVerifiedAt(); securityVersion = 0;
        termsVersion = command.termsVersion(); termsAcceptedAt = command.termsAcceptedAt();
        createdAt = now; updatedAt = now;
    }

    public void changePassword(String hash, Instant now) {
        passwordHash = hash; securityVersion++; updatedAt = now;
    }

    public void markVerified(Instant now) {
        if (emailVerifiedAt == null) { emailVerifiedAt = now; updatedAt = now; }
    }

    public void updateIdentity(String firstName, String lastName, Instant now) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.updatedAt = now;
    }

    public UUID id() { return id; }
    public String firstName() { return firstName; }
    public String lastName() { return lastName; }
    public String email() { return email; }
    public UserRole role() { return role; }
    public boolean enabled() { return enabled; }
    public Instant emailVerifiedAt() { return emailVerifiedAt; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
    public long version() { return version; }

    public void changeEnabled(boolean enabled, Instant now) {
        if (this.enabled == enabled) return;
        this.enabled = enabled;
        this.securityVersion++;
        this.updatedAt = now;
    }

    public UserAccount snapshot() {
        return new UserAccount(id, firstName, lastName, email, passwordHash, role, enabled,
                emailVerifiedAt, securityVersion, version);
    }
}
