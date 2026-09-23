package com.recruitai.auth.service;

import com.recruitai.auth.entity.AccountTokenPurpose;
import java.util.UUID;

/** Development-safe placeholder. A production private delivery adapter replaces this bean. */
public class DevelopmentAccountTokenSink implements AccountTokenDelivery {
    @Override public void deliver(UUID userId,String email,AccountTokenPurpose purpose,String token) {
        // Deliberately neither logged nor exposed through HTTP.
    }
}
