package com.recruitai.matching.controller;

import com.recruitai.common.security.AuthenticatedUser;
import com.recruitai.matching.dto.MatchingDtos.*;
import com.recruitai.matching.service.MatchQueryService;
import com.recruitai.matching.service.MatchingQueryParser;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class MatchingController {
    private final MatchQueryService matches; private final MatchingQueryParser queries;
    public MatchingController(MatchQueryService matches, MatchingQueryParser queries) { this.matches=matches;this.queries=queries; }

    @GetMapping("/candidates/me/recommendations")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<Ranking<Recommendation>> recommendations(@RequestParam MultiValueMap<String,String> parameters,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(matches.recommendations(user.userId(),user.role(),queries.candidate(parameters)));
    }

    @GetMapping("/candidates/me/matches/{jobId}")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<MatchAvailability> candidateDetail(@PathVariable UUID jobId,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(matches.candidateDetail(user.userId(),user.role(),jobId));
    }

    @GetMapping("/jobs/{jobId}/candidate-matches")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<Ranking<CandidateMatchCard>> candidateMatches(@PathVariable UUID jobId,
            @RequestParam MultiValueMap<String,String> parameters,@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(matches.candidateMatches(jobId,user.userId(),user.role(),queries.recruiter(parameters)));
    }

    @GetMapping("/jobs/{jobId}/candidate-matches/{candidateId}")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<CandidateMatchDetail> recruiterDetail(@PathVariable UUID jobId,@PathVariable UUID candidateId,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(matches.recruiterDetail(jobId,candidateId,user.userId(),user.role()));
    }
}
