package com.loanecommerce.common.ratelimit;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.IndexContributor;

@Component
class RateLimitIndexes implements IndexContributor {

    @Override
    public void ensureIndexes(MongoTemplate mongo) {
        mongo.indexOps("rate_limits")
                .ensureIndex(new Index().on("expiresAt", Sort.Direction.ASC).expire(0).named("ttl_rate_limits_expiresAt"));
    }
}
