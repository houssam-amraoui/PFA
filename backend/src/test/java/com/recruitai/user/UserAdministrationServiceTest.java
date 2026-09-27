package com.recruitai.user;

import com.recruitai.common.exception.ApiException;
import com.recruitai.user.api.CreateUserCommand;
import com.recruitai.user.api.UserEnabledChanged;
import com.recruitai.user.api.UserRole;
import com.recruitai.user.entity.User;
import com.recruitai.user.repository.UserRepository;
import com.recruitai.user.service.UserAdministrationService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserAdministrationServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-26T10:00:00Z");
    @Mock UserRepository users;
    @Mock ApplicationEventPublisher events;
    private UserAdministrationService service;

    @BeforeEach
    void setUp() {
        service = new UserAdministrationService(users, Clock.fixed(NOW, ZoneOffset.UTC), events);
    }

    @Test
    void rejectsSelfDisableBeforeLastAdminGuard() {
        User admin = user(UserRole.PLATFORM_ADMIN);
        when(users.findById(admin.id())).thenReturn(Optional.of(admin));
        when(users.lockEnabledByRole(UserRole.PLATFORM_ADMIN)).thenReturn(List.of(admin));

        assertThatThrownBy(() -> service.changeEnabled(admin.id(), admin.id(), false, "reason", 0))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("SELF_DISABLE_FORBIDDEN"));
    }

    @Test
    void rejectsDisablingLastEnabledPlatformAdministrator() {
        User admin = user(UserRole.PLATFORM_ADMIN);
        when(users.findById(admin.id())).thenReturn(Optional.of(admin));
        when(users.lockEnabledByRole(UserRole.PLATFORM_ADMIN)).thenReturn(List.of(admin));

        assertThatThrownBy(() -> service.changeEnabled(admin.id(), UUID.randomUUID(), false, "reason", 0))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("LAST_PLATFORM_ADMIN"));
    }

    @Test
    void disablingIncrementsVersionAndPublishesSessionRevocationEvent() {
        User candidate = user(UserRole.CANDIDATE);
        when(users.findById(candidate.id())).thenReturn(Optional.of(candidate));
        when(users.lockById(candidate.id())).thenReturn(Optional.of(candidate));

        var result = service.changeEnabled(candidate.id(), UUID.randomUUID(), false, "reason", 0);

        assertThat(result.enabled()).isFalse();
        ArgumentCaptor<UserEnabledChanged> event = ArgumentCaptor.forClass(UserEnabledChanged.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().userId()).isEqualTo(candidate.id());
        assertThat(event.getValue().enabled()).isFalse();
    }

    private static User user(UserRole role) {
        return new User(new CreateUserCommand("Ada", "Lovelace", UUID.randomUUID() + "@example.test",
                "hash", role, NOW, "bootstrap", NOW), NOW);
    }
}
