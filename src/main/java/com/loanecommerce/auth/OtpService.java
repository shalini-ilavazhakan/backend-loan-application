package com.loanecommerce.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.loanecommerce.common.config.AppProperties;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.TooManyRequestsException;
import com.loanecommerce.common.ratelimit.RateLimitService;
import com.loanecommerce.common.util.HashUtil;
import com.loanecommerce.user.User;
import com.loanecommerce.user.UserService;

/**
 * OTP rules: 6-digit SecureRandom code stored as a keyed hash, 5 minute expiry, max 5 attempts, 30 second
 * resend cooldown, per-IP / per-identifier / daily rate limits.
 *
 * No user enumeration: for unknown or blocked accounts the request still passes every limit, cooldown and
 * storage step with an unguessable hash, and only the final "send" is skipped.
 */
@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private static final long HOUR = 3600;
    private static final long DAY = 86_400;

    private final AppProperties.Otp cfg;
    private final OtpStore store;
    private final OtpGenerator generator;
    private final OtpHasher hasher;
    private final RateLimitService rateLimiter;
    private final UserService users;
    private final OtpDelivery delivery;
    private final Clock clock;

    public OtpService(AppProperties props, OtpStore store, OtpGenerator generator, OtpHasher hasher,
            RateLimitService rateLimiter, UserService users, OtpDelivery delivery, Clock clock) {
        this.cfg = props.otp();
        this.store = store;
        this.generator = generator;
        this.hasher = hasher;
        this.rateLimiter = rateLimiter;
        this.users = users;
        this.delivery = delivery;
        this.clock = clock;
    }

    /** Always completes the same way for existing, unknown and blocked accounts. */
    public void requestOtp(String rawIdentifier, OtpChannel channel, String ip) {
        String id = Identifiers.normalize(rawIdentifier, channel);
        String idKey = HashUtil.sha256Hex(id);

        rateLimiter.hit("otp-req-ip:" + ip, cfg.rateLimitPerIpPerHour(), HOUR);
        rateLimiter.hit("otp-req-id-h:" + idKey, cfg.rateLimitPerIdentifierPerHour(), HOUR);
        rateLimiter.hit("otp-req-id-d:" + idKey, cfg.dailyCapPerIdentifier(), DAY);

        Instant now = clock.instant();
        Optional<OtpRequest> existing = store.find(id);
        if (existing.isPresent()) {
            long since = Duration.between(existing.get().createdAt(), now).getSeconds();
            if (since < cfg.resendCooldownSeconds()) {
                throw new TooManyRequestsException("Please wait before requesting another OTP",
                        cfg.resendCooldownSeconds() - since);
            }
        }

        Optional<User> user = channel == OtpChannel.EMAIL ? users.findActiveByEmail(id) : users.findActiveByMobile(id);

        String otp = generator.generate();
        // For accounts that cannot log in, store the hash of a code that is never sent to anyone.
        String hash = hasher.hash(id, user.isPresent() ? otp : generator.generate());
        store.replace(id, channel, hash, now, now.plus(Duration.ofMinutes(cfg.ttlMinutes())));

        if (user.isPresent()) {
            delivery.dispatch(channel, id, otp);
            log.info("OTP issued userId={} channel={}", user.get().getId(), channel);
        }
    }

    /**
     * Verifies and consumes the OTP.
     *
     * @return the normalized identifier on success
     * @throws BadRequestException INVALID_OTP for wrong, expired, missing or exhausted codes (all identical)
     */
    public String verifyOtp(String rawIdentifier, String otp, String ip) {
        OtpChannel channel = Identifiers.detectChannel(rawIdentifier);
        String id = Identifiers.normalize(rawIdentifier, channel);

        rateLimiter.hit("otp-verify-ip:" + ip, cfg.verifyRateLimitPerIpPerHour(), HOUR);

        OtpRequest record = store.incrementAttempts(id, clock.instant()).orElseThrow(OtpService::invalidOtp);
        if (record.attempts() > cfg.maxAttempts()) {
            store.delete(id);
            throw invalidOtp();
        }
        if (!hasher.matches(record.otpHash(), id, otp)) {
            if (record.attempts() >= cfg.maxAttempts()) {
                store.delete(id);
            }
            throw invalidOtp();
        }
        if (!store.consume(id, record.otpHash())) {
            throw invalidOtp(); // another request consumed it first
        }
        return id;
    }

    static BadRequestException invalidOtp() {
        return new BadRequestException("INVALID_OTP", "Invalid or expired OTP");
    }
}
