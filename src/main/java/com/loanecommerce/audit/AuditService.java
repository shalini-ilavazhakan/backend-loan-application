package com.loanecommerce.audit;

import java.time.Clock;
import java.util.Map;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/** Writes append-only audit entries. Never put OTPs, tokens or full mobile numbers in {@code meta}. */
@Service
public class AuditService {

    private final MongoTemplate mongo;
    private final Clock clock;

    public AuditService(MongoTemplate mongo, Clock clock) {
        this.mongo = mongo;
        this.clock = clock;
    }

    public org.springframework.data.domain.Page<AuditLog> search(String entity, String entityId, String actorId,
            org.springframework.data.domain.Pageable pageable) {
        var filters = new java.util.ArrayList<org.springframework.data.mongodb.core.query.Criteria>();
        if (entity != null && !entity.isBlank()) {
            filters.add(org.springframework.data.mongodb.core.query.Criteria.where("entity").is(entity.trim()));
        }
        if (entityId != null && !entityId.isBlank()) {
            filters.add(org.springframework.data.mongodb.core.query.Criteria.where("entityId").is(entityId.trim()));
        }
        if (actorId != null && !actorId.isBlank()) {
            filters.add(org.springframework.data.mongodb.core.query.Criteria.where("actorId").is(actorId.trim()));
        }
        var base = filters.isEmpty() ? new org.springframework.data.mongodb.core.query.Query()
                : new org.springframework.data.mongodb.core.query.Query(
                        new org.springframework.data.mongodb.core.query.Criteria().andOperator(filters));
        long total = mongo.count(org.springframework.data.mongodb.core.query.Query.of(base).limit(-1).skip(-1),
                AuditLog.class);
        var content = mongo.find(org.springframework.data.mongodb.core.query.Query.of(base).with(pageable),
                AuditLog.class);
        return org.springframework.data.support.PageableExecutionUtils.getPage(content, pageable, () -> total);
    }

    public void log(String actorId, String action, String entity, String entityId, Map<String, Object> meta) {
        mongo.insert(new AuditLog(new ObjectId().toHexString(), actorId, action, entity, entityId,
                meta == null ? Map.of() : meta, clock.instant()));
    }
}
