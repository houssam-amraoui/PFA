package com.recruitai.common.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "audit_records")
class AuditRecord {
    @Id private UUID id;
    @Column(name = "actor_user_id") private UUID actorUserId;
    @Column(nullable = false, length = 100) private String action;
    @Column(name = "target_type", nullable = false, length = 50) private String targetType;
    @Column(name = "target_id", nullable = false) private UUID targetId;
    @Column(name = "occurred_at", nullable = false) private Instant occurredAt;
    @Column(name = "correlation_id", nullable = false) private UUID correlationId;
    @JdbcTypeCode(SqlTypes.JSON) @Column(nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> metadata;

    protected AuditRecord() {}
    AuditRecord(UUID actorUserId, String action, String targetType, UUID targetId,
            Instant occurredAt, UUID correlationId, Map<String, Object> metadata) {
        this.id = UUID.randomUUID(); this.actorUserId = actorUserId; this.action = action;
        this.targetType = targetType; this.targetId = targetId; this.occurredAt = occurredAt;
        this.correlationId = correlationId; this.metadata = Map.copyOf(metadata);
    }
}
