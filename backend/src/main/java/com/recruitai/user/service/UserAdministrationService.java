package com.recruitai.user.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.user.api.UserAdministration;
import com.recruitai.user.api.UserEnabledChanged;
import com.recruitai.user.api.UserRole;
import com.recruitai.user.entity.User;
import com.recruitai.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAdministrationService implements UserAdministration {
    private final UserRepository users;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public UserAdministrationService(UserRepository users, Clock clock,
            ApplicationEventPublisher events) {
        this.users = users;
        this.clock = clock;
        this.events = events;
    }

    @Override
    @Transactional(readOnly = true)
    public Counts counts() {
        EnumMap<UserRole, Long> byRole = zeroCounts();
        users.countByRole().forEach(row -> byRole.put(UserRole.valueOf(row.getRole()), row.getTotal()));
        long total = users.count();
        long enabled = users.countByEnabled(true);
        return new Counts(total, enabled, total - enabled, byRole);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserSummary> search(String q, Set<UserRole> roles, Boolean enabled,
            String sort, int page, int size) {
        String search = normalizeSearch(q);
        Sort order = parseSort(sort);
        Specification<User> specification = (root, query, builder) -> {
            var conditions = new ArrayList<Predicate>();
            if (search != null) {
                String pattern = "%" + escapeLike(search) + "%";
                conditions.add(builder.or(
                        builder.like(builder.lower(root.get("firstName")), pattern, '\\'),
                        builder.like(builder.lower(root.get("lastName")), pattern, '\\'),
                        builder.like(builder.lower(root.get("email")), pattern, '\\'),
                        builder.like(builder.lower(builder.concat(builder.concat(root.get("firstName"), " "),
                                root.get("lastName"))), pattern, '\\')));
            }
            if (roles != null && !roles.isEmpty()) conditions.add(root.get("role").in(roles));
            if (enabled != null) conditions.add(builder.equal(root.get("enabled"), enabled));
            return builder.and(conditions.toArray(Predicate[]::new));
        };
        var result = users.findAll(specification, PageRequest.of(page, size, order));
        return new Page<>(result.getContent().stream().map(UserAdministrationService::summary).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<UserSummary> findById(UUID userId) {
        return users.findById(userId).map(UserAdministrationService::summary);
    }

    @Override
    @Transactional
    public UserSummary changeEnabled(UUID userId, UUID actorUserId, boolean enabled,
            String reason, long expectedVersion) {
        if (reason == null || reason.isBlank() || reason.trim().length() > 1000) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "A reason between 1 and 1000 characters is required.");
        }
        Instant now = clock.instant();
        User user;
        java.util.List<User> enabledAdmins = java.util.List.of();
        if (!enabled) {
            User existing = users.findById(userId).orElseThrow(UserAdministrationService::notFound);
            if (existing.role() == UserRole.PLATFORM_ADMIN) {
                enabledAdmins = users.lockEnabledByRole(UserRole.PLATFORM_ADMIN);
                user = enabledAdmins.stream().filter(value -> value.id().equals(userId)).findFirst()
                        .orElseGet(() -> users.lockById(userId).orElseThrow(UserAdministrationService::notFound));
            } else {
                user = users.lockById(userId).orElseThrow(UserAdministrationService::notFound);
            }
        } else {
            user = users.lockById(userId).orElseThrow(UserAdministrationService::notFound);
        }
        if (user.version() != expectedVersion) {
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT",
                    "The user changed. Refresh before retrying.");
        }
        if (!enabled && userId.equals(actorUserId)) {
            throw new ApiException(HttpStatus.CONFLICT, "SELF_DISABLE_FORBIDDEN",
                    "A platform administrator cannot disable their own account.");
        }
        if (!enabled && user.role() == UserRole.PLATFORM_ADMIN && user.enabled()
                && enabledAdmins.size() <= 1) {
            throw new ApiException(HttpStatus.CONFLICT, "LAST_PLATFORM_ADMIN",
                    "The last enabled platform administrator cannot be disabled.");
        }
        if (user.enabled() != enabled) {
            user.changeEnabled(enabled, now);
            users.saveAndFlush(user);
            events.publishEvent(new UserEnabledChanged(user.id(), enabled, now));
        }
        return summary(user);
    }

    @Override
    @Transactional(readOnly = true)
    public long enabledCount(UserRole role) {
        return users.countByRoleAndEnabled(role, true);
    }

    private static UserSummary summary(User user) {
        return new UserSummary(user.id(), user.firstName(), user.lastName(), user.email(), user.role(),
                user.enabled(), user.emailVerifiedAt() != null, user.version(), user.createdAt(), user.updatedAt());
    }

    private static EnumMap<UserRole, Long> zeroCounts() {
        EnumMap<UserRole, Long> result = new EnumMap<>(UserRole.class);
        for (UserRole role : UserRole.values()) result.put(role, 0L);
        return result;
    }

    static String normalizeSearch(String q) {
        if (q == null) return null;
        String value = q.trim();
        if (value.isEmpty() || value.length() > 200) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Search text must contain between 1 and 200 characters.");
        }
        return value.toLowerCase(Locale.ROOT);
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    static Sort parseSort(String raw) {
        String value = raw == null ? "createdAt,desc" : raw;
        String[] parts = value.split(",", -1);
        if (parts.length != 2 || !Set.of("createdAt", "lastName", "email").contains(parts[0])
                || !Set.of("asc", "desc").contains(parts[1])) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Sort must use createdAt, lastName, or email with asc or desc direction.");
        }
        Sort.Direction direction = Sort.Direction.fromString(parts[1]);
        Sort.Order primary = new Sort.Order(direction, parts[0]);
        if (!parts[0].equals("createdAt")) primary = primary.ignoreCase();
        return Sort.by(primary, Sort.Order.asc("id"));
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "User was not found.");
    }
}
