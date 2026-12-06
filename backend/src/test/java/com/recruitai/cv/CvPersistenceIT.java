package com.recruitai.cv;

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

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@org.springframework.context.annotation.Import(com.recruitai.MySqlJdbcTestConfiguration.class)
@Testcontainers
class CvPersistenceIT {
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

    @Test
    void migrationEnforcesOnePrimaryCvAndSafeMetadataConstraints() {
        UUID user = user();
        UUID profile = UUID.randomUUID();
        jdbc.update("insert into candidate_profiles(id,user_id) values (?,?)", profile, user);
        insert(profile, true, "one.pdf", "one-key");

        assertThatThrownBy(() -> insert(profile, true, "two.pdf", "two-key"))
                .hasRootCauseInstanceOf(SQLException.class);
        assertThatThrownBy(() -> jdbc.update("""
                insert into cv_documents(id,candidate_profile_id,original_filename,stored_filename,
                                         storage_key,mime_type,size_bytes)
                values (?,?,?,?,?,'application/pdf',0)
                """, UUID.randomUUID(), profile, "empty.pdf", "empty.pdf", "empty-key"))
                .hasRootCauseInstanceOf(SQLException.class);
    }

    private void insert(UUID profile, boolean primary, String stored, String key) {
        jdbc.update("""
                insert into cv_documents(id,candidate_profile_id,original_filename,stored_filename,
                                         storage_key,mime_type,size_bytes,primary_cv)
                values (?,?,?,?,?,'application/pdf',10,?)
                """, UUID.randomUUID(), profile, "resume.pdf", stored, key, primary);
    }

    private UUID user() {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into users(id,first_name,last_name,email,password_hash,role,enabled,
                                  security_version,terms_version,terms_accepted_at)
                values (?,?,?,?,?,'CANDIDATE',true,0,'test',now())
                """, id, "CV", "Tester", id + "@example.com", "hash");
        return id;
    }
}
