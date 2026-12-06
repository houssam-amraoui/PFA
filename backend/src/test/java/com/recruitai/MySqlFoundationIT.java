package com.recruitai;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers // Deliberately fail, rather than silently skip, when explicitly requested without Docker.
class MySqlFoundationIT {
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

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;
    @Autowired Flyway flyway;
    @Autowired MockMvc mvc;

    @Test
    void migratesEmptyMySqlAndValidatesIdentityAndAuthTables() {
        flyway.validate();
        assertThat(flyway.info().applied()).hasSizeGreaterThanOrEqualTo(1);
        assertThat(jdbc.queryForList("select table_name from information_schema.tables where table_schema=database()", String.class))
                .contains("flyway_schema_history", "users", "auth_sessions", "refresh_tokens", "account_tokens",
                        "candidate_profiles", "skills", "candidate_skills", "languages", "candidate_languages",
                        "experiences", "education", "certifications", "candidate_preferred_titles",
                        "candidate_preferred_locations", "candidate_preferred_work_modes",
                        "candidate_preferred_contract_types", "jobs", "job_skills", "job_languages");
        assertThat(jdbc.queryForList("select table_name from information_schema.tables where table_schema=database()", String.class))
                .doesNotContain("candidate_embeddings", "job_embeddings");
    }

    @Test
    void healthAndPublicJobDiscoveryArePublicButManagedRoutesAreNot() throws Exception {
        mvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
        mvc.perform(get("/api/v1/jobs")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/companies/00000000-0000-0000-0000-000000000001/jobs"))
                .andExpect(status().isUnauthorized());
    }
}

