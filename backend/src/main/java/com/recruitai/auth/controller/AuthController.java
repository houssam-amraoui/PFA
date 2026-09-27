package com.recruitai.auth.controller;

import com.recruitai.auth.config.AuthProperties;
import com.recruitai.auth.dto.AuthDtos.*;
import com.recruitai.auth.service.*;
import com.recruitai.common.security.AuthenticatedUser;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import java.time.Duration;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/auth")
public class AuthController {
    private static final String COOKIE="refresh_token";
    private final AuthService auth;private final AuthRateLimiter limits;private final AuthProperties properties;
    public AuthController(AuthService auth,AuthRateLimiter limits,AuthProperties properties){this.auth=auth;this.limits=limits;this.properties=properties;}
    @GetMapping("/config") public AuthConfig config(){return auth.config();}
    @GetMapping("/csrf") public CsrfResponse csrf(CsrfToken token){return new CsrfResponse(token.getToken(),token.getHeaderName());}
    @PostMapping("/register")
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request){
        RegisterResponse result=auth.register(request);return ResponseEntity.created(java.net.URI.create("/api/v1/auth/me")).body(result);
    }
    @PostMapping("/login") public TokenResponse login(@Valid @RequestBody LoginRequest request,HttpServletRequest servlet,HttpServletResponse response){
        limits.login(key(servlet,request.email()));AuthService.IssuedSession result=auth.login(request);writeCookie(response,result);return result.response();
    }
    @PostMapping("/refresh") public TokenResponse refresh(@CookieValue(name=COOKIE,required=false) String token,HttpServletResponse response){
        AuthService.IssuedSession result=auth.refresh(token);writeCookie(response,result);return result.response();
    }
    @PostMapping("/logout") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@CookieValue(name=COOKIE,required=false) String token,HttpServletResponse response){auth.logout(token);clearCookie(response);}
    @GetMapping("/me") public SessionView me(@AuthenticationPrincipal AuthenticatedUser principal){return auth.me(principal.userId());}
    @PostMapping("/forgot-password") @ResponseStatus(HttpStatus.ACCEPTED)
    public Acknowledgement forgot(@Valid @RequestBody ForgotPasswordRequest request,HttpServletRequest servlet){
        limits.recovery(key(servlet,request.email()));return auth.forgotPassword(request.email());
    }
    @PostMapping("/reset-password") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@Valid @RequestBody ResetPasswordRequest request,HttpServletRequest servlet,HttpServletResponse response){
        limits.recovery("reset:"+servlet.getRemoteAddr());auth.resetPassword(request);clearCookie(response);
    }
    @PostMapping("/change-password") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(@AuthenticationPrincipal AuthenticatedUser principal,@Valid @RequestBody ChangePasswordRequest request,HttpServletResponse response){
        auth.changePassword(principal.userId(),request);clearCookie(response);
    }
    @PostMapping("/verify-email") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(@Valid @RequestBody VerifyEmailRequest request){auth.verifyEmail(request.token());}
    @PostMapping("/resend-verification") @ResponseStatus(HttpStatus.ACCEPTED)
    public Acknowledgement resend(@Valid @RequestBody ResendVerificationRequest request,HttpServletRequest servlet){
        limits.recovery(key(servlet,request.email()));return auth.resendVerification(request.email());
    }
    @PostMapping("/accept-invitation")
    public ResponseEntity<InvitationAcceptanceResponse> acceptInvitation(
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody AcceptInvitationRequest request){
        InvitationAcceptanceResponse result=auth.acceptInvitation(principal==null?null:principal.userId(),request);
        return ResponseEntity.created(java.net.URI.create("/api/v1/companies/"+result.membership().companyId()
                +"/members/"+result.membership().id())).body(result);
    }
    private void writeCookie(HttpServletResponse response,AuthService.IssuedSession session){
        long seconds=Math.max(0,Duration.between(java.time.Instant.now(),session.refreshExpiresAt()).toSeconds());
        ResponseCookie cookie=ResponseCookie.from(COOKIE,session.refreshToken()).httpOnly(true).secure(properties.secureCookie())
                .sameSite("Lax").path("/api/v1/auth").maxAge(seconds).build();response.addHeader(HttpHeaders.SET_COOKIE,cookie.toString());
    }
    private void clearCookie(HttpServletResponse response){response.addHeader(HttpHeaders.SET_COOKIE,ResponseCookie.from(COOKIE,"").httpOnly(true)
            .secure(properties.secureCookie()).sameSite("Lax").path("/api/v1/auth").maxAge(Duration.ZERO).build().toString());}
    private static String key(HttpServletRequest request,String email){return request.getRemoteAddr()+":"+AuthService.normalizeEmail(email);}
}
