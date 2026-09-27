package com.recruitai.user.api;

import java.time.Instant;
import java.util.UUID;

/** Emitted synchronously so auth can revoke session families in the disabling transaction. */
public record UserEnabledChanged(UUID userId, boolean enabled, Instant changedAt) {}
