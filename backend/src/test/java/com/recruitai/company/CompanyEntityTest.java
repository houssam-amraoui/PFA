package com.recruitai.company;

import com.recruitai.company.api.VerificationStatus;
import com.recruitai.company.entity.Company;
import java.time.Instant;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyEntityTest {
    @Test
    void newCompanyStartsPendingWithStableCreationTimestamps() {
        Instant now = Instant.parse("2026-09-24T00:00:00Z");

        Company company = new Company("Atlas Technologies", null, "Technology",
                "https://example.com", "Casablanca", "MA", now);

        assertThat(company.id()).isNotNull();
        assertThat(company.verificationStatus()).isEqualTo(VerificationStatus.PENDING);
        assertThat(company.createdAt()).isEqualTo(now);
        assertThat(company.updatedAt()).isEqualTo(now);
        assertThat(company.version()).isZero();
    }
}
