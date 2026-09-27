package com.recruitai.auth.dto;

import com.recruitai.user.api.UserRole;
import jakarta.validation.constraints.*;
import java.util.*;

public final class AuthDtos {
    private AuthDtos() {}
    public enum AccountType { CANDIDATE, COMPANY }
    public record RegisterRequest(@NotBlank @Size(max=100) String firstName,@NotBlank @Size(max=100) String lastName,
            @NotBlank @Email @Size(max=254) String email,@NotBlank String password,@NotNull AccountType accountType,
            @AssertTrue boolean termsAccepted,@NotBlank String termsVersion) {}
    public record RegisterResponse(UUID userId,String nextStep) {}
    public record LoginRequest(@NotBlank @Email @Size(max=254) String email,@NotBlank String password) {}
    public record ForgotPasswordRequest(@NotBlank @Email @Size(max=254) String email) {}
    public record ResetPasswordRequest(@NotBlank String token,@NotBlank String newPassword) {}
    public record ChangePasswordRequest(@NotBlank String currentPassword,@NotBlank String newPassword) {}
    public record VerifyEmailRequest(@NotBlank String token) {}
    public record ResendVerificationRequest(@NotBlank @Email @Size(max=254) String email) {}
    public record UserIdentity(UUID id,String firstName,String lastName,String email,UserRole role,boolean enabled,
            boolean emailVerified,long version) {}
    public record MembershipContext(UUID id,UUID companyId,UserRole role,boolean active,String verificationStatus) {}
    public record SessionView(UserIdentity user,MembershipContext membership,boolean setupRequired,List<String> permissions) {}
    public record TokenResponse(String accessToken,String tokenType,long expiresIn,SessionView session) {}
    public record AuthConfig(boolean emailVerificationEnabled,String termsVersion,int passwordMinCharacters,int passwordMaxUtf8Bytes) {}
    public record Acknowledgement(String message) {}
    public record CsrfResponse(String token,String headerName) {}
    public record AcceptInvitationRequest(@NotBlank String token,
            @Size(max=100) String firstName,@Size(max=100) String lastName,
            String password,Boolean termsAccepted,String termsVersion) {}
    public record InvitationAcceptanceResponse(MembershipContext membership,String nextStep) {}
}
