package com.recruitai.application.repository;

import com.recruitai.application.entity.ApplicationStatusHistory;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationStatusHistoryRepository extends JpaRepository<ApplicationStatusHistory, UUID> {
    Page<ApplicationStatusHistory> findByApplication_Id(UUID applicationId, Pageable pageable);
}
