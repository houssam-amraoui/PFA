package com.recruitai.matching.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.recruitai.candidate.api.*;
import com.recruitai.candidate.api.CandidateMatchingAccess.*;
import com.recruitai.job.api.JobMatchingAccess.*;
import com.recruitai.job.api.JobStatus;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.matching.config.MatchScoringProperties;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class MatchPairCalculatorTest {
    @Test
    void calculatesAllComponentsAndPersistsOneCompletePair() {
        MatchUpsertService upserts = mock(MatchUpsertService.class);
        var calculator = new MatchPairCalculator(new SkillComponentScorer(), new ExperienceComponentScorer(),
                new EducationComponentScorer(), new LocationWorkModeComponentScorer(), new LanguageComponentScorer(),
                new MatchScoreAggregator(new MatchScoringProperties()), upserts);
        UUID candidateId=UUID.randomUUID(), jobId=UUID.randomUUID(), analysisId=UUID.randomUUID(), skillId=UUID.randomUUID();
        var candidate=new CandidateMatchSource(candidateId,UUID.randomUUID(),"Ada Lovelace","Engineer",null,"Rabat","MA",
                BigDecimal.valueOf(5),EducationLevel.MASTER,ProfileVisibility.DISCOVERABLE,true,4,analysisId,
                List.of(new CandidateSkillRef(skillId,"Java",null,null,CandidateSkillSource.MANUAL)),List.of(),List.of(),List.of(),List.of(),Set.of(WorkMode.REMOTE),List.of(),Instant.now());
        var job=new JobMatchSource(jobId,UUID.randomUUID(),"Acme",null,VerificationStatus.VERIFIED,"Backend",null,null,null,WorkMode.REMOTE,
                ContractType.FULL_TIME,BigDecimal.valueOf(3),EducationLevel.BACHELOR,JobStatus.PUBLISHED,
                Instant.now().plusSeconds(3600),Instant.now(),7,List.of(new SkillRequirement(skillId,"Java",true,BigDecimal.ONE)),List.of());
        assertThat(calculator.calculate(candidate,job)).isTrue();
        verify(upserts).upsert(argThat(command -> command.candidateProfileId().equals(candidateId)
                && command.jobId().equals(jobId) && command.profileRevision()==4 && command.jobRevision()==7));
    }
}
