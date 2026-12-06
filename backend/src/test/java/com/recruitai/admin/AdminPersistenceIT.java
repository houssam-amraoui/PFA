package com.recruitai.admin;

import com.recruitai.application.api.ApplicationAdministration;
import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.company.api.CompanyAdministration;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.job.api.JobAdministration;
import com.recruitai.job.api.JobStatus;
import com.recruitai.user.api.UserAdministration;
import com.recruitai.user.api.UserRole;
import com.recruitai.admin.dto.AdminDtos.VerificationRequest;
import com.recruitai.admin.dto.AdminDtos.ModerationRequest;
import com.recruitai.admin.service.AdminService;
import com.recruitai.job.api.JobModerationAction;
import java.util.Set;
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
class AdminPersistenceIT {
    @Container
    static final MySQLContainer<?> DATABASE = new MySQLContainer<>(
            DockerImageName.parse("mysql:8.4"));

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("recruitai.auth.signing-secret", () -> "integration-test-secret-32-bytes-long");
    }

    @Autowired JdbcTemplate jdbc;
    @Autowired UserAdministration users;
    @Autowired CompanyAdministration companies;
    @Autowired JobAdministration jobs;
    @Autowired ApplicationAdministration applications;
    @Autowired AdminService admin;

    @Test
    void adminSearchesAndCountsUseDatabaseFiltersAndEnumGroups() {
        UUID adminId = user("admin-search@example.test", "Ada", "Admin", "PLATFORM_ADMIN", true);
        UUID candidateId = user("candidate-search@example.test", "Grace", "Hopper", "CANDIDATE", false);
        UUID companyId = UUID.randomUUID();
        jdbc.update("insert into companies(id,name,industry,verification_status) values (?,?,?,'PENDING')",
                companyId, "Atlas Systems", "Software");
        jdbc.update("insert into company_memberships(id,user_id,company_id,membership_role) values (?,?,?,'COMPANY_ADMIN')",
                UUID.randomUUID(), adminId, companyId);
        UUID jobId = UUID.randomUUID();
        jdbc.update("insert into jobs(id,company_id,created_by_user_id,title,status) values (?,?,?,?,'DRAFT')",
                jobId, companyId, adminId, "Backend Engineer");
        UUID profileId = UUID.randomUUID();
        jdbc.update("insert into candidate_profiles(id,user_id) values (?,?)", profileId, candidateId);
        UUID cvId = UUID.randomUUID();
        jdbc.update("""
                insert into cv_documents(id,candidate_profile_id,original_filename,stored_filename,
                    storage_key,mime_type,size_bytes,uploaded_at)
                values (?,?,?,?,?,'application/pdf',1,now())
                """, cvId, profileId, "cv.pdf", cvId + ".pdf", "test/" + cvId);
        jdbc.update("""
                insert into job_applications(id,candidate_profile_id,job_id,cv_document_id,
                    current_status,submitted_at,updated_at)
                values (?,?,?,?,'SUBMITTED',now(),now())
                """, UUID.randomUUID(), profileId, jobId, cvId);

        var userPage = users.search("hopper", Set.of(UserRole.CANDIDATE), false,
                "email,asc", 0, 20);
        var companyPage = companies.search("software", Set.of(VerificationStatus.PENDING),
                "name,asc", 0, 20);

        assertThat(userPage.items()).singleElement().extracting(UserAdministration.UserSummary::id)
                .isEqualTo(candidateId);
        assertThat(users.search(null, Set.of(), null, null, 0, 20).totalElements()).isEqualTo(2);
        assertThat(companyPage.items()).singleElement().satisfies(company -> {
            assertThat(company.id()).isEqualTo(companyId);
            assertThat(company.memberCount()).isEqualTo(1);
        });
        assertThat(companies.search(null, Set.of(), null, 0, 20).totalElements()).isEqualTo(1);
        assertThat(jobs.counts().byStatus()).containsEntry(JobStatus.DRAFT, 1L);
        assertThat(applications.counts().byStatus()).containsEntry(ApplicationStatus.SUBMITTED, 1L);

        var verified = admin.decideCompany(companyId, adminId,
                new VerificationRequest(VerificationStatus.VERIFIED, null, 0));
        var moderatedJobs = admin.jobs("atlas", Set.of(JobStatus.DRAFT), companyId,
                Set.of(VerificationStatus.VERIFIED), "title,asc", 0, 20);
        var archived = admin.moderateJob(jobId, adminId, JobModerationAction.ARCHIVE,
                new ModerationRequest("policy violation", 0));

        assertThat(verified.verificationStatus()).isEqualTo(VerificationStatus.VERIFIED);
        assertThat(moderatedJobs.items()).singleElement().satisfies(job -> {
            assertThat(job.id()).isEqualTo(jobId);
            assertThat(job.companyVerification()).isEqualTo(VerificationStatus.VERIFIED);
            assertThat(job.eligibility().canApply()).isFalse();
        });
        assertThat(archived.status()).isEqualTo(JobStatus.ARCHIVED);
        assertThat(archived.moderation().lastAction()).isEqualTo("ARCHIVE");
        assertThat(jdbc.queryForObject("select count(*) from audit_records where actor_user_id = ?",
                Long.class, adminId)).isEqualTo(2L);
        assertThat(jdbc.queryForObject("select moderation_reason from jobs where id = ?",
                String.class, jobId)).isEqualTo("policy violation");
    }

    private UUID user(String email, String firstName, String lastName, String role, boolean enabled) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into users(id,first_name,last_name,email,password_hash,role,enabled,
                    security_version,terms_version,terms_accepted_at)
                values (?,?,?,?,?,?,?,0,'test',now())
                """, id, firstName, lastName, email, "hash", role, enabled);
        return id;
    }
}
