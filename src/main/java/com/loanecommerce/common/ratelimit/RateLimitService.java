package com.loanecommerce.common.ratelimit;

import java.time.Clock;
import java.time.Instant;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import com.loanecommerce.common.exception.TooManyRequestsException;

/**
 * Fixed-window rate limiter shared across app instances (state lives in MongoDB, one atomic $inc per hit).
 */
@Service
public class RateLimitService {

    private final MongoTemplate mongo;
    private final Clock clock;

    public RateLimitService(MongoTemplate mongo, Clock clock) {
        this.mongo = mongo;
        this.clock = clock;
    }

    /**
     * Counts one hit for {@code key} in the current window and throws {@link TooManyRequestsException}
     * (HTTP 429) once the count exceeds {@code limit}.
     */
    public void hit(String key, int limit, long windowSeconds) {
        long now = clock.instant().getEpochSecond();
        long bucket = now / windowSeconds;
        String id = key + ":" + bucket;
        Instant expiresAt = Instant.ofEpochSecond((bucket + 2) * windowSeconds);

        RateLimitCounter counter = mongo.findAndModify(
                Query.query(Criteria.where("_id").is(id)),
                new Update().inc("count", 1).setOnInsert("expiresAt", expiresAt),
                FindAndModifyOptions.options().upsert(true).returnNew(true),
                RateLimitCounter.class);

        if (counter != null && counter.count() > limit) {
            long retryAfter = Math.max(1, (bucket + 1) * windowSeconds - now);
            throw new TooManyRequestsException("Too many requests. Please try again later.", retryAfter);
        }
    }
}
