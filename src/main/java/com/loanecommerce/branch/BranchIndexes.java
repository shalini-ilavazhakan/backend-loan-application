package com.loanecommerce.branch;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.IndexContributor;

@Component
class BranchIndexes implements IndexContributor {

    @Override
    public void ensureIndexes(MongoTemplate mongo) {
        var ops = mongo.indexOps("branches");
        ops.ensureIndex(new Index().on("code", Sort.Direction.ASC).unique().named("uk_branches_code"));
        ops.ensureIndex(new Index().on("isActive", Sort.Direction.ASC).on("city", Sort.Direction.ASC)
                .named("idx_branches_active_city"));
    }
}
