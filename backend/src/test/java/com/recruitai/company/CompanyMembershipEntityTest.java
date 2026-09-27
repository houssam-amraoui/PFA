package com.recruitai.company;

import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.entity.CompanyMembership;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyMembershipEntityTest {
    @Test
    void founderMembershipStartsActiveAndKeepsOwnershipAsIds() {
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        Instant now = Instant.parse("2026-09-24T00:00:00Z");

        CompanyMembership membership = new CompanyMembership(
                userId, companyId, MembershipRole.COMPANY_ADMIN, now);

        assertThat(membership.id()).isNotNull();
        assertThat(membership.userId()).isEqualTo(userId);
        assertThat(membership.companyId()).isEqualTo(companyId);
        assertThat(membership.membershipRole()).isEqualTo(MembershipRole.COMPANY_ADMIN);
        assertThat(membership.active()).isTrue();
        assertThat(membership.version()).isZero();
    }
}
