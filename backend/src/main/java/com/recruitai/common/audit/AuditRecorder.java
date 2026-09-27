package com.recruitai.common.audit;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditRecorder {
    private final AuditRecordRepository records;
    private final Clock clock;

    public AuditRecorder(AuditRecordRepository records, Clock clock) {
        this.records = records; this.clock = clock;
    }

    @Transactional
    public void record(UUID actorUserId, String action, String targetType, UUID targetId,
            Map<String, ?> safeMetadata) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        safeMetadata.forEach(metadata::put);
        records.saveAndFlush(new AuditRecord(actorUserId, action, targetType, targetId,
                clock.instant(), correlationId(), metadata));
    }

    private static UUID correlationId() {
        try { return UUID.fromString(MDC.get("correlationId")); }
        catch (RuntimeException exception) { return UUID.randomUUID(); }
    }
}
