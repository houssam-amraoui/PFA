package com.recruitai.candidate.controller;

import com.recruitai.candidate.dto.CandidateDtos.*;
import com.recruitai.candidate.service.CandidateProfileService;
import com.recruitai.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/candidates/me")
@PreAuthorize("hasRole('CANDIDATE')")
public class CandidateProfileController {
    private final CandidateProfileService profiles;
    public CandidateProfileController(CandidateProfileService profiles) { this.profiles = profiles; }

    @GetMapping
    public ResponseEntity<CandidateProfileView> get(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(profiles.getCurrent(user.userId(), user.role()));
    }

    @PutMapping
    public ResponseEntity<CandidateProfileView> update(@AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody UpdateCandidateProfileRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(profiles.updateCurrent(user.userId(), user.role(), request));
    }
}
