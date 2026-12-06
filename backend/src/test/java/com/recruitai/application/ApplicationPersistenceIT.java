package com.recruitai.application;

import com.recruitai.application.repository.JobApplicationRepository;
import com.recruitai.application.entity.RecruiterNote;
import com.recruitai.application.repository.RecruiterNoteRepository;
import java.time.Instant;
import java.sql.SQLException;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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
class ApplicationPersistenceIT {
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
    @Autowired JobApplicationRepository applicationRepository;
    @Autowired RecruiterNoteRepository noteRepository;

    @Test
    void migrationProtectsOwnedCvAndDuplicateBlockingApplications() {
        UUID candidate = user("application-candidate@example.com", "CANDIDATE");
        UUID otherCandidate = user("other-application-candidate@example.com", "CANDIDATE");
        UUID recruiter = user("application-recruiter@example.com", "RECRUITER");
        UUID profile = profile(candidate);
        UUID otherProfile = profile(otherCandidate);
        UUID company = company();
        UUID job = job(company, recruiter);
        UUID cv = cv(profile, "candidate-cv");
        UUID otherCv = cv(otherProfile, "other-cv");

        UUID first = application(profile, job, cv, "SUBMITTED");
        assertThatThrownBy(() -> application(profile, job, cv, "UNDER_REVIEW"))
                .hasRootCauseInstanceOf(SQLException.class);
        assertThatThrownBy(() -> application(profile, job, otherCv, "SUBMITTED"))
                .hasRootCauseInstanceOf(SQLException.class);

        jdbc.update("update job_applications set current_status='REJECTED' where id=?", first);
        UUID replacement = application(profile, job, cv, "SUBMITTED");
        assertThat(replacement).isNotNull();
    }

    @Test
    void migrationRequiresValidInitialHistoryShape() {
        UUID candidate = user("application-history@example.com", "CANDIDATE");
        UUID recruiter = user("application-history-recruiter@example.com", "RECRUITER");
        UUID profile = profile(candidate);
        UUID job = job(company(), recruiter);
        UUID application = application(profile, job, cv(profile, "history-cv"), "SUBMITTED");

        jdbc.update("""
                insert into application_status_history(id,application_id,from_status,to_status,changed_by_user_id,changed_at)
                values (?,?,null,'SUBMITTED',?,now())
                """, UUID.randomUUID(), application, candidate);
        assertThat(jdbc.queryForObject("select count(*) from application_status_history where application_id=?",
                Long.class, application)).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update("""
                insert into application_status_history(id,application_id,from_status,to_status,changed_by_user_id,changed_at)
                values (?,?,null,'UNDER_REVIEW',?,now())
                """, UUID.randomUUID(), application, candidate)).hasRootCauseInstanceOf(SQLException.class);
    }

    @Test
    void recruiterNotesRequireBoundedNonblankContentAndRetainApplication() {
        UUID candidate = user("application-note@example.com", "CANDIDATE");
        UUID recruiter = user("application-note-recruiter@example.com", "RECRUITER");
        UUID profile = profile(candidate);
        UUID application = application(profile, job(company(), recruiter), cv(profile, "note-cv"), "SUBMITTED");
        UUID note = UUID.randomUUID();

        jdbc.update("""
                insert into recruiter_notes(id,application_id,author_user_id,content,created_at,updated_at)
                values (?,?,?,'Strong experience',now(),now())
                """, note, application, recruiter);

        assertThat(jdbc.queryForObject("select content from recruiter_notes where id=?", String.class, note))
                .isEqualTo("Strong experience");
        assertThatThrownBy(() -> jdbc.update("""
                insert into recruiter_notes(id,application_id,author_user_id,content,created_at,updated_at)
                values (?,?,?,'   ',now(),now())
                """, UUID.randomUUID(), application, recruiter)).hasRootCauseInstanceOf(SQLException.class);
        assertThatThrownBy(() -> jdbc.update("delete from job_applications where id=?", application))
                .hasRootCauseInstanceOf(SQLException.class);
    }

    @Test
    void recruiterNoteRepositoryScopesToParentAndUsesOptimisticVersion() {
        UUID candidate = user("application-note-repository@example.com", "CANDIDATE");
        UUID recruiter = user("application-note-repository-recruiter@example.com", "RECRUITER");
        UUID profile = profile(candidate);
        UUID applicationId = application(profile, job(company(), recruiter), cv(profile, "note-repository-cv"),
                "SUBMITTED");
        var application = applicationRepository.findById(applicationId).orElseThrow();
        Instant createdAt = Instant.parse("2026-09-26T08:00:00Z");
        RecruiterNote note = noteRepository.saveAndFlush(
                new RecruiterNote(application, recruiter, "Initial note", createdAt));

        note.updateContent("Updated note", createdAt.plusSeconds(30));
        RecruiterNote updated = noteRepository.saveAndFlush(note);
        var page = noteRepository.findByApplication_Id(applicationId,
                PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt")));

        assertThat(updated.version()).isEqualTo(1);
        assertThat(page.getContent()).extracting(RecruiterNote::content).containsExactly("Updated note");
        assertThat(noteRepository.findByIdAndApplication_Id(note.id(), UUID.randomUUID())).isEmpty();
    }

    @Test
    void companyPipelineScopesBeforeFilteringAndPagination() {
        UUID candidate = user("pipeline-candidate@example.com", "CANDIDATE");
        UUID recruiter = user("pipeline-recruiter@example.com", "RECRUITER");
        UUID profile = profile(candidate);
        UUID company = company();
        UUID job = job(company, recruiter);
        UUID application = application(profile, job, cv(profile, "pipeline-cv"), "UNDER_REVIEW");
        UUID otherCompany = company();
        UUID otherJob = job(otherCompany, recruiter);
        application(profile, otherJob, cv(profile, "other-pipeline-cv"), "REJECTED");

        var page = applicationRepository.findCompanyIds(company, false, Set.of("UNDER_REVIEW"),
                null, "%application tester%", "submittedAt", "desc", PageRequest.of(0, 20));
        var foreignJob = applicationRepository.findCompanyIds(company, true, Set.of("__NO_STATUS_FILTER__"),
                otherJob, null, "submittedAt", "desc", PageRequest.of(0, 20));

        assertThat(page.getContent()).containsExactly(application.toString());
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(foreignJob.getContent()).isEmpty();
        assertThat(foreignJob.getTotalElements()).isZero();
    }

    private UUID application(UUID profile, UUID job, UUID cv, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into job_applications(id,candidate_profile_id,job_id,cv_document_id,current_status,
                                             submitted_at,updated_at)
                values (?,?,?,?,?,now(),now())
                """, id, profile, job, cv, status);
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
                id, company, recruiter, "Application Job");
        return id;
    }

    private UUID company() {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into companies(id,name,verification_status) values (?,?,'VERIFIED')", id, "Atlas " + id);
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
                """, id, "Application", "Tester", email, "hash", role);
        return id;
    }
}
