package com.recruitai.job;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.LanguageLevel;
import com.recruitai.candidate.api.WorkMode;
import com.recruitai.job.dto.JobDtos.CreateJobRequest;
import com.recruitai.job.dto.JobDtos.JobLanguageInput;
import com.recruitai.job.dto.JobDtos.JobSkillInput;
import com.recruitai.job.repository.JobRepository;
import com.recruitai.job.service.JobService;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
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
class JobPersistenceIT {
    private static final String EMPTY = "__NO_FILTER_VALUE__";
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
    @Autowired JobRepository jobs;
    @Autowired JobService service;

    @Test
    void migrationEnforcesPublishedFieldsAndRequirementConstraints() {
        UUID recruiter = user("job-constraints@example.com", "RECRUITER");
        UUID company = company("Constraint Company", "VERIFIED");
        UUID invalidJob = UUID.randomUUID();

        assertThatThrownBy(() -> jdbc.update("""
                insert into jobs(id,company_id,created_by_user_id,title,status,application_deadline,published_at)
                values (?,?,?,?,'PUBLISHED',now() + interval 1 day,now())
                """, invalidJob, company, recruiter, "Missing fields"))
                .hasRootCauseInstanceOf(SQLException.class);

        UUID job = UUID.randomUUID();
        UUID skill = UUID.randomUUID();
        jdbc.update("insert into jobs(id,company_id,created_by_user_id,title) values (?,?,?,?)",
                job, company, recruiter, "Draft");
        jdbc.update("insert into skills(id,normalized_name,display_name) values (?,?,?)",
                skill, "java-job-constraints", "Java Constraints");
        assertThatThrownBy(() -> jdbc.update(
                "insert into job_skills(job_id,skill_id,required,weight) values (?,?,true,0)",
                job, skill)).hasRootCauseInstanceOf(SQLException.class);
    }

    @Test
    void publicAndCompanyQueriesApplyEligibilityFiltersBeforePagination() {
        UUID recruiter = user("job-query@example.com", "RECRUITER");
        UUID verified = company("Visible Company", "VERIFIED");
        UUID pending = company("Hidden Company", "PENDING");
        UUID visibleJob = publishedJob(verified, recruiter, "Visible Backend", "HYBRID", "FULL_TIME");
        publishedJob(pending, recruiter, "Hidden Backend", "HYBRID", "FULL_TIME");
        UUID skill = UUID.randomUUID();
        jdbc.update("insert into skills(id,normalized_name,display_name) values (?,?,?)",
                skill, "java-query", "Java Query");
        jdbc.update("insert into job_skills(job_id,skill_id,required,weight) values (?,?,true,1)",
                visibleJob, skill);
        UUID draft = UUID.randomUUID();
        jdbc.update("insert into jobs(id,company_id,created_by_user_id,title) values (?,?,?,?)",
                draft, verified, recruiter, "Unfinished Draft");

        var publicPage = jobs.findPublicIds(Instant.now(), "%backend%", false, Set.of("HYBRID"),
                true, Set.of(EMPTY), null, null, null, null, null,
                true, Set.of(EMPTY), false, Set.of("java-query"), "publishedAt", "desc",
                PageRequest.of(0, 20));
        assertThat(publicPage.getContent()).containsExactly(visibleJob.toString());
        assertThat(publicPage.getTotalElements()).isEqualTo(1);

        var companyPage = jobs.findCompanyIds(verified, null, true, Set.of(EMPTY),
                true, Set.of(EMPTY), true, Set.of(EMPTY), "createdAt", "desc",
                PageRequest.of(0, 20));
        assertThat(companyPage.getContent()).containsExactlyInAnyOrder(visibleJob.toString(), draft.toString());
        assertThat(companyPage.getTotalElements()).isEqualTo(2);
    }

    @Test
    void servicePersistsRequirementsAndPublishesCompleteDraft() {
        UUID recruiter = user("job-service-persistence@example.com", "RECRUITER");
        UUID company = company("Service Company", "VERIFIED");
        jdbc.update("""
                insert into company_memberships(id,user_id,company_id,membership_role)
                values (?,?,?,'RECRUITER')
                """, UUID.randomUUID(), recruiter, company);
        Instant deadline = Instant.now().plusSeconds(86_400);
        var request = new CreateJobRequest("Java Platform Engineer", "Build platform services",
                "Casablanca", "MA", WorkMode.HYBRID, ContractType.FULL_TIME,
                new BigDecimal("2.00"), null, deadline,
                List.of(new JobSkillInput("Java Persistence", true, BigDecimal.ONE)),
                List.of(new JobLanguageInput("English Persistence", LanguageLevel.INTERMEDIATE, true)));

        var draft = service.create(recruiter, "RECRUITER", request);
        var published = service.publish(draft.id(), recruiter, "RECRUITER", draft.version());

        assertThat(published.status()).isEqualTo(com.recruitai.job.api.JobStatus.PUBLISHED);
        assertThat(published.skills()).singleElement().satisfies(skill -> {
            assertThat(skill.name()).isEqualTo("Java Persistence");
            assertThat(skill.required()).isTrue();
        });
        assertThat(published.languages()).singleElement()
                .extracting(com.recruitai.job.dto.JobDtos.JobLanguageView::minimumLevel)
                .isEqualTo(LanguageLevel.INTERMEDIATE);
        assertThat(jdbc.queryForObject("select count(*) from job_skills where job_id=?",
                Long.class, draft.id())).isEqualTo(1);
    }

    private UUID publishedJob(UUID company, UUID recruiter, String title,
            String workMode, String contractType) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into jobs(id,company_id,created_by_user_id,title,description,city,country,
                                 work_mode,contract_type,status,application_deadline,published_at)
                values (?,?,?,?,?,?,?,?,?,'PUBLISHED',now() + interval 10 day,now())
                """, id, company, recruiter, title, "A complete opportunity", "Casablanca", "MA",
                workMode, contractType);
        return id;
    }

    private UUID company(String name, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into companies(id,name,verification_status) values (?,?,?)", id, name, status);
        return id;
    }

    private UUID user(String email, String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into users(id,first_name,last_name,email,password_hash,role,enabled,
                                  security_version,terms_version,terms_accepted_at)
                values (?,?,?,?,?,?,true,0,'test',now())
                """, id, "Job", "Tester", email, "hash", role);
        return id;
    }
}
