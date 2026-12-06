package com.recruitai.access;

import com.recruitai.access.service.CvDeletionCoordinator;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@org.springframework.context.annotation.Import(com.recruitai.MySqlJdbcTestConfiguration.class)
@Testcontainers
class CvDeletionPersistenceIT {
    @Container static final MySQLContainer<?> DATABASE = new MySQLContainer<>(
            DockerImageName.parse("mysql:8.4"));

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("recruitai.auth.signing-secret", () -> "integration-test-secret-32-bytes-long");
        registry.add("spring.task.scheduling.enabled", () -> "false");
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired CvDeletionCoordinator deletion;

    @Test
    void detachesAdoptedAnalysisBeforeCvMetadataDeletion() {
        UUID userId = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();
        UUID cvId = UUID.randomUUID();
        UUID analysisId = UUID.randomUUID();
        jdbc.update("""
                insert into users(id,first_name,last_name,email,password_hash,role,enabled,
                                  security_version,terms_version,terms_accepted_at)
                values (?,?,?,?,?,'CANDIDATE',true,0,'test',now())
                """, userId, "CV", "Owner", userId + "@example.com", "hash");
        jdbc.update("insert into candidate_profiles(id,user_id) values (?,?)", profileId, userId);
        jdbc.update("""
                insert into cv_documents(id,candidate_profile_id,original_filename,stored_filename,
                                         storage_key,mime_type,size_bytes)
                values (?,?,?,?,?,'application/pdf',10)
                """, cvId, profileId, "resume.pdf", cvId + ".pdf", cvId + ".pdf");
        jdbc.update("""
                insert into cv_analyses(id,cv_document_id,candidate_profile_id,attempt_number,status,
                                        structured_result,captured_profile_version,created_at,started_at,completed_at)
                values (?,?,?,1,'COMPLETED',CAST('{}' AS JSON),0,now(6),now(6),now(6))
                """, analysisId, cvId, profileId);
        jdbc.update("update candidate_profiles set source_analysis_id=? where id=?", analysisId, profileId);
        deletion.markAndDetach(cvId, userId, "CANDIDATE", 0);

        assertThat(jdbc.queryForObject(
                "select source_analysis_id from candidate_profiles where id=?", UUID.class, profileId)).isNull();
        assertThat(jdbc.update("delete from cv_documents where id=?", cvId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from cv_analyses where id=?", Long.class, analysisId)).isZero();
    }
}
