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

    public void log(String actorId, String action, String entity, String entityId, Map<String, Object> meta) {
        mongo.insert(new AuditLog(new ObjectId().toHexString(), actorId, action, entity, entityId,
                meta == null ? Map.of() : meta, clock.instant()));
    }
}
