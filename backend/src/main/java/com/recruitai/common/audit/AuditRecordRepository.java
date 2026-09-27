package com.recruitai.common.audit;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface AuditRecordRepository extends JpaRepository<AuditRecord, UUID> {}
