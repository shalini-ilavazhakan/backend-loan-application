package com.loanecommerce.auth;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import com.loanecommerce.common.config.IndexContributor;

@Component
class AuthIndexes implements IndexContributor {

    @Override
    public void ensureIndexes(MongoTemplate mongo) {
        var otp = mongo.indexOps("otp_requests");
        otp.ensureIndex(new Index().on("identifier", Sort.Direction.ASC).unique().named("uk_otp_identifier"));
        otp.ensureIndex(new Index().on("expiresAt", Sort.Direction.ASC).expire(0).named("ttl_otp_expiresAt"));

        var refresh = mongo.indexOps("refresh_tokens");
        refresh.ensureIndex(new Index().on("tokenHash", Sort.Direction.ASC).unique().named("uk_refresh_tokenHash"));
        refresh.ensureIndex(new Index().on("userId", Sort.Direction.ASC).named("idx_refresh_userId"));
        refresh.ensureIndex(new Index().on("expiresAt", Sort.Direction.ASC).expire(0).named("ttl_refresh_expiresAt"));
    }
}
