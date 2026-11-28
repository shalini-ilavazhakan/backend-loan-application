package com.loanecommerce.audit;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.IndexContributor;

@Component
class AuditIndexes implements IndexContributor {

    @Override
    public void ensureIndexes(MongoTemplate mongo) {
        var ops = mongo.indexOps("audit_logs");
        ops.ensureIndex(new Index().on("entity", Sort.Direction.ASC).on("entityId", Sort.Direction.ASC)
                .on("at", Sort.Direction.DESC).named("idx_audit_entity"));
        ops.ensureIndex(new Index().on("actorId", Sort.Direction.ASC).on("at", Sort.Direction.DESC)
                .named("idx_audit_actor"));
    }
}
