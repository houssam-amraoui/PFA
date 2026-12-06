package com.recruitai.matching;

import com.recruitai.matching.entity.MatchResult.SkillDetailData;
import com.recruitai.matching.entity.MatchSkillType;
import com.recruitai.matching.repository.MatchRankingRepository;
import com.recruitai.matching.service.ComponentScore;
import com.recruitai.matching.service.MatchScoreAggregator;
import com.recruitai.matching.service.MatchScoreAggregator.MatchComponent;
import com.recruitai.matching.service.MatchUpsertService;
import com.recruitai.matching.service.MatchUpsertService.MatchUpsertCommand;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@org.springframework.context.annotation.Import(com.recruitai.MySqlJdbcTestConfiguration.class)
@Testcontainers
class MatchPersistenceIT {
    @Container static final MySQLContainer<?> DATABASE = new MySQLContainer<>(
            DockerImageName.parse("mysql:8.4"));

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("recruitai.auth.signing-secret", () -> "integration-test-secret-32-bytes-long");
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired MatchScoreAggregator aggregator;
    @Autowired MatchUpsertService upserts;
    @Autowired MatchRankingRepository rankings;

    @Test
    void candidateRankingBindsInstantAsUtcMySqlTimestamp() {
        UUID profile = profile();
        UUID job = job();
        jdbc.update("update companies set verification_status='VERIFIED' where id=(select company_id from jobs where id=?)", job);
        jdbc.update("""
                update jobs set status='PUBLISHED', description='Test job', work_mode='REMOTE',
                  contract_type='FULL_TIME', application_deadline=?, published_at=now()
                where id=?
                """, Instant.now().plusSeconds(3600).atOffset(java.time.ZoneOffset.UTC), job);

        var criteria = new MatchRankingRepository.CandidateCriteria(
                Instant.now(), null, Set.of(), Set.of(), null, null, null,
                null, null, Set.of(), Set.of(), null,
                "m.total_score desc", 0, 20);

        var result = rankings.candidate(profile, criteria, "v1");

        assertThat(result.eligibleCount()).isEqualTo(1);
        assertThat(result.scoredCount()).isZero();
        assertThat(result.ids()).isEmpty();
    }

    @Test
    void storesMatchProvenanceAndSkillDetailsAndRejectsInvalidApplicability() {
        UUID profile = profile();
        UUID analysis = analysis(profile);
        UUID job = job();
        UUID match = UUID.randomUUID();
        UUID skill = skill();
        Instant now = Instant.now();

        insertMatch(match, profile, analysis, job, now, null, false, "0.0000000000");
        jdbc.update("insert into match_skill_details(id,match_result_id,skill_id,skill_name,match_type) values (?,?,?,?,?)",
                UUID.randomUUID(), match, skill, "Java", "MATCHED");

        assertThat(jdbc.queryForObject("select total_score from match_results where id=?", String.class, match))
                .isEqualTo("95.00");
        assertThat(jdbc.queryForObject("select count(*) from match_skill_details where match_result_id=?", Integer.class, match))
                .isEqualTo(1);

        UUID invalidProfile = profile();
        UUID invalidAnalysis = analysis(invalidProfile);
        assertThatThrownBy(() -> insertMatch(UUID.randomUUID(), invalidProfile, invalidAnalysis, job(), now,
                "0.00", false, "0.0000000000"))
                .isInstanceOf(DataAccessException.class)
                .hasRootCauseInstanceOf(java.sql.SQLException.class);
    }

    @Test
    void upsertsPairAtomicallyWhilePreservingMatchIdentityAndReplacingDetails() {
        UUID profile = profile(); UUID analysis = analysis(profile); UUID job = job(); UUID skill = skill();
        var aggregation = aggregator.aggregate(Map.of(
                MatchComponent.SKILL, ComponentScore.applicable(new BigDecimal("50"), "one required skill missing"),
                MatchComponent.EXPERIENCE, ComponentScore.applicable(new BigDecimal("100"), "experience met"),
                MatchComponent.EDUCATION, ComponentScore.inapplicable("not required"),
                MatchComponent.LOCATION, ComponentScore.applicable(new BigDecimal("100"), "location met"),
                MatchComponent.LANGUAGE, ComponentScore.inapplicable("not required")));
        var first = upserts.upsert(new MatchUpsertCommand(profile, job, analysis, 1, 1, aggregation,
                List.of(new SkillDetailData(skill, "Java", MatchSkillType.MISSING_REQUIRED))));
        UUID matchId = first.id();

        var second = upserts.upsert(new MatchUpsertCommand(profile, job, analysis, 1, 2, aggregation,
                List.of(new SkillDetailData(skill, "Java", MatchSkillType.MATCHED))));

        assertThat(second.id()).isEqualTo(matchId);
        assertThat(jdbc.queryForObject("select count(*) from match_results where candidate_profile_id=? and job_id=?",
                Integer.class, profile, job)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select match_type from match_skill_details where match_result_id=?",
                String.class, matchId)).isEqualTo("MATCHED");
        assertThat(jdbc.queryForObject("select explanation from match_results where id=?", String.class, matchId))
                .doesNotContain("Missing required skills");
    }

    private void insertMatch(UUID id, UUID profile, UUID analysis, UUID job, Instant now,
            String educationScore, boolean educationApplicable, String educationWeight) {
        jdbc.update("""
                insert into match_results(id,candidate_profile_id,job_id,source_analysis_id,profile_revision,
                  job_revision,scoring_version,total_score,
                  skill_score,skill_applicable,skill_weight,experience_score,experience_applicable,experience_weight,
                  education_score,education_applicable,education_weight,location_score,location_applicable,location_weight,
                  language_score,language_applicable,language_weight,
                  component_evidence,explanation,calculated_at)
                values (?,?,?,?,1,1,'v2',95.00,
                  100,true,0.5000000000,75,true,0.2000000000,CAST(? AS DECIMAL(5,2)),?,CAST(? AS DECIMAL(12,10)),
                  100,true,0.3000000000,null,false,0.0000000000,
                  CAST('{}' AS JSON),'Stored deterministic explanation',?)
                """, id, profile, job, analysis, educationScore, educationApplicable, educationWeight,
                now.atOffset(java.time.ZoneOffset.UTC));
    }

    private UUID profile() {
        UUID user = UUID.randomUUID();
        jdbc.update("""
                insert into users(id,first_name,last_name,email,password_hash,role,enabled,
                  security_version,terms_version,terms_accepted_at)
                values (?,?,?,?,?,'CANDIDATE',true,0,'test',now())
                """, user, "Match", "Candidate", user + "@example.com", "hash");
        UUID profile = UUID.randomUUID();
        jdbc.update("insert into candidate_profiles(id,user_id,profile_revision) values (?,?,1)", profile, user);
        return profile;
    }

    private UUID analysis(UUID profile) {
        UUID cv = UUID.randomUUID();
        jdbc.update("""
                insert into cv_documents(id,candidate_profile_id,original_filename,stored_filename,storage_key,mime_type,size_bytes)
                values (?,?,?,?,?,'application/pdf',10)
                """, cv, profile, "resume.pdf", cv + ".pdf", cv + ".pdf");
        UUID analysis = UUID.randomUUID();
        jdbc.update("""
                insert into cv_analyses(id,cv_document_id,candidate_profile_id,attempt_number,status,structured_result,
                  provider,model,captured_profile_version,created_at,started_at,completed_at)
                values (?,?,?,1,'COMPLETED','{}','openai','chat',0,now(),now(),now())
                """, analysis, cv, profile);
        jdbc.update("update candidate_profiles set source_analysis_id=? where id=?", analysis, profile);
        return analysis;
    }

    private UUID job() {
        UUID owner = UUID.randomUUID();
        jdbc.update("""
                insert into users(id,first_name,last_name,email,password_hash,role,enabled,
                  security_version,terms_version,terms_accepted_at)
                values (?,?,?,?,?,'COMPANY_ADMIN',true,0,'test',now())
                """, owner, "Job", "Owner", owner + "@example.com", "hash");
        UUID company = UUID.randomUUID();
        jdbc.update("insert into companies(id,name) values (?,?)", company, "Match Co");
        UUID job = UUID.randomUUID();
        jdbc.update("insert into jobs(id,company_id,created_by_user_id,title,content_revision) values (?,?,?,?,1)",
                job, company, owner, "Engineer");
        return job;
    }

    private UUID skill() {
        UUID skill = UUID.randomUUID();
        jdbc.update("insert into skills(id,normalized_name,display_name) values (?,?,?)", skill, "java-" + skill, "Java");
        return skill;
    }
}
