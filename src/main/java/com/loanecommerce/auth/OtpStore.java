package com.loanecommerce.auth;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

/** All MongoDB access for OTP records. Every mutation is a single atomic operation. */
@Repository
public class OtpStore {

    private final MongoTemplate mongo;

    public OtpStore(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public Optional<OtpRequest> find(String identifier) {
        return Optional.ofNullable(
                mongo.findOne(Query.query(Criteria.where("identifier").is(identifier)), OtpRequest.class));
    }

    /** Replaces any previous OTP for this identifier and resets the attempt counter. */
    public void replace(String identifier, OtpChannel channel, String otpHash, Instant createdAt, Instant expiresAt) {
        mongo.upsert(Query.query(Criteria.where("identifier").is(identifier)),
                new Update()
                        .set("channel", channel.name())
                        .set("otpHash", otpHash)
                        .set("attempts", 0)
                        .set("createdAt", createdAt)
                        .set("expiresAt", expiresAt),
                OtpRequest.class);
    }

    /** Atomically counts one verification attempt. Empty if there is no unexpired OTP. */
    public Optional<OtpRequest> incrementAttempts(String identifier, Instant now) {
        return Optional.ofNullable(mongo.findAndModify(
                Query.query(Criteria.where("identifier").is(identifier).and("expiresAt").gt(now)),
                new Update().inc("attempts", 1),
                FindAndModifyOptions.options().returnNew(true),
                OtpRequest.class));
    }

    /** Single-use: returns true only for the one caller that actually removed the record. */
    public boolean consume(String identifier, String otpHash) {
        return mongo.remove(
                Query.query(Criteria.where("identifier").is(identifier).and("otpHash").is(otpHash)),
                OtpRequest.class).getDeletedCount() == 1;
    }

    public void delete(String identifier) {
        mongo.remove(Query.query(Criteria.where("identifier").is(identifier)), OtpRequest.class);
    }
}
