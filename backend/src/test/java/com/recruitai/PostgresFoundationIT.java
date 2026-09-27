package com.recruitai;

import com.recruitai.common.config.VectorProperties;
import java.sql.Connection;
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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers // Deliberately fail, rather than silently skip, when explicitly requested without Docker.
class PostgresFoundationIT {
    @Container
    static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:0.8.2-pg17").asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("recruitai.vector.dimensions", () -> 3);
        registry.add("recruitai.auth.signing-secret", () -> "integration-test-secret-32-bytes-long");
    }

    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbc;
    @Autowired Flyway flyway;
    @Autowired MockMvc mvc;
    @Autowired VectorProperties vectors;

    @Test
    void migratesEmptyPostgresAndValidatesIdentityAndAuthTables() {
        flyway.validate();
        assertThat(flyway.info().applied()).hasSizeGreaterThanOrEqualTo(7);
        assertThat(jdbc.queryForObject("select count(*) from pg_extension where extname='vector'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForList("select tablename from pg_tables where schemaname='public'", String.class))
                .contains("flyway_schema_history", "users", "auth_sessions", "refresh_tokens", "account_tokens",
                        "candidate_profiles", "skills", "candidate_skills", "languages", "candidate_languages",
                        "experiences", "education", "certifications", "candidate_preferred_titles",
                        "candidate_preferred_locations", "candidate_preferred_work_modes",
                        "candidate_preferred_contract_types", "jobs", "job_skills", "job_languages");
        assertThat(vectors.dimensions()).isEqualTo(3);
    }

    @Test
    void pgvectorSupportsConfigurableDimensionsAndExactCosine() throws Exception {
        try (Connection connection = dataSource.getConnection(); var statement = connection.createStatement()) {
            statement.execute("CREATE TEMP TABLE foundation_vectors (dimensions int NOT NULL CHECK(dimensions>0), "
                    + "embedding vector NOT NULL CHECK(vector_dims(embedding)=dimensions) CHECK(vector_norm(embedding)>0))");
            try {
                statement.execute("INSERT INTO foundation_vectors VALUES (3,'[1,0,0]'),(2,'[0,1]')");
                try (var result = statement.executeQuery("SELECT 1-(embedding <=> '[1,0,0]'::vector) FROM foundation_vectors WHERE dimensions=3")) {
                    assertThat(result.next()).isTrue();
                    assertThat(result.getDouble(1)).isCloseTo(1.0, within(0.000001));
                }
                assertThatThrownBy(() -> statement.execute("INSERT INTO foundation_vectors VALUES (2,'[1,0,0]')"))
                        .isInstanceOf(java.sql.SQLException.class);
                assertThatThrownBy(() -> statement.execute("INSERT INTO foundation_vectors VALUES (3,'[0,0,0]')"))
                        .isInstanceOf(java.sql.SQLException.class);
            } finally {
                statement.execute("DROP TABLE foundation_vectors");
            }
        }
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
