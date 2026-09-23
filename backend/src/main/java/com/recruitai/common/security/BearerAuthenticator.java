package com.recruitai.common.security;

import org.springframework.security.core.Authentication;

public interface BearerAuthenticator {
    Authentication authenticate(String token);
}
