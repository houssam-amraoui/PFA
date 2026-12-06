package com.recruitai.interview;

import com.recruitai.interview.repository.InterviewRepository;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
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
class InterviewPersistenceIT {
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
    @Autowired InterviewRepository interviews;

    @Test
    void migrationEnforcesResponseCoherenceAndRetainsParentApplication() {
        UUID candidate = user("interview-constraint-candidate@example.com", "CANDIDATE");
        UUID recruiter = user("interview-constraint-recruiter@example.com", "RECRUITER");
        UUID profile = profile(candidate);
        UUID application = application(profile, job(company(), recruiter), cv(profile, "interview-constraint"));
        UUID interview = interview(application, recruiter, Instant.parse("2026-10-10T09:00:00Z"));

        assertThat(jdbc.queryForObject("select candidate_response from interviews where id=?",
                String.class, interview)).isEqualTo("PENDING");
        assertThatThrownBy(() -> jdbc.update("""
                update interviews set candidate_response='ACCEPTED' where id=?
                """, interview)).hasRootCauseInstanceOf(SQLException.class);
        assertThatThrownBy(() -> jdbc.update("delete from job_applications where id=?", application))
                .hasRootCauseInstanceOf(SQLException.class);
    }

    @Test
    void repositoryScopesAndFiltersBeforePagination() {
        UUID candidate = user("interview-scope-candidate@example.com", "CANDIDATE");
        UUID recruiter = user("interview-scope-recruiter@example.com", "RECRUITER");
        UUID profile = profile(candidate);
        UUID company = company();
        UUID job = job(company, recruiter);
        UUID application = application(profile, job, cv(profile, "interview-scope"));
        UUID accepted = interview(application, recruiter, Instant.parse("2026-10-10T09:00:00Z"));
        jdbc.update("""
                update interviews set candidate_response='ACCEPTED', responded_at=now(),
                    response_request_version=0, version=1 where id=?
                """, accepted);

        UUID otherCandidate = user("interview-other-candidate@example.com", "CANDIDATE");
        UUID otherRecruiter = user("interview-other-recruiter@example.com", "RECRUITER");
        UUID otherProfile = profile(otherCandidate);
        UUID otherApplication = application(otherProfile, job(company(), otherRecruiter),
                cv(otherProfile, "interview-other"));
        interview(otherApplication, otherRecruiter, Instant.parse("2026-10-11T09:00:00Z"));

        var candidatePage = interviews.findCandidateIds(profile, null, null, false, Set.of("ACCEPTED"),
                Instant.parse("2026-10-01T00:00:00Z"), Instant.parse("2026-11-01T00:00:00Z"),
                "scheduledAt", "asc", PageRequest.of(0, 20));
        var companyPage = interviews.findCompanyIds(company, null, job, true,
                Set.of("__NO_RESPONSE_FILTER__"), null, null,
                "scheduledAt", "asc", PageRequest.of(0, 20));

        assertThat(candidatePage.getContent()).containsExactly(accepted.toString());
        assertThat(candidatePage.getTotalElements()).isEqualTo(1);
        assertThat(companyPage.getContent()).containsExactly(accepted.toString());
        assertThat(companyPage.getTotalElements()).isEqualTo(1);
    }

    private UUID interview(UUID application, UUID recruiter, Instant scheduledAt) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into interviews(id,application_id,scheduled_by_user_id,scheduled_at,time_zone,mode,
                                       location_or_url,created_at,updated_at)
                values (?,?,?,?,'UTC','VIDEO','https://meet.example.com/test',now(),now())
                """, id, application, recruiter, Timestamp.from(scheduledAt));
        return id;
    }

    private UUID application(UUID profile, UUID job, UUID cv) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into job_applications(id,candidate_profile_id,job_id,cv_document_id,current_status,
                                             submitted_at,updated_at)
                values (?,?,?,?,'INTERVIEW',now(),now())
                """, id, profile, job, cv);
        return id;
    }

    private UUID cv(UUID profile, String key) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into cv_documents(id,candidate_profile_id,original_filename,stored_filename,
                                         storage_key,mime_type,size_bytes)
                values (?,?,?,?,?,'application/pdf',10)
                """, id, profile, "resume.pdf", key + ".pdf", key);
        return id;
    }

    private UUID job(UUID company, UUID recruiter) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into jobs(id,company_id,created_by_user_id,title) values (?,?,?,?)",
                id, company, recruiter, "Interview Job");
        return id;
    }

    private UUID company() {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into companies(id,name,verification_status) values (?,?,'VERIFIED')",
                id, "Interview Company " + id);
        return id;
    }

    private UUID profile(UUID user) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into candidate_profiles(id,user_id) values (?,?)", id, user);
        return id;
    }

    private UUID user(String email, String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into users(id,first_name,last_name,email,password_hash,role,enabled,
                                  security_version,terms_version,terms_accepted_at)
                values (?,?,?,?,?,?,true,0,'test',now())
                """, id, "Interview", "Tester", email, "hash", role);
        return id;
    }
}
