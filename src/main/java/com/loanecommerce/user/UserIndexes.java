package com.loanecommerce.user;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.IndexContributor;

@Component
class UserIndexes implements IndexContributor {

    @Override
    public void ensureIndexes(MongoTemplate mongo) {
        var ops = mongo.indexOps("users");
        ops.ensureIndex(new Index().on("mobile", Sort.Direction.ASC).unique().named("uk_users_mobile"));
        ops.ensureIndex(new Index().on("email", Sort.Direction.ASC).unique().sparse().named("uk_users_email"));
        ops.ensureIndex(new Index().on("branchId", Sort.Direction.ASC).on("status", Sort.Direction.ASC)
                .named("idx_users_branch_status"));
        ops.ensureIndex(new Index().on("status", Sort.Direction.ASC)
                .on("agentProfile.showOnWebsite", Sort.Direction.ASC).named("idx_users_status_showOnWebsite"));
    }
}
