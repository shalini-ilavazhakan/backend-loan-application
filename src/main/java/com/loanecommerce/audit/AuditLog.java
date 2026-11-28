package com.loanecommerce.audit;

import java.time.Instant;
import java.util.Map;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("audit_logs")
public record AuditLog(
        @Id String id,
        String actorId,
        String action,
        String entity,
        String entityId,
        Map<String, Object> meta,
        Instant at) {
}
