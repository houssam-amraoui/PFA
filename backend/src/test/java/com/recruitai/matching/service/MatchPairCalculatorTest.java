package com.recruitai.matching.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.recruitai.candidate.api.*;
import com.recruitai.candidate.api.CandidateMatchingAccess.*;
import com.recruitai.job.api.JobMatchingAccess.*;
import com.recruitai.job.api.JobStatus;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.matching.config.MatchScoringProperties;
import com.recruitai.matching.repository.SemanticSimilarityRepository.EmbeddingIdentity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class MatchPairCalculatorTest {
    @Test
    void calculatesAllComponentsAndPersistsOneCompletePair() {
        SemanticSimilarityScorer semantic = mock(SemanticSimilarityScorer.class);
        when(semantic.score(any(), any())).thenReturn(Optional.of(ComponentScore.applicable(
                BigDecimal.valueOf(80), "semantic")));
        when(semantic.identity(any(), any())).thenReturn(Optional.of(new EmbeddingIdentity("openai","model","r1",3)));
        MatchUpsertService upserts = mock(MatchUpsertService.class);
        var calculator = new MatchPairCalculator(new SkillComponentScorer(), new ExperienceComponentScorer(),
                new EducationComponentScorer(), new LocationWorkModeComponentScorer(), new LanguageComponentScorer(),
                semantic, new MatchScoreAggregator(new MatchScoringProperties()), upserts);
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

    @Test
    void leavesPairUnpublishedWhenCompatibleVectorsAreUnavailable() {
        SemanticSimilarityScorer semantic=mock(SemanticSimilarityScorer.class);when(semantic.score(any(),any())).thenReturn(Optional.empty());
        MatchUpsertService upserts=mock(MatchUpsertService.class);
        var calculator=new MatchPairCalculator(new SkillComponentScorer(),new ExperienceComponentScorer(),new EducationComponentScorer(),
                new LocationWorkModeComponentScorer(),new LanguageComponentScorer(),semantic,
                new MatchScoreAggregator(new MatchScoringProperties()),upserts);
        var candidate=new CandidateMatchSource(UUID.randomUUID(),UUID.randomUUID(),"A B",null,null,null,null,null,null,
                ProfileVisibility.PRIVATE,true,1,UUID.randomUUID(),List.of(),List.of(),List.of(),List.of(),List.of(),Set.of(),List.of(),Instant.now());
        var job=new JobMatchSource(UUID.randomUUID(),UUID.randomUUID(),"C",null,VerificationStatus.VERIFIED,"J",null,null,null,WorkMode.REMOTE,
                ContractType.FULL_TIME,null,null,JobStatus.PUBLISHED,Instant.now().plusSeconds(60),Instant.now(),1,List.of(),List.of());
        assertThat(calculator.calculate(candidate,job)).isFalse(); verifyNoInteractions(upserts);
    }
}
