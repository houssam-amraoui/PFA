package com.recruitai.matching;

import com.recruitai.matching.entity.CandidateEmbedding;
import com.recruitai.matching.repository.CandidateEmbeddingRepository;
import com.recruitai.matching.service.SemanticSimilarityScorer;
import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers
class EmbeddingPersistenceIT {
    @Container static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:0.8.2-pg17").asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("recruitai.auth.signing-secret", () -> "integration-test-secret-32-bytes-long");
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired CandidateEmbeddingRepository embeddings;
    @Autowired SemanticSimilarityScorer semanticSimilarity;

    @Test
    void storesDimensionUnspecifiedCandidateAndJobVectorsAndRejectsDimensionMismatch() {
        UUID profile = profile(); UUID analysis = analysis(profile); UUID job = job();
        Instant now = Instant.now(); byte[] hash = new byte[32];
        CandidateEmbedding candidate = new CandidateEmbedding(profile, analysis, 1, "openai", "embed",
                "configured", 3, hash, now);
        UUID claim = UUID.randomUUID(); candidate.start(claim, now, now.plusSeconds(60));
        candidate.complete(claim, new float[]{1, 2, 3}, now);
        embeddings.saveAndFlush(candidate);

        jdbc.update("""
                insert into job_embeddings(id,job_id,provider,model,model_revision,dimensions,input_hash,
                  embedding,status,source_revision,generated_at,matching_status,matching_updated_at,created_at,updated_at)
                values (?,?, 'openai','embed','configured',2,?,cast(? as vector),'READY',1,?,'PENDING',?,?,?)
                """, UUID.randomUUID(), job, hash, "[4,5]", now, now, now, now);

        assertThat(jdbc.queryForObject("select vector_dims(embedding) from candidate_embeddings where id=?",
                Integer.class, candidate.id())).isEqualTo(3);
        assertThat(jdbc.queryForObject("select vector_dims(embedding) from job_embeddings where job_id=?",
                Integer.class, job)).isEqualTo(2);

        assertThatThrownBy(() -> jdbc.update("""
                insert into job_embeddings(id,job_id,provider,model,model_revision,dimensions,input_hash,
                  embedding,status,source_revision,generated_at,matching_status,matching_updated_at,created_at,updated_at)
                values (?,?, 'openai','embed','configured',3,?,cast(? as vector),'READY',1,?,'PENDING',?,?,?)
                """, UUID.randomUUID(), job(), hash, "[1,2]", now, now, now, now))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasRootCauseInstanceOf(SQLException.class);
    }

    @Test
    void calculatesExactCompatibleCosineSimilarityAndExcludesIncompatibleIdentity() {
        UUID profile = profile(); UUID analysis = analysis(profile); UUID job = job();
        Instant now = Instant.now(); byte[] hash = new byte[32];
        CandidateEmbedding candidate = new CandidateEmbedding(profile, analysis, 1, "openai", "embed",
                "configured", 3, hash, now);
        UUID claim = UUID.randomUUID(); candidate.start(claim, now, now.plusSeconds(60));
        candidate.complete(claim, new float[]{1, 0, 0}, now); embeddings.saveAndFlush(candidate);
        jdbc.update("""
                insert into job_embeddings(id,job_id,provider,model,model_revision,dimensions,input_hash,
                  embedding,status,source_revision,generated_at,matching_status,matching_updated_at,created_at,updated_at)
                values (?,?, 'openai','embed','configured',3,?,cast(? as vector),'READY',1,?,'PENDING',?,?,?)
                """, UUID.randomUUID(), job, hash, "[1,1,0]", now, now, now, now);

        var semanticScore = semanticSimilarity.score(profile, job);
        assertThat(semanticScore).isPresent();
        assertThat(semanticScore.orElseThrow().score().doubleValue()).isCloseTo(70.710678,
                org.assertj.core.data.Offset.offset(0.0001));

        UUID incompatibleJob = job();
        jdbc.update("""
                insert into job_embeddings(id,job_id,provider,model,model_revision,dimensions,input_hash,
                  embedding,status,source_revision,generated_at,matching_status,matching_updated_at,created_at,updated_at)
                values (?,?, 'openai','other-model','configured',3,?,cast(? as vector),'READY',1,?,'PENDING',?,?,?)
                """, UUID.randomUUID(), incompatibleJob, hash, "[1,0,0]", now, now, now, now);
        assertThat(semanticSimilarity.score(profile, incompatibleJob)).isEmpty();
    }

    private UUID profile() {
        UUID user = UUID.randomUUID();
        jdbc.update("""
                insert into users(id,first_name,last_name,email,password_hash,role,enabled,
                  security_version,terms_version,terms_accepted_at)
                values (?,?,?,?,?,'CANDIDATE',true,0,'test',now())
                """, user, "Vector", "Tester", user + "@example.com", "hash");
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
        jdbc.update("insert into companies(id,name) values (?,?)", company, "Vector Co");
        UUID job = UUID.randomUUID();
        jdbc.update("insert into jobs(id,company_id,created_by_user_id,title) values (?,?,?,?)",
                job, company, owner, "Engineer");
        return job;
    }
}
