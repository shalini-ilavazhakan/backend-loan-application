package com.loanecommerce.cart;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.IndexContributor;

@Component
class CartIndexes implements IndexContributor {

    @Override
    public void ensureIndexes(MongoTemplate mongo) {
        mongo.indexOps("carts")
                .ensureIndex(new Index().on("agentId", Sort.Direction.ASC).unique().named("uk_carts_agentId"));
    }
}
