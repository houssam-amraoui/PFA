package com.recruitai.auth;

import com.recruitai.auth.config.AuthProperties;
import com.recruitai.auth.dto.AuthDtos.*;
import com.recruitai.auth.repository.*;
import com.recruitai.auth.service.*;
import com.recruitai.auth.entity.*;
import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.*;
import com.recruitai.user.api.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    UserAccountService users=mock(UserAccountService.class);AuthSessionRepository sessions=mock(AuthSessionRepository.class);
    RefreshTokenRepository refresh=mock(RefreshTokenRepository.class);AccountTokenRepository account=mock(AccountTokenRepository.class);
    JwtService jwt=mock(JwtService.class);ApplicationEventPublisher events=mock(ApplicationEventPublisher.class);
    CompanyMembershipReader companyMemberships=mock(CompanyMembershipReader.class);
    CompanyInvitationAcceptance companyInvitations=mock(CompanyInvitationAcceptance.class);
    AuthService service;

    @BeforeEach void setup(){
        AuthProperties p=new AuthProperties("issuer","audience","01234567890123456789012345678901",Duration.ofMinutes(10),Duration.ofDays(7),
                Duration.ofMinutes(30),Duration.ofHours(24),false,"v1",12,72,true,10,5,Duration.ofMinutes(15));
        service=new AuthService(users,sessions,refresh,account,new BCryptPasswordEncoder(4),new TokenSecrets(),jwt,p,
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"),ZoneOffset.UTC),events,companyMemberships,companyInvitations);
        when(companyMemberships.findByUserId(any())).thenReturn(Optional.empty());
    }

    @Test void candidateRegistrationNormalizesEmailHashesPasswordAndCannotAcceptRole(){
        when(users.findByNormalizedEmail("person@example.com")).thenReturn(Optional.empty());
        when(users.create(any())).thenAnswer(invocation->{CreateUserCommand c=invocation.getArgument(0);
            return new UserAccount(UUID.randomUUID(),c.firstName(),c.lastName(),c.normalizedEmail(),c.passwordHash(),c.role(),true,c.emailVerifiedAt(),0,0);});
        RegisterResponse response=service.register(new RegisterRequest(" Ada "," Lovelace "," Person@Example.COM ","correct horse battery",AccountType.CANDIDATE,true,"v1"));
        ArgumentCaptor<CreateUserCommand> command=ArgumentCaptor.forClass(CreateUserCommand.class);verify(users).create(command.capture());
        assertThat(command.getValue().normalizedEmail()).isEqualTo("person@example.com");
        assertThat(command.getValue().role()).isEqualTo(UserRole.CANDIDATE);
        assertThat(command.getValue().passwordHash()).startsWith("$2").doesNotContain("correct horse battery");
        assertThat(response.nextStep()).isEqualTo("SIGN_IN");
    }

    @Test void companyRegistrationCreatesOnlyCompanyAdminIdentityInSetupState(){
        when(users.findByNormalizedEmail(any())).thenReturn(Optional.empty());
        when(users.create(any())).thenAnswer(invocation->{CreateUserCommand c=invocation.getArgument(0);
            return new UserAccount(UUID.randomUUID(),c.firstName(),c.lastName(),c.normalizedEmail(),c.passwordHash(),c.role(),true,c.emailVerifiedAt(),0,0);});
        service.register(new RegisterRequest("Grace","Hopper","founder@example.com","correct horse battery",AccountType.COMPANY,true,"v1"));
        ArgumentCaptor<CreateUserCommand> command=ArgumentCaptor.forClass(CreateUserCommand.class);verify(users).create(command.capture());
        assertThat(command.getValue().role()).isEqualTo(UserRole.COMPANY_ADMIN);
        verifyNoInteractions(sessions,refresh);
    }

    @Test void companyMembershipIsReflectedInAuthenticatedSession(){
        UUID userId=UUID.randomUUID();UserAccount admin=new UserAccount(userId,"Grace","Hopper","founder@example.com","hash",
                UserRole.COMPANY_ADMIN,true,Instant.now(),0,0);UUID companyId=UUID.randomUUID();
        when(users.findById(userId)).thenReturn(Optional.of(admin));
        when(companyMemberships.findByUserId(userId)).thenReturn(Optional.of(new CompanyMembershipSnapshot(
                UUID.randomUUID(),companyId,MembershipRole.COMPANY_ADMIN,true,VerificationStatus.VERIFIED)));

        SessionView session=service.me(userId);

        assertThat(session.setupRequired()).isFalse();
        assertThat(session.membership().companyId()).isEqualTo(companyId);
        assertThat(session.permissions()).containsExactly("EDIT_COMPANY","MANAGE_MEMBERS","MANAGE_JOBS",
                "MANAGE_APPLICATIONS","DISCOVER_CANDIDATES");
    }

    @Test void refreshRotatesOnceAndReuseRevokesTheFamily(){
        String hash=new BCryptPasswordEncoder(4).encode("correct horse battery");UUID userId=UUID.randomUUID();
        UserAccount user=new UserAccount(userId,"A","User","a@example.com",hash,UserRole.CANDIDATE,true,Instant.now(),0,0);
        when(users.findByNormalizedEmail("a@example.com")).thenReturn(Optional.of(user));
        when(users.findById(userId)).thenReturn(Optional.of(user));when(sessions.save(any())).thenAnswer(i->i.getArgument(0));
        when(refresh.save(any())).thenAnswer(i->i.getArgument(0));when(refresh.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));
        AuthService.IssuedSession login=service.login(new LoginRequest("a@example.com","correct horse battery"));
        ArgumentCaptor<RefreshToken> saved=ArgumentCaptor.forClass(RefreshToken.class);verify(refresh).save(saved.capture());
        RefreshToken original=saved.getValue();AuthSession family=sessions.findAll().stream().findFirst().orElse(null);
        ArgumentCaptor<AuthSession> familyCaptor=ArgumentCaptor.forClass(AuthSession.class);verify(sessions).save(familyCaptor.capture());family=familyCaptor.getValue();
        when(refresh.findByHash(any())).thenReturn(Optional.of(original));when(sessions.lockById(family.id())).thenReturn(Optional.of(family));
        service.refresh(login.refreshToken());
        assertThat(original.consumed()).isTrue();
        assertThatThrownBy(()->service.refresh(login.refreshToken())).isInstanceOfSatisfying(ApiException.class,
                error->assertThat(error.code()).isEqualTo("REFRESH_REUSED"));
        assertThat(family.activeAt(Instant.parse("2026-01-01T00:00:01Z"))).isFalse();
    }

    @Test void resetTokenIsOneTimeAndRevokesEverySession(){
        UUID userId=UUID.randomUUID();TokenSecrets secrets=new TokenSecrets();String raw=secrets.create();Instant now=Instant.parse("2026-01-01T00:00:00Z");
        AccountToken token=new AccountToken(userId,AccountTokenPurpose.PASSWORD_RESET,secrets.hash(raw),now,now.plusSeconds(60));
        UserAccount user=new UserAccount(userId,"A","User","a@example.com",new BCryptPasswordEncoder(4).encode("old password value"),UserRole.CANDIDATE,true,now,0,0);
        when(account.lockByHashAndPurpose(any(),eq("PASSWORD_RESET"))).thenReturn(Optional.of(token));when(users.findById(userId)).thenReturn(Optional.of(user));
        when(users.updatePasswordAndIncrementSecurityVersion(eq(userId),any(),eq(now))).thenReturn(user);when(sessions.findByUserId(userId)).thenReturn(List.of());
        service.resetPassword(new ResetPasswordRequest(raw,"new password value"));
        verify(users).updatePasswordAndIncrementSecurityVersion(eq(userId),argThat(value->value.startsWith("$2")),eq(now));
        assertThatThrownBy(()->service.resetPassword(new ResetPasswordRequest(raw,"another password value")))
                .isInstanceOfSatisfying(ApiException.class,error->assertThat(error.code()).isEqualTo("INVALID_TOKEN"));
    }

    @Test void invitationAcceptanceCreatesOnlyRecruiterAndBindsTheAcceptedMembership(){
        String token="invitation-token";UUID membershipId=UUID.randomUUID();UUID companyId=UUID.randomUUID();
        when(companyInvitations.inspect(token)).thenReturn(new CompanyInvitationAcceptance.InvitationTarget("new@example.com"));
        when(users.findByNormalizedEmail("new@example.com")).thenReturn(Optional.empty());
        when(users.create(any())).thenAnswer(invocation->{CreateUserCommand command=invocation.getArgument(0);
            return new UserAccount(UUID.randomUUID(),command.firstName(),command.lastName(),command.normalizedEmail(),
                    command.passwordHash(),command.role(),true,command.emailVerifiedAt(),0,0);});
        when(companyInvitations.accept(eq(token),any())).thenReturn(new CompanyInvitationAcceptance.AcceptedMembership(
                membershipId,companyId,MembershipRole.RECRUITER,true,VerificationStatus.PENDING));

        InvitationAcceptanceResponse result=service.acceptInvitation(null,new AcceptInvitationRequest(token,"Rita","Recruiter",
                "correct horse battery",true,"v1"));

        ArgumentCaptor<CreateUserCommand> command=ArgumentCaptor.forClass(CreateUserCommand.class);verify(users).create(command.capture());
        assertThat(command.getValue().role()).isEqualTo(UserRole.RECRUITER);
        assertThat(command.getValue().normalizedEmail()).isEqualTo("new@example.com");
        assertThat(result.membership().id()).isEqualTo(membershipId);
        assertThat(result.nextStep()).isEqualTo("SIGN_IN");
    }

    @Test void existingInvitationAccountMustSignInBeforeAcceptance(){
        String token="invitation-token";
        when(companyInvitations.inspect(token)).thenReturn(new CompanyInvitationAcceptance.InvitationTarget("existing@example.com"));
        when(users.findByNormalizedEmail("existing@example.com")).thenReturn(Optional.of(new UserAccount(UUID.randomUUID(),
                "Rita","Recruiter","existing@example.com","hash",UserRole.RECRUITER,true,Instant.now(),0,0)));

        assertThatThrownBy(()->service.acceptInvitation(null,new AcceptInvitationRequest(token,"Rita","Recruiter",
                "correct horse battery",true,"v1"))).isInstanceOfSatisfying(ApiException.class,
                        error->assertThat(error.code()).isEqualTo("ACCOUNT_LOGIN_REQUIRED"));
        verify(companyInvitations,never()).accept(any(),any());
    }
}
