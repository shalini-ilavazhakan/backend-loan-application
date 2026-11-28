package com.loanecommerce.auth;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import com.loanecommerce.common.config.AppProperties;
import com.loanecommerce.common.util.HashUtil;

/** Refresh tokens are single-use: every refresh consumes the old token and issues a new one (rotation). */
@Repository
public class RefreshTokenStore {

    private final MongoTemplate mongo;
    private final Clock clock;
    private final Duration lifetime;
    private final SecureRandom random = new SecureRandom();

    public RefreshTokenStore(MongoTemplate mongo, Clock clock, AppProperties props) {
        this.mongo = mongo;
        this.clock = clock;
        this.lifetime = Duration.ofDays(props.jwt().refreshTokenDays());
    }

    /** @return the raw token, which is shown to the client once and never stored */
    public String issue(String userId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = clock.instant();
        mongo.insert(new RefreshToken(UUID.randomUUID().toString(), userId, HashUtil.sha256Hex(raw),
                now.plus(lifetime), now));
        return raw;
    }

    /** Atomically removes and returns the token record if it exists and has not expired. */
    public Optional<RefreshToken> consume(String rawToken) {
        return Optional.ofNullable(mongo.findAndRemove(
                Query.query(Criteria.where("tokenHash").is(HashUtil.sha256Hex(rawToken))
                        .and("expiresAt").gt(clock.instant())),
                RefreshToken.class));
    }

    public void revoke(String rawToken) {
        mongo.remove(Query.query(Criteria.where("tokenHash").is(HashUtil.sha256Hex(rawToken))), RefreshToken.class);
    }

    public void revokeAllForUser(String userId) {
        mongo.remove(Query.query(Criteria.where("userId").is(userId)), RefreshToken.class);
    }
}
