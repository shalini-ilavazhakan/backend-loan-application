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

    /**
     * SMS OTP settings.
     *
     * @param provider     "2factor" (default) or "generic"
     * @param apiUrl       provider base URL; blank means the provider default (2Factor: https://2factor.in/API/V1)
     * @param apiKey       provider API key (secret)
     * @param senderId     sender ID / header, used by the generic provider
     * @param templateName 2Factor OTP template name (must match the DLT-approved template)
     */
    public record Sms(String provider, String apiUrl, String apiKey, String senderId, String templateName) {
    }

    public record Email(String acsConnectionString, String senderAddress) {
    }

    public record Storage(String blobConnectionString, String container, long maxFileSizeBytes) {
    }

    public record SuperAdmin(String name, String mobile, String email) {
    }
}
