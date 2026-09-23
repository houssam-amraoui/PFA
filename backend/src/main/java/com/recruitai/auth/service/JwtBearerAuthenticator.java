package com.recruitai.auth.service;

import com.recruitai.common.security.*;
import java.util.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class JwtBearerAuthenticator implements BearerAuthenticator {
    private final JwtService jwt; private final AuthService auth;
    public JwtBearerAuthenticator(JwtService jwt,AuthService auth){this.jwt=jwt;this.auth=auth;}
    @Override public Authentication authenticate(String token){
        try{
            Jwt value=jwt.decode(token);UUID userId=UUID.fromString(value.getSubject());UUID sessionId=UUID.fromString(value.getClaimAsString("sid"));
            String role=value.getClaimAsString("role");Number version=value.getClaim("sv");
            if(version==null||!auth.validSession(sessionId,userId,version.longValue()))throw new BadCredentialsException("invalid");
            AuthenticatedUser principal=new AuthenticatedUser(userId,sessionId,role,version.longValue());
            return UsernamePasswordAuthenticationToken.authenticated(principal,token,List.of(new SimpleGrantedAuthority("ROLE_"+role)));
        }catch(Exception e){if(e instanceof AuthenticationException a)throw a;throw new BadCredentialsException("invalid",e);}
    }
}
