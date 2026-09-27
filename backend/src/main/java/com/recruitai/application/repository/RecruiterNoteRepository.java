package com.recruitai.application.repository;

import com.recruitai.application.entity.RecruiterNote;
import java.util.UUID;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecruiterNoteRepository extends JpaRepository<RecruiterNote, UUID> {
    Page<RecruiterNote> findByApplication_Id(UUID applicationId, Pageable pageable);
    Optional<RecruiterNote> findByIdAndApplication_Id(UUID id, UUID applicationId);
}
