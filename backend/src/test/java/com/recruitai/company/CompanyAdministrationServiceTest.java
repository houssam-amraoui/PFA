package com.recruitai.company;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.entity.Company;
import com.recruitai.company.entity.CompanyMembership;
import com.recruitai.company.repository.CompanyMembershipRepository;
import com.recruitai.company.repository.CompanyRepository;
import com.recruitai.company.service.CompanyAdministrationService;
import java.time.Instant;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import com.recruitai.company.api.VerificationStatus;

@ExtendWith(MockitoExtension.class)
class CompanyAdministrationServiceTest {
    @Mock CompanyRepository companies;
    @Mock CompanyMembershipRepository memberships;

    @Test
    void locksCompanyAndRejectsLastActiveEnabledAdministrator() {
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        Instant now = Instant.parse("2026-09-26T10:00:00Z");
        CompanyMembership membership = new CompanyMembership(userId, companyId,
                MembershipRole.COMPANY_ADMIN, now);
        Company company = new Company("Atlas", null, null, null, null, null, now);
        when(memberships.findByUserId(userId)).thenReturn(Optional.of(membership));
        when(companies.lockById(companyId)).thenReturn(Optional.of(company));
        when(memberships.countActiveEnabledAdministrators(companyId)).thenReturn(1L);
        var service = new CompanyAdministrationService(companies, memberships,
                Clock.fixed(now, ZoneOffset.UTC));

        assertThatThrownBy(() -> service.assertCanDisableAdministrator(userId))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("LAST_COMPANY_ADMIN"));
    }

    @Test
    void decidesVerificationUnderCompanyLockAndReturnsPreviousState() {
        UUID actorId = UUID.randomUUID();
        Instant now = Instant.parse("2026-09-26T10:00:00Z");
        Company company = new Company("Atlas", null, null, null, null, null, now);
        when(companies.lockById(company.id())).thenReturn(Optional.of(company));
        when(memberships.countByCompanyId(company.id())).thenReturn(2L);
        var service = new CompanyAdministrationService(companies, memberships,
                Clock.fixed(now.plusSeconds(60), ZoneOffset.UTC));

        var result = service.decideVerification(company.id(), actorId,
                VerificationStatus.REJECTED, "missing documents", 0);

        assertThat(result.previousStatus()).isEqualTo(VerificationStatus.PENDING);
        assertThat(result.changed()).isTrue();
        assertThat(result.company().verificationStatus()).isEqualTo(VerificationStatus.REJECTED);
        assertThat(result.company().verificationReason()).isEqualTo("missing documents");
        verify(companies).saveAndFlush(company);
    }
}
