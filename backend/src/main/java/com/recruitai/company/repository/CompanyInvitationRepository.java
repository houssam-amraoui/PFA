package com.recruitai.company.repository;

import com.recruitai.company.api.InvitationStatus;
import com.recruitai.company.entity.CompanyInvitation;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CompanyInvitationRepository extends JpaRepository<CompanyInvitation, UUID> {
    Optional<CompanyInvitation> findByIdAndCompanyId(UUID id, UUID companyId);

    @Query("""
            select i from CompanyInvitation i
             where i.companyId = :companyId
               and (:q is null or lower(i.email) like :q ESCAPE '!')
               and (:status is null or i.status = :status)
            """)
    Page<CompanyInvitation> findScoped(@Param("companyId") UUID companyId,
            @Param("q") String q, @Param("status") InvitationStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from CompanyInvitation i where i.email = :email and i.status = :status")
    List<CompanyInvitation> lockByEmailAndStatus(@Param("email") String email,
            @Param("status") InvitationStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(value = "select * from company_invitations where token_hash = :hash", nativeQuery = true)
    Optional<CompanyInvitation> lockByTokenHash(@Param("hash") byte[] tokenHash);

    @Query(value = "select * from company_invitations where token_hash = :hash", nativeQuery = true)
    Optional<CompanyInvitation> findByTokenHash(@Param("hash") byte[] tokenHash);

    @Modifying
    @Query("""
            update CompanyInvitation i set i.status = :expired, i.updatedAt = :now
             where i.companyId = :companyId and i.status = :pending and i.expiresAt <= :now
            """)
    int expirePending(@Param("companyId") UUID companyId, @Param("now") Instant now,
            @Param("pending") InvitationStatus pending, @Param("expired") InvitationStatus expired);
}


