package com.recruitai.auth.service;

import com.recruitai.auth.config.AuthProperties;
import com.recruitai.auth.dto.AuthDtos.*;
import com.recruitai.auth.entity.*;
import com.recruitai.auth.repository.*;
import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.*;
import com.recruitai.user.api.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    public record IssuedSession(TokenResponse response,String refreshToken,Instant refreshExpiresAt) {}
    private static final String ACK="If the account is eligible, instructions will be sent.";
    private final UserAccountService users; private final AuthSessionRepository sessions; private final RefreshTokenRepository refreshTokens;
    private final AccountTokenRepository accountTokens; private final PasswordEncoder passwords; private final TokenSecrets secrets;
    private final JwtService jwt; private final AuthProperties properties; private final Clock clock; private final ApplicationEventPublisher events;
    private final CompanyMembershipReader companyMemberships;
    private final CompanyInvitationAcceptance companyInvitations;
    public AuthService(UserAccountService users,AuthSessionRepository sessions,RefreshTokenRepository refreshTokens,
            AccountTokenRepository accountTokens,PasswordEncoder passwords,TokenSecrets secrets,JwtService jwt,
            AuthProperties properties,Clock clock,ApplicationEventPublisher events,
            CompanyMembershipReader companyMemberships,CompanyInvitationAcceptance companyInvitations){
        this.users=users;this.sessions=sessions;this.refreshTokens=refreshTokens;this.accountTokens=accountTokens;
        this.passwords=passwords;this.secrets=secrets;this.jwt=jwt;this.properties=properties;this.clock=clock;this.events=events;
        this.companyMemberships=companyMemberships;
        this.companyInvitations=companyInvitations;
    }
    public AuthConfig config(){return new AuthConfig(properties.emailVerificationEnabled(),properties.termsVersion(),properties.passwordMinCharacters(),properties.passwordMaxUtf8Bytes());}
    @Transactional
    public RegisterResponse register(RegisterRequest request){
        validatePassword(request.password());
        if(!properties.termsVersion().equals(request.termsVersion())) throw new ApiException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","The terms version is not current.");
        String email=normalizeEmail(request.email());
        if(users.findByNormalizedEmail(email).isPresent()) throw new ApiException(HttpStatus.CONFLICT,"EMAIL_IN_USE","An account already uses this email.");
        Instant now=clock.instant(); UserRole role=request.accountType()==AccountType.CANDIDATE?UserRole.CANDIDATE:UserRole.COMPANY_ADMIN;
        try {
            UserAccount user=users.create(new CreateUserCommand(request.firstName().trim(),request.lastName().trim(),email,
                    passwords.encode(request.password()),role,properties.emailVerificationEnabled()?null:now,request.termsVersion(),now));
            if(properties.emailVerificationEnabled()) issueAccountToken(user,AccountTokenPurpose.EMAIL_VERIFICATION,properties.verificationTokenLifetime());
            return new RegisterResponse(user.id(),properties.emailVerificationEnabled()?"VERIFY_EMAIL":"SIGN_IN");
        } catch(DataIntegrityViolationException e){throw new ApiException(HttpStatus.CONFLICT,"EMAIL_IN_USE","An account already uses this email.");}
    }
    @Transactional
    public IssuedSession login(LoginRequest request){
        UserAccount user=users.findByNormalizedEmail(normalizeEmail(request.email())).orElse(null);
        if(user==null||!user.enabled()||!passwords.matches(request.password(),user.passwordHash())) invalidCredentials();
        if(properties.emailVerificationEnabled()&&!user.emailVerified()) throw new ApiException(HttpStatus.FORBIDDEN,"VERIFICATION_REQUIRED","Verify the account before signing in.");
        Instant now=clock.instant(); AuthSession session=sessions.save(new AuthSession(user.id(),now,now.plus(properties.refreshTokenLifetime())));
        return issueSession(user,session,now);
    }
    @Transactional
    public IssuedSession refresh(String raw){
        if(raw==null||raw.isBlank()) throw sessionExpired();
        RefreshToken found=refreshTokens.findByHash(secrets.hash(raw)).orElseThrow(this::sessionExpired);
        AuthSession session=sessions.lockById(found.sessionId()).orElseThrow(this::sessionExpired);
        RefreshToken token=refreshTokens.findByHash(secrets.hash(raw)).orElseThrow(this::sessionExpired);
        Instant now=clock.instant();
        if(token.consumed()){session.revoke(now,"REFRESH_REUSE");refreshTokens.revokeForSession(session.id(),now);throw new ApiException(HttpStatus.UNAUTHORIZED,"REFRESH_REUSED","The session was revoked.");}
        if(!session.activeAt(now)||!token.liveAt(now)) throw sessionExpired();
        UserAccount user=users.findById(session.userId()).filter(UserAccount::enabled).orElseThrow(this::sessionExpired);
        token.consume(now); refreshTokens.saveAndFlush(token); return issueSession(user,session,now);
    }
    @Transactional
    public void logout(String raw){
        if(raw==null||raw.isBlank())return;
        refreshTokens.findByHash(secrets.hash(raw)).ifPresent(token->sessions.lockById(token.sessionId()).ifPresent(session->{
            Instant now=clock.instant();session.revoke(now,"LOGOUT");refreshTokens.revokeForSession(session.id(),now);
        }));
    }
    @Transactional(readOnly=true) public SessionView me(UUID userId){return view(users.findById(userId).filter(UserAccount::enabled).orElseThrow(this::sessionExpired));}
    @Transactional
    public Acknowledgement forgotPassword(String email){
        users.findByNormalizedEmail(normalizeEmail(email)).filter(UserAccount::enabled)
                .ifPresent(user->issueAccountToken(user,AccountTokenPurpose.PASSWORD_RESET,properties.passwordResetLifetime()));
        return new Acknowledgement(ACK);
    }
    @Transactional
    public void resetPassword(ResetPasswordRequest request){
        validatePassword(request.newPassword()); Instant now=clock.instant();
        AccountToken token=accountTokens.lockByHashAndPurpose(secrets.hash(request.token()),AccountTokenPurpose.PASSWORD_RESET.name())
                .filter(value->value.liveAt(now)).orElseThrow(this::invalidToken);
        UserAccount user=users.findById(token.userId()).filter(UserAccount::enabled).orElseThrow(this::invalidToken);
        if(passwords.matches(request.newPassword(),user.passwordHash())) throw new ApiException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","The new password must differ.");
        token.consume(now); users.updatePasswordAndIncrementSecurityVersion(user.id(),passwords.encode(request.newPassword()),now);revokeAll(user.id(),now,"PASSWORD_RESET");
    }
    @Transactional
    public void changePassword(UUID userId,ChangePasswordRequest request){
        validatePassword(request.newPassword());Instant now=clock.instant();UserAccount user=users.findById(userId).filter(UserAccount::enabled).orElseThrow(this::sessionExpired);
        if(!passwords.matches(request.currentPassword(),user.passwordHash())) throw new ApiException(HttpStatus.BAD_REQUEST,"CURRENT_PASSWORD_INVALID","The current password is invalid.");
        if(passwords.matches(request.newPassword(),user.passwordHash())) throw new ApiException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","The new password must differ.");
        users.updatePasswordAndIncrementSecurityVersion(user.id(),passwords.encode(request.newPassword()),now);revokeAll(user.id(),now,"PASSWORD_CHANGE");
    }
    @Transactional
    public void verifyEmail(String raw){
        requireVerificationEnabled();Instant now=clock.instant();AccountToken token=accountTokens.lockByHashAndPurpose(secrets.hash(raw),AccountTokenPurpose.EMAIL_VERIFICATION.name())
                .filter(value->value.liveAt(now)).orElseThrow(this::invalidToken);token.consume(now);users.markEmailVerified(token.userId(),now);
    }
    @Transactional
    public Acknowledgement resendVerification(String email){
        requireVerificationEnabled();users.findByNormalizedEmail(normalizeEmail(email)).filter(UserAccount::enabled).filter(u->!u.emailVerified())
                .ifPresent(user->issueAccountToken(user,AccountTokenPurpose.EMAIL_VERIFICATION,properties.verificationTokenLifetime()));return new Acknowledgement(ACK);
    }
    @Transactional
    public InvitationAcceptanceResponse acceptInvitation(UUID authenticatedUserId,AcceptInvitationRequest request){
        CompanyInvitationAcceptance.InvitationTarget target=companyInvitations.inspect(request.token());
        UserAccount user;
        Instant now=clock.instant();
        if(authenticatedUserId==null){
            if(users.findByNormalizedEmail(target.email()).isPresent()){
                throw new ApiException(HttpStatus.CONFLICT,"ACCOUNT_LOGIN_REQUIRED","Sign in to accept this invitation.");
            }
            validateNewInvitationAccount(request);
            try{
                user=users.create(new CreateUserCommand(request.firstName().trim(),request.lastName().trim(),target.email(),
                        passwords.encode(request.password()),UserRole.RECRUITER,now,request.termsVersion(),now));
            }catch(DataIntegrityViolationException exception){
                throw new ApiException(HttpStatus.CONFLICT,"ACCOUNT_LOGIN_REQUIRED","Sign in to accept this invitation.");
            }
        }else{
            if(request.firstName()!=null||request.lastName()!=null||request.password()!=null
                    ||request.termsAccepted()!=null||request.termsVersion()!=null){
                throw new ApiException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR",
                        "Authenticated invitation acceptance accepts only the token.");
            }
            user=users.findById(authenticatedUserId).filter(UserAccount::enabled).orElseThrow(this::sessionExpired);
        }
        CompanyInvitationAcceptance.AcceptedMembership accepted=companyInvitations.accept(request.token(),user.id());
        MembershipContext membership=new MembershipContext(accepted.id(),accepted.companyId(),UserRole.RECRUITER,
                accepted.active(),accepted.verificationStatus().name());
        return new InvitationAcceptanceResponse(membership,"SIGN_IN");
    }
    @Transactional(readOnly=true)
    public boolean validSession(UUID sessionId,UUID userId,long securityVersion){
        Instant now=clock.instant();return sessions.findById(sessionId).filter(s->s.userId().equals(userId)&&s.activeAt(now)).isPresent()
                &&users.findById(userId).filter(UserAccount::enabled).filter(u->u.securityVersion()==securityVersion).isPresent();
    }
    private IssuedSession issueSession(UserAccount user,AuthSession session,Instant now){
        String raw=secrets.create();Instant expiry=session.expiresAt();refreshTokens.save(new RefreshToken(session.id(),secrets.hash(raw),now,expiry));
        return new IssuedSession(new TokenResponse(jwt.issue(user,session.id()),"Bearer",properties.accessTokenLifetime().toSeconds(),view(user)),raw,expiry);
    }
    private SessionView view(UserAccount u){
        Optional<CompanyMembershipSnapshot> found=companyMemberships.findByUserId(u.id());
        MembershipContext membership=found.map(value->new MembershipContext(value.id(),value.companyId(),
                value.role()==MembershipRole.COMPANY_ADMIN?UserRole.COMPANY_ADMIN:UserRole.RECRUITER,
                value.active(),value.verificationStatus().name())).orElse(null);
        boolean setup=u.role()==UserRole.COMPANY_ADMIN&&found.isEmpty();
        List<String> permissions=permissions(u,found.orElse(null));
        return new SessionView(new UserIdentity(u.id(),u.firstName(),u.lastName(),u.email(),u.role(),u.enabled(),u.emailVerified(),u.version()),membership,setup,permissions);
    }
    private static List<String> permissions(UserAccount user,CompanyMembershipSnapshot membership){
        if(user.role()==UserRole.PLATFORM_ADMIN)return List.of("ADMINISTER_PLATFORM");
        if(user.role()==UserRole.COMPANY_ADMIN&&membership==null)return List.of("CREATE_COMPANY");
        if(membership==null||!membership.active()||!membership.role().name().equals(user.role().name()))return List.of();
        List<String> values=new ArrayList<>();
        if(user.role()==UserRole.COMPANY_ADMIN){values.add("EDIT_COMPANY");values.add("MANAGE_MEMBERS");}
        values.add("MANAGE_JOBS");values.add("MANAGE_APPLICATIONS");
        if(membership.verificationStatus()==VerificationStatus.VERIFIED)values.add("DISCOVER_CANDIDATES");
        return List.copyOf(values);
    }
    private void issueAccountToken(UserAccount user,AccountTokenPurpose purpose,Duration lifetime){
        Instant now=clock.instant();accountTokens.revokeLive(user.id(),purpose,now);String raw=secrets.create();
        accountTokens.save(new AccountToken(user.id(),purpose,secrets.hash(raw),now,now.plus(lifetime)));events.publishEvent(new AccountTokenIssued(user.id(),user.email(),purpose,raw));
    }
    private void revokeAll(UUID userId,Instant now,String reason){for(AuthSession s:sessions.findByUserId(userId)){s.revoke(now,reason);refreshTokens.revokeForSession(s.id(),now);}}
    private void validatePassword(String password){int bytes=password.getBytes(StandardCharsets.UTF_8).length;
        if(password.length()<properties.passwordMinCharacters()||bytes>properties.passwordMaxUtf8Bytes())throw new ApiException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","The password does not meet length requirements.");}
    private void requireVerificationEnabled(){if(!properties.emailVerificationEnabled())throw new ApiException(HttpStatus.CONFLICT,"VERIFICATION_DISABLED","Email verification is disabled.");}
    private void invalidCredentials(){throw new ApiException(HttpStatus.UNAUTHORIZED,"INVALID_CREDENTIALS","Email or password is invalid.");}
    private ApiException sessionExpired(){return new ApiException(HttpStatus.UNAUTHORIZED,"SESSION_EXPIRED","The session is invalid or expired.");}
    private ApiException invalidToken(){return new ApiException(HttpStatus.BAD_REQUEST,"INVALID_TOKEN","The token is invalid or expired.");}
    public static String normalizeEmail(String email){return email.trim().toLowerCase(Locale.ROOT);}
    private void validateNewInvitationAccount(AcceptInvitationRequest request){
        if(request.firstName()==null||request.firstName().isBlank()||request.lastName()==null||request.lastName().isBlank()
                ||request.password()==null||!Boolean.TRUE.equals(request.termsAccepted())
                ||request.termsVersion()==null||!properties.termsVersion().equals(request.termsVersion())){
            throw new ApiException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","Complete the required invitation fields.");
        }
        validatePassword(request.password());
    }
}
