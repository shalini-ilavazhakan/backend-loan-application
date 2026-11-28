package com.loanecommerce.category;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.IndexContributor;

@Component
class CategoryIndexes implements IndexContributor {

    @Override
    public void ensureIndexes(MongoTemplate mongo) {
        var ops = mongo.indexOps("categories");
        ops.ensureIndex(new Index().on("slug", Sort.Direction.ASC).unique().named("uk_categories_slug"));
        ops.ensureIndex(new Index().on("parentId", Sort.Direction.ASC).named("idx_categories_parent"));
    }
}
