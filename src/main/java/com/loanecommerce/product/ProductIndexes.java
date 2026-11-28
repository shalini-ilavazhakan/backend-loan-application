package com.loanecommerce.product;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.IndexContributor;

@Component
class ProductIndexes implements IndexContributor {

    @Override
    public void ensureIndexes(MongoTemplate mongo) {
        var ops = mongo.indexOps("products");
        ops.ensureIndex(new Index().on("sku", Sort.Direction.ASC).unique().named("uk_products_sku"));
        ops.ensureIndex(new Index().on("slug", Sort.Direction.ASC).unique().named("uk_products_slug"));
        ops.ensureIndex(new Index().on("status", Sort.Direction.ASC).on("categoryId", Sort.Direction.ASC)
                .on("createdAt", Sort.Direction.DESC).named("idx_products_status_category_created"));
        ops.ensureIndex(new Index().on("status", Sort.Direction.ASC).on("price", Sort.Direction.ASC)
                .named("idx_products_status_price"));
    }
}
