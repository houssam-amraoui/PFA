package com.recruitai.cv;

import java.sql.SQLException;
import java.util.UUID;
import com.recruitai.cv.repository.CvAnalysisRepository;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@org.springframework.context.annotation.Import(com.recruitai.MySqlJdbcTestConfiguration.class)
@Testcontainers
class CvAnalysisPersistenceIT {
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
    @Autowired CvAnalysisRepository analyses;

    @Test
    void migrationEnforcesAnalysisOwnershipStateAndOneRunningAttempt() {
        UUID profile = profile();
        UUID cv = cv(profile);
        UUID pending = analysis(cv, profile, 1, "PENDING");

        assertThat(jdbc.queryForObject("select status from cv_analyses where id = ?", String.class, pending))
                .isEqualTo("PENDING");
        assertThatThrownBy(() -> analysis(cv, profile, 2, "PENDING"))
                .hasRootCauseInstanceOf(SQLException.class);
        assertThatThrownBy(() -> jdbc.update("""
                insert into cv_analyses(id,cv_document_id,candidate_profile_id,attempt_number,status,
                                        captured_profile_version,created_at,completed_at)
                values (?,?,?,2,'COMPLETED',0,now(),now())
                """, UUID.randomUUID(), cv, profile))
                .hasRootCauseInstanceOf(SQLException.class);
    }

    @Test
    void countsOnlyTheLatestAnalysisStatusForEachActiveCv() {
        UUID profile = profile();
        UUID cv = cv(profile);
        completedAnalysis(cv, profile, 1);
        failedAnalysis(cv, profile, 2);

        assertThat(analyses.countLatestStatus(profile, "COMPLETED")).isZero();
        assertThat(analyses.countLatestStatus(profile, "FAILED")).isOne();
    }

    private UUID analysis(UUID cv, UUID profile, int attempt, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into cv_analyses(id,cv_document_id,candidate_profile_id,attempt_number,status,
                                        captured_profile_version,created_at)
                values (?,?,?,?,?,0,now())
                """, id, cv, profile, attempt, status);
        return id;
    }

    private void completedAnalysis(UUID cv, UUID profile, int attempt) {
        jdbc.update("""
                insert into cv_analyses(id,cv_document_id,candidate_profile_id,attempt_number,status,
                                        captured_profile_version,created_at,completed_at)
                values (?,?,?,?, 'COMPLETED',0,now(),now())
                """, UUID.randomUUID(), cv, profile, attempt);
    }

    private void failedAnalysis(UUID cv, UUID profile, int attempt) {
        jdbc.update("""
                insert into cv_analyses(id,cv_document_id,candidate_profile_id,attempt_number,status,
                                        captured_profile_version,created_at,completed_at,error_code,error_message)
                values (?,?,?,?, 'FAILED',0,now(),now(),'TEST_FAILURE','Synthetic failure')
                """, UUID.randomUUID(), cv, profile, attempt);
    }

    private UUID cv(UUID profile) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into cv_documents(id,candidate_profile_id,original_filename,stored_filename,
                                         storage_key,mime_type,size_bytes)
                values (?,?,? ,?,?, 'application/pdf',10)
                """, id, profile, "resume.pdf", id + ".pdf", id + ".pdf");
        return id;
    }

    private UUID profile() {
        UUID user = UUID.randomUUID();
        jdbc.update("""
                insert into users(id,first_name,last_name,email,password_hash,role,enabled,
                                  security_version,terms_version,terms_accepted_at)
                values (?,?,?,?,?,'CANDIDATE',true,0,'test',now())
                """, user, "AI", "Tester", user + "@example.com", "hash");
        UUID profile = UUID.randomUUID();
        jdbc.update("insert into candidate_profiles(id,user_id) values (?,?)", profile, user);
        return profile;
    }
}
