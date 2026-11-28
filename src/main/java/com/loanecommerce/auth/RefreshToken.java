package com.loanecommerce.auth;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** Server-side record of an opaque refresh token. Only the SHA-256 hash of the token is stored. */
@Document("refresh_tokens")
public record RefreshToken(
        @Id String id,
        String userId,
        String tokenHash,
        Instant expiresAt,
        Instant createdAt) {
}
