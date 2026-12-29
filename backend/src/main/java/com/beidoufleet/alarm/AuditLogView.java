package com.beidoufleet.alarm;

import java.time.Instant;

public record AuditLogView(
        String id,
        String actor,
        String action,
        String targetType,
        String targetId,
        String detail,
        Instant createdAt
) {
    public static AuditLogView from(AuditLog log) {
        return new AuditLogView(
                log.getId(),
                log.getActor(),
                log.getAction(),
                log.getTargetType(),
                log.getTargetId(),
                log.getDetail(),
                log.getCreatedAt()
        );
    }
}
