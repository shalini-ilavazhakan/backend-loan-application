package com.loanecommerce.customer;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.IndexContributor;

@Component
class CustomerIndexes implements IndexContributor {

    @Override
    public void ensureIndexes(MongoTemplate mongo) {
        var ops = mongo.indexOps("customers");
        ops.ensureIndex(new Index().on("customerId", Sort.Direction.ASC).unique().named("uk_customers_customerId"));
        ops.ensureIndex(new Index().on("mobile", Sort.Direction.ASC).unique().named("uk_customers_mobile"));
    }
}
