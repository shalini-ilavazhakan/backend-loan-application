package com.loanecommerce.order;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.IndexContributor;

@Component
class OrderIndexes implements IndexContributor {

    @Override
    public void ensureIndexes(MongoTemplate mongo) {
        var ops = mongo.indexOps("orders");
        ops.ensureIndex(new Index().on("orderNo", Sort.Direction.ASC).unique().named("uk_orders_orderNo"));
        ops.ensureIndex(new Index().on("agentId", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC)
                .named("idx_orders_agent_created"));
        ops.ensureIndex(new Index().on("status", Sort.Direction.ASC).on("createdAt", Sort.Direction.DESC)
                .named("idx_orders_status_created"));
    }
}
