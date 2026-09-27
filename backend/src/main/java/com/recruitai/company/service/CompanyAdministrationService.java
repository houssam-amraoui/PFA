package com.recruitai.company.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.CompanyAdministration;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.company.entity.Company;
import com.recruitai.company.entity.CompanyMembership;
import com.recruitai.company.repository.CompanyMembershipRepository;
import com.recruitai.company.repository.CompanyRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompanyAdministrationService implements CompanyAdministration {
    private final CompanyRepository companies;
    private final CompanyMembershipRepository memberships;
    private final Clock clock;

    public CompanyAdministrationService(CompanyRepository companies,
            CompanyMembershipRepository memberships, Clock clock) {
        this.companies = companies;
        this.memberships = memberships;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Counts counts() {
        EnumMap<VerificationStatus, Long> values = new EnumMap<>(VerificationStatus.class);
        for (VerificationStatus status : VerificationStatus.values()) values.put(status, 0L);
        companies.countByVerificationStatus().forEach(row ->
                values.put(VerificationStatus.valueOf(row.getStatus()), row.getTotal()));
        return new Counts(companies.count(), values);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CompanySummary> search(String q, Set<VerificationStatus> statuses,
            String sort, int page, int size) {
        String search = normalizeSearch(q);
        Specification<Company> specification = (root, query, builder) -> {
            var conditions = new ArrayList<Predicate>();
            if (search != null) {
                String pattern = "%" + escapeLike(search) + "%";
                conditions.add(builder.or(
                        builder.like(builder.lower(root.get("name")), pattern, '\\'),
                        builder.like(builder.lower(root.get("industry")), pattern, '\\')));
            }
            if (statuses != null && !statuses.isEmpty()) {
                conditions.add(root.get("verificationStatus").in(statuses));
            }
            return builder.and(conditions.toArray(Predicate[]::new));
        };
        var result = companies.findAll(specification, PageRequest.of(page, size, parseSort(sort)));
        var ids = result.getContent().stream().map(Company::id).toList();
        Map<UUID, Long> memberCounts = ids.isEmpty() ? Map.of() : memberships.countByCompanyIds(ids).stream()
                .collect(Collectors.toMap(CompanyMembershipRepository.CompanyCount::getCompanyId,
                        CompanyMembershipRepository.CompanyCount::getTotal));
        return new Page<>(result.getContent().stream()
                .map(company -> summary(company, memberCounts.getOrDefault(company.id(), 0L))).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<CompanySummary> findById(UUID companyId) {
        return companies.findById(companyId).map(company ->
                summary(company, memberships.countByCompanyId(companyId)));
    }

    @Override
    @Transactional
    public DecisionResult decideVerification(UUID companyId, UUID actorId,
            VerificationStatus status, String reason, long expectedVersion) {
        if (status != VerificationStatus.VERIFIED && status != VerificationStatus.REJECTED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Verification status must be VERIFIED or REJECTED.");
        }
        String normalizedReason = reason == null ? null : reason.trim();
        if (normalizedReason != null && normalizedReason.length() > 1000) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Verification reason must not exceed 1000 characters.");
        }
        if (status == VerificationStatus.REJECTED
                && (normalizedReason == null || normalizedReason.isEmpty())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "A rejection reason is required.");
        }
        Company company = companies.lockById(companyId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Company was not found."));
        if (company.version() != expectedVersion) {
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT",
                    "The company changed. Refresh before retrying.");
        }
        VerificationStatus previous = company.verificationStatus();
        if (previous == status) {
            return new DecisionResult(summary(company, memberships.countByCompanyId(companyId)),
                    previous, false);
        }
        company.decideVerification(status, normalizedReason, actorId, clock.instant());
        companies.saveAndFlush(company);
        return new DecisionResult(summary(company, memberships.countByCompanyId(companyId)),
                previous, true);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, MembershipSummary> membershipsForUsers(Collection<UUID> userIds) {
        if (userIds.isEmpty()) return Map.of();
        var found = memberships.findAllByUserIdIn(userIds);
        Map<UUID, Company> companyById = companies.findAllById(found.stream()
                        .map(CompanyMembership::companyId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Company::id, Function.identity()));
        Map<UUID, Long> activeAdminCounts = new HashMap<>();
        for (CompanyMembership membership : found) {
            if (membership.membershipRole() == MembershipRole.COMPANY_ADMIN && membership.active()) {
                activeAdminCounts.computeIfAbsent(membership.companyId(),
                        memberships::countActiveEnabledAdministrators);
            }
        }
        return found.stream().collect(Collectors.toUnmodifiableMap(CompanyMembership::userId, membership -> {
            Company company = companyById.get(membership.companyId());
            boolean canDisable = membership.membershipRole() != MembershipRole.COMPANY_ADMIN
                    || !membership.active() || activeAdminCounts.getOrDefault(membership.companyId(), 0L) > 1;
            return new MembershipSummary(membership.id(), membership.companyId(), company.name(),
                    membership.membershipRole(), membership.active(), canDisable);
        }));
    }

    @Override
    @Transactional
    public void assertCanDisableAdministrator(UUID userId) {
        CompanyMembership membership = memberships.findByUserId(userId).orElse(null);
        if (membership == null || membership.membershipRole() != MembershipRole.COMPANY_ADMIN
                || !membership.active()) return;
        companies.lockById(membership.companyId()).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Company was not found."));
        if (memberships.countActiveEnabledAdministrators(membership.companyId()) <= 1) {
            throw new ApiException(HttpStatus.CONFLICT, "LAST_COMPANY_ADMIN",
                    "The last active company administrator cannot be disabled.");
        }
    }

    private static CompanySummary summary(Company company, long memberCount) {
        return new CompanySummary(company.id(), company.name(), company.description(), company.industry(),
                company.website(), company.city(), company.country(), null, company.version(),
                company.verificationStatus(), company.verificationReason(), company.verificationDecidedAt(),
                company.createdAt(), company.updatedAt(), memberCount);
    }

    static String normalizeSearch(String q) {
        if (q == null) return null;
        String value = q.trim();
        if (value.isEmpty() || value.length() > 200) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Search text must contain between 1 and 200 characters.");
        }
        return value.toLowerCase(Locale.ROOT);
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    static Sort parseSort(String raw) {
        String value = raw == null ? "createdAt,desc" : raw;
        String[] parts = value.split(",", -1);
        if (parts.length != 2 || !Set.of("createdAt", "name").contains(parts[0])
                || !Set.of("asc", "desc").contains(parts[1])) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Sort must use createdAt or name with asc or desc direction.");
        }
        Sort.Order primary = new Sort.Order(Sort.Direction.fromString(parts[1]), parts[0]);
        if (!parts[0].equals("createdAt")) primary = primary.ignoreCase();
        return Sort.by(primary, Sort.Order.asc("id"));
    }
}
