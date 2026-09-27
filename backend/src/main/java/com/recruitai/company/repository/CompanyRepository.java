package com.recruitai.company.repository;

import com.recruitai.company.entity.Company;
import java.util.UUID;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CompanyRepository extends JpaRepository<Company, UUID>, JpaSpecificationExecutor<Company> {
    interface VerificationCount { String getStatus(); long getTotal(); }

    @Query(value = "select verification_status as status, count(*) as total from companies group by verification_status",
            nativeQuery = true)
    java.util.List<VerificationCount> countByVerificationStatus();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Company c where c.id = :id")
    Optional<Company> lockById(@Param("id") UUID id);
}
