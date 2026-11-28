package com.loanecommerce.common.ratelimit;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One fixed-window counter. Auto-deleted by a TTL index on expiresAt. */
@Document("rate_limits")
public record RateLimitCounter(@Id String id, long count, Instant expiresAt) {
}
