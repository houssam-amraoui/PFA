package com.recruitai.candidate;

import java.sql.SQLException;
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

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@org.springframework.context.annotation.Import(com.recruitai.MySqlJdbcTestConfiguration.class)
@Testcontainers
class CandidatePersistenceIT {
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

    @Test
    void databaseEnforcesCandidateOwnershipVocabularyAndCrossFieldConstraints() {
        UUID user = UUID.randomUUID();
        UUID profile = UUID.randomUUID();
        UUID skill = UUID.randomUUID();
        jdbc.update("insert into users(id,first_name,last_name,email,password_hash,role,enabled,security_version,terms_version,terms_accepted_at) values (?,?,?,?,?,'CANDIDATE',true,0,'test',now())",
                user, "Test", "Candidate", "candidate@example.com", "hash");
        jdbc.update("insert into candidate_profiles(id,user_id,profile_visibility) values (?,?,'PRIVATE')", profile, user);
        jdbc.update("insert into skills(id,normalized_name,display_name) values (?,?,?)", skill, "spring boot", "Spring Boot");
        jdbc.update("insert into candidate_skills(candidate_profile_id,skill_id,proficiency_level,years_of_experience,source) values (?,?,?,?,?)",
                profile, skill, "ADVANCED", 2, "MANUAL");

        assertThat(jdbc.queryForObject("select count(*) from candidate_skills where candidate_profile_id=?", Integer.class, profile)).isEqualTo(1);
        assertThatThrownBy(() -> jdbc.update("insert into skills(id,normalized_name,display_name) values (?,?,?)",
                UUID.randomUUID(), "spring boot", "SPRING BOOT")).hasRootCauseInstanceOf(SQLException.class);
        assertThatThrownBy(() -> jdbc.update("update candidate_profiles set city='Casablanca',country=null where id=?", profile))
                .hasRootCauseInstanceOf(SQLException.class);
        assertThatThrownBy(() -> jdbc.update("insert into experiences(id,candidate_profile_id,job_title,company_name,start_date,end_date,current,position) values (?,?,?,?,'2025-02-01','2025-01-01',false,0)",
                UUID.randomUUID(), profile, "Developer", "Example")).hasRootCauseInstanceOf(SQLException.class);
    }
}
