package com.recruitai.auth.service;

import com.recruitai.auth.entity.AccountTokenPurpose;
import java.util.UUID;

public interface AccountTokenDelivery { void deliver(UUID userId,String email,AccountTokenPurpose purpose,String token); }
