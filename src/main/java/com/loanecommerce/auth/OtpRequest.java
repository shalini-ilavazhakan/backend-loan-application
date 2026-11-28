package com.loanecommerce.auth;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * One active OTP per identifier (normalized E.164 mobile or lower-case email). The OTP itself is never stored,
 * only a keyed hash. Removed automatically by a TTL index on expiresAt.
 */
@Document("otp_requests")
public record OtpRequest(
        @Id String id,
        String identifier,
        OtpChannel channel,
        String otpHash,
        int attempts,
        Instant expiresAt,
        Instant createdAt) {
}
