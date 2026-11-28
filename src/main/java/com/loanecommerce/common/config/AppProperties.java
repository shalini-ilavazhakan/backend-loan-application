package com.loanecommerce.common.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed binding for everything under the "app." prefix in application.yml. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Cors cors,
        Jwt jwt,
        Otp otp,
        Sms sms,
        Email email,
        Storage storage,
        SuperAdmin superAdmin) {

    public record Cors(List<String> allowedOrigins) {
    }

    public record Jwt(String secret, int accessTokenMinutes, int refreshTokenDays, String issuer) {
    }

    public record Otp(
            int length,
            int ttlMinutes,
            int maxAttempts,
            int resendCooldownSeconds,
            int dailyCapPerIdentifier,
            int rateLimitPerIdentifierPerHour,
            int rateLimitPerIpPerHour,
            int verifyRateLimitPerIpPerHour) {
    }

    public record Sms(String apiUrl, String apiKey, String senderId) {
    }

    public record Email(String acsConnectionString, String senderAddress) {
    }

    public record Storage(String blobConnectionString, String container, long maxFileSizeBytes) {
    }

    public record SuperAdmin(String name, String mobile, String email) {
    }
}
