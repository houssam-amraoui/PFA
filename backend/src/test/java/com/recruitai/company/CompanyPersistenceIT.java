package com.recruitai.company;

import java.sql.SQLException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.domain.PageRequest;
import com.recruitai.company.repository.CompanyMembershipRepository;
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
class CompanyPersistenceIT {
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
    @Autowired CompanyMembershipRepository memberships;

    @Test
    void databaseEnforcesCompanyAndSingleMembershipRules() {
        UUID founder = user("founder@example.com", "COMPANY_ADMIN");
        UUID recruiter = user("recruiter@example.com", "RECRUITER");
        UUID firstCompany = UUID.randomUUID();
        UUID secondCompany = UUID.randomUUID();
        jdbc.update("insert into companies(id,name,city,country) values (?,?,?,?)",
                firstCompany, "Atlas", "Casablanca", "MA");
        jdbc.update("insert into companies(id,name) values (?,?)", secondCompany, "Northstar");
        jdbc.update("insert into company_memberships(id,user_id,company_id,membership_role) values (?,?,?,'COMPANY_ADMIN')",
                UUID.randomUUID(), founder, firstCompany);
        jdbc.update("insert into company_memberships(id,user_id,company_id,membership_role,active) values (?,?,?,'RECRUITER',false)",
                UUID.randomUUID(), recruiter, firstCompany);

        assertThat(jdbc.queryForObject("select verification_status from companies where id=?",
                String.class, firstCompany)).isEqualTo("PENDING");
        assertThatThrownBy(() -> jdbc.update(
                "insert into company_memberships(id,user_id,company_id,membership_role) values (?,?,?,'RECRUITER')",
                UUID.randomUUID(), recruiter, secondCompany)).hasRootCauseInstanceOf(SQLException.class);
        assertThatThrownBy(() -> jdbc.update(
                "insert into companies(id,name,verification_status) values (?,?,'REJECTED')",
                UUID.randomUUID(), "Rejected without reason")).hasRootCauseInstanceOf(SQLException.class);
        assertThatThrownBy(() -> jdbc.update(
                "insert into companies(id,name,city) values (?,?,?)",
                UUID.randomUUID(), "Missing country", "Rabat")).hasRootCauseInstanceOf(SQLException.class);
    }

    @Test
    void memberPaginationAndInvitationConstraintsWorkOnMySql() {
        UUID founder = user("listing-founder@example.com", "COMPANY_ADMIN");
        UUID recruiter = user("listing-recruiter@example.com", "RECRUITER");
        UUID company = UUID.randomUUID();
        jdbc.update("insert into companies(id,name) values (?,?)", company, "Paged Company");
        jdbc.update("insert into company_memberships(id,user_id,company_id,membership_role) values (?,?,?,'COMPANY_ADMIN')",
                UUID.randomUUID(), founder, company);
        jdbc.update("insert into company_memberships(id,user_id,company_id,membership_role) values (?,?,?,'RECRUITER')",
                UUID.randomUUID(), recruiter, company);

        var page = memberships.findMemberRows(company, "%recruiter%", true, "RECRUITER",
                "lastName", "asc", PageRequest.of(0, 20));
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).singleElement().satisfies(row -> {
            assertThat(row.getEmail()).isEqualTo("listing-recruiter@example.com");
            assertThat(row.getMembershipRole()).isEqualTo("RECRUITER");
        });

        byte[] tokenHash = new byte[32];
        java.util.Arrays.fill(tokenHash, (byte) 7);
        jdbc.update("""
                insert into company_invitations(id,company_id,email,token_hash,invited_by,expires_at)
                values (?,?,?,?,?,now() + interval 1 day)
                """, UUID.randomUUID(), company, "invite@example.com", tokenHash, founder);
        assertThatThrownBy(() -> jdbc.update("""
                insert into company_invitations(id,company_id,email,token_hash,invited_by,expires_at)
                values (?,?,?,?,?,now() + interval 1 day)
                """, UUID.randomUUID(), company, "invite@example.com", new byte[32], founder))
                .hasRootCauseInstanceOf(SQLException.class);
    }

    private UUID user(String email, String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into users(id,first_name,last_name,email,password_hash,role,enabled,security_version,terms_version,terms_accepted_at) values (?,?,?,?,?,?,true,0,'test',now())",
                id, "Test", "User", email, "hash", role);
        return id;
    }
}
