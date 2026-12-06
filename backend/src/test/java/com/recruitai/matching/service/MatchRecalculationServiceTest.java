package com.recruitai.matching.service;

import static org.mockito.Mockito.*;

import com.recruitai.candidate.api.*;
import com.recruitai.candidate.api.CandidateMatchingAccess.*;
import com.recruitai.job.api.JobMatchingAccess;
import com.recruitai.job.api.JobMatchingAccess.*;
import com.recruitai.job.api.JobStatus;
import com.recruitai.company.api.VerificationStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import org.junit.jupiter.api.Test;

class MatchRecalculationServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-25T12:00:00Z");

    @Test
    void candidateRecalculationProcessesEveryEligibleJob() {
        CandidateMatchingAccess candidates=mock(CandidateMatchingAccess.class);JobMatchingAccess jobs=mock(JobMatchingAccess.class);
        MatchPairCalculator calculator=mock(MatchPairCalculator.class);
        var candidate=candidate();var first=job();var second=job();
        when(candidates.findById(candidate.id())).thenReturn(Optional.of(candidate));
        when(jobs.findEligible(NOW,0,50)).thenReturn(new JobMatchSourcePage(List.of(first),true));
        when(jobs.findEligible(NOW,1,50)).thenReturn(new JobMatchSourcePage(List.of(second),false));
        new MatchRecalculationService(candidates,jobs,calculator,Clock.fixed(NOW,ZoneOffset.UTC)).recalculateCandidate(candidate.id());
        verify(calculator).calculate(candidate,first);verify(calculator).calculate(candidate,second);
    }

    @Test
    void jobRecalculationContainsPairFailure() {
        CandidateMatchingAccess candidates=mock(CandidateMatchingAccess.class);JobMatchingAccess jobs=mock(JobMatchingAccess.class);
        MatchPairCalculator calculator=mock(MatchPairCalculator.class);
        var candidate=candidate();var job=job();when(jobs.findEligible(job.id(),NOW)).thenReturn(Optional.of(job));
        when(candidates.findAnalyzed(0,50)).thenReturn(new CandidateMatchSourcePage(List.of(candidate),false));
        when(calculator.calculate(candidate,job)).thenThrow(new IllegalStateException("unsafe detail"));
        new MatchRecalculationService(candidates,jobs,calculator,Clock.fixed(NOW,ZoneOffset.UTC)).recalculateJob(job.id());
        verify(calculator).calculate(candidate, job);
    }

    private static CandidateMatchSource candidate(){return new CandidateMatchSource(UUID.randomUUID(),UUID.randomUUID(),"A B",null,null,null,null,null,null,
            ProfileVisibility.DISCOVERABLE,true,1,UUID.randomUUID(),List.of(),List.of(),List.of(),List.of(),List.of(),Set.of(),List.of(),NOW);}
    private static JobMatchSource job(){return new JobMatchSource(UUID.randomUUID(),UUID.randomUUID(),"Company",null,VerificationStatus.VERIFIED,"Job",null,null,null,WorkMode.REMOTE,
            ContractType.FULL_TIME,null,null,JobStatus.PUBLISHED,NOW.plusSeconds(3600),NOW,1,List.of(),List.of());}
}
