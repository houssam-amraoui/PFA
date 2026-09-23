package com.recruitai.auth.service;

import com.recruitai.auth.entity.AccountTokenPurpose;
import java.util.UUID;

record AccountTokenIssued(UUID userId,String email,AccountTokenPurpose purpose,String token) {}
