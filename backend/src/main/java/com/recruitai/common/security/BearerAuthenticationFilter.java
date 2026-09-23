package com.recruitai.common.security;

import com.recruitai.common.exception.ApiProblems;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public final class BearerAuthenticationFilter extends OncePerRequestFilter {
    private final BearerAuthenticator authenticator;
    private final ApiProblems problems;

    public BearerAuthenticationFilter(BearerAuthenticator authenticator, ApiProblems problems) {
        this.authenticator = authenticator;
        this.problems = problems;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            try {
                SecurityContextHolder.getContext().setAuthentication(authenticator.authenticate(header.substring(7)));
            } catch (AuthenticationException exception) {
                SecurityContextHolder.clearContext();
                problems.write(request, response, HttpStatus.UNAUTHORIZED, "SESSION_EXPIRED", "The session is invalid or expired.");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
