package com.recruitai.company.repository;

import com.recruitai.company.entity.CompanyMembership;
import java.util.Optional;
import java.util.UUID;
import java.util.Collection;
import java.util.List;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

public interface CompanyMembershipRepository extends JpaRepository<CompanyMembership, UUID> {
    Optional<CompanyMembership> findByUserId(UUID userId);
    Optional<CompanyMembership> findByCompanyIdAndUserId(UUID companyId, UUID userId);
    Optional<CompanyMembership> findByIdAndCompanyId(UUID id, UUID companyId);
    boolean existsByUserId(UUID userId);
    long countByCompanyId(UUID companyId);
    List<CompanyMembership> findAllByUserIdIn(Collection<UUID> userIds);

    interface CompanyCount { UUID getCompanyId(); long getTotal(); }

    @Query("select m.companyId as companyId, count(m) as total from CompanyMembership m " +
            "where m.companyId in :companyIds group by m.companyId")
    List<CompanyCount> countByCompanyIds(@Param("companyIds") Collection<UUID> companyIds);

    interface MemberRow {
        UUID getMemberId();
        UUID getCompanyId();
        UUID getUserId();
        String getFirstName();
        String getLastName();
        String getEmail();
        String getUserRole();
        boolean getUserEnabled();
        Instant getEmailVerifiedAt();
        long getUserVersion();
        String getMembershipRole();
        boolean getActive();
        long getMembershipVersion();
        Instant getCreatedAt();
    }

    @Query(value = """
            SELECT m.id AS "memberId", m.company_id AS "companyId", u.id AS "userId",
                   u.first_name AS "firstName", u.last_name AS "lastName", u.email AS "email",
                   u.role AS "userRole", u.enabled AS "userEnabled",
                   u.email_verified_at AS "emailVerifiedAt", u.version AS "userVersion",
                   m.membership_role AS "membershipRole", m.active AS "active",
                   m.version AS "membershipVersion", m.created_at AS "createdAt"
              FROM company_memberships m
              JOIN users u ON u.id = m.user_id
             WHERE m.company_id = :companyId
               AND (:q IS NULL OR lower(u.first_name) LIKE :q ESCAPE '\\'
                    OR lower(u.last_name) LIKE :q ESCAPE '\\'
                    OR lower(concat(u.first_name, ' ', u.last_name)) LIKE :q ESCAPE '\\'
                    OR lower(u.email) LIKE :q ESCAPE '\\')
               AND (:active IS NULL OR m.active = :active)
               AND (:role IS NULL OR m.membership_role = :role)
             ORDER BY
               CASE WHEN :sortField = 'createdAt' AND :sortDirection = 'asc' THEN m.created_at END ASC,
               CASE WHEN :sortField = 'createdAt' AND :sortDirection = 'desc' THEN m.created_at END DESC,
               CASE WHEN :sortField = 'lastName' AND :sortDirection = 'asc' THEN lower(u.last_name) END ASC,
               CASE WHEN :sortField = 'lastName' AND :sortDirection = 'desc' THEN lower(u.last_name) END DESC,
               m.id ASC
            """,
            countQuery = """
            SELECT count(*)
              FROM company_memberships m
              JOIN users u ON u.id = m.user_id
             WHERE m.company_id = :companyId
               AND (:q IS NULL OR lower(u.first_name) LIKE :q ESCAPE '\\'
                    OR lower(u.last_name) LIKE :q ESCAPE '\\'
                    OR lower(concat(u.first_name, ' ', u.last_name)) LIKE :q ESCAPE '\\'
                    OR lower(u.email) LIKE :q ESCAPE '\\')
               AND (:active IS NULL OR m.active = :active)
               AND (:role IS NULL OR m.membership_role = :role)
            """, nativeQuery = true)
    Page<MemberRow> findMemberRows(@Param("companyId") UUID companyId,
            @Param("q") String q, @Param("active") Boolean active, @Param("role") String role,
            @Param("sortField") String sortField, @Param("sortDirection") String sortDirection,
            Pageable pageable);

    @Query(value = """
            SELECT count(*) FROM company_memberships m JOIN users u ON u.id = m.user_id
             WHERE m.company_id = :companyId AND m.membership_role = 'COMPANY_ADMIN'
               AND m.active = true AND u.enabled = true
            """, nativeQuery = true)
    long countActiveEnabledAdministrators(@Param("companyId") UUID companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from CompanyMembership m where m.id = :id and m.companyId = :companyId")
    Optional<CompanyMembership> lockByIdAndCompanyId(@Param("id") UUID id,
            @Param("companyId") UUID companyId);
}
