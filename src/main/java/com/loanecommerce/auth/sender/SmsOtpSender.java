package com.loanecommerce.auth.sender;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.loanecommerce.auth.OtpChannel;
import com.loanecommerce.common.config.AppProperties;

/**
 * Sends SMS OTPs (prod profile). Chosen by {@code SMS_PROVIDER}:
 *
 * <ul>
 * <li><b>2factor</b> (default): {@code POST {SMS_API_URL}/{SMS_API_KEY}/SMS/{10-digit mobile}/{otp}/{SMS_TEMPLATE_NAME}}
 * on 2Factor.in. The backend generates the OTP; 2Factor puts it into the DLT-approved template in place of
 * {@code XXXX}. The reply is {@code {"Status":"Success"|"Error","Details":"..."}}.</li>
 * <li><b>generic</b>: POSTs JSON {@code {to, from, message}} to {@code SMS_API_URL} with
 * {@code Authorization: Bearer SMS_API_KEY}.</li>
 * </ul>
 *
 * The 2Factor request URL contains the API key and the OTP, so neither the URL nor the mobile number is ever logged
 * or put into an exception message.
 *
 * <p>Active in {@code prod}, or in any profile when the extra {@code sms} profile is added (for example
 * {@code SPRING_PROFILES_ACTIVE=local,sms} to test real SMS on a laptop). It takes precedence over
 * {@link DevOtpSender}, which then only handles email OTPs.
 */
@Component
@Profile("prod | sms")
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SmsOtpSender implements OtpSender {

    static final String TWO_FACTOR_DEFAULT_URL = "https://2factor.in/API/V1";

    private static final Logger log = LoggerFactory.getLogger(SmsOtpSender.class);
    private static final ObjectMapper JSON = new ObjectMapper();

    private final AppProperties props;
    private final RestClient http;

    public SmsOtpSender(AppProperties props) {
        this.props = props;
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public boolean supports(OtpChannel channel) {
        return channel == OtpChannel.SMS;
    }

    @Override
    public void send(OtpChannel channel, String destination, String otp) {
        AppProperties.Sms cfg = props.sms();
        String provider = cfg.provider() == null || cfg.provider().isBlank()
                ? "2factor"
                : cfg.provider().trim().toLowerCase(Locale.ROOT);
        switch (provider) {
            case "2factor" -> sendViaTwoFactor(cfg, destination, otp);
            case "generic" -> sendGeneric(cfg, destination, otp);
            default -> throw new IllegalStateException("Unknown SMS_PROVIDER: " + provider);
        }
    }

    // ------------------------------------------------------------- 2Factor ---

    private void sendViaTwoFactor(AppProperties.Sms cfg, String destination, String otp) {
        if (isBlank(cfg.apiKey())) {
            throw new IllegalStateException("SMS_API_KEY is not configured");
        }
        if (isBlank(cfg.templateName())) {
            throw new IllegalStateException("SMS_TEMPLATE_NAME is not configured");
        }
        String baseUrl = trimTrailingSlash(isBlank(cfg.apiUrl()) ? TWO_FACTOR_DEFAULT_URL : cfg.apiUrl().trim());

        String body;
        try {
            // URI template variables are percent-encoded by RestClient. The body is read as text because
            // 2Factor does not always label its JSON reply with a JSON content type.
            body = http.post()
                    .uri(baseUrl + "/{apiKey}/SMS/{mobile}/{otp}/{template}",
                            cfg.apiKey().trim(), tenDigitMobile(destination), otp, cfg.templateName().trim())
                    .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN, MediaType.ALL)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException e) {
            // Never use e.getMessage(): it can echo the request URL (API key + OTP).
            TwoFactorResponse err = parse(e.getResponseBodyAsString());
            String reason = err != null && err.details() != null ? ": " + err.details() : "";
            log.warn("2Factor OTP SMS failed with HTTP {}{}", e.getStatusCode().value(), reason);
            throw new IllegalStateException("2Factor SMS request failed with HTTP " + e.getStatusCode().value() + reason);
        } catch (RestClientException e) {
            log.warn("2Factor OTP SMS request could not be sent ({})", e.getClass().getSimpleName());
            throw new IllegalStateException("2Factor SMS request failed (" + e.getClass().getSimpleName() + ")");
        }

        TwoFactorResponse reply = parse(body);
        if (reply == null || !"Success".equalsIgnoreCase(reply.status())) {
            String details = reply == null ? "unreadable response" : String.valueOf(reply.details());
            log.warn("2Factor rejected the OTP SMS: {}", details);
            throw new IllegalStateException("2Factor rejected the OTP SMS: " + details);
        }
    }

    /** 2Factor reply: {"Status":"Success","Details":"<session id>"} or {"Status":"Error","Details":"<reason>"}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record TwoFactorResponse(@JsonProperty("Status") String status, @JsonProperty("Details") String details) {
    }

    static TwoFactorResponse parse(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            return JSON.readValue(body, TwoFactorResponse.class);
        } catch (Exception e) {
            return null;
        }
    }

    /** "+919876543210" → "9876543210" (2Factor expects the 10-digit Indian number). */
    static String tenDigitMobile(String e164) {
        String digits = e164 == null ? "" : e164.replaceAll("\\D", "");
        if (digits.length() == 12 && digits.startsWith("91")) {
            digits = digits.substring(2);
        }
        if (digits.length() != 10) {
            throw new IllegalArgumentException("Expected an Indian mobile number");
        }
        return digits;
    }

    // ------------------------------------------------------------- generic ---

    private void sendGeneric(AppProperties.Sms cfg, String destination, String otp) {
        if (isBlank(cfg.apiUrl())) {
            throw new IllegalStateException("SMS_API_URL is not configured");
        }
        String text = "Your login code is " + otp + ". It is valid for " + props.otp().ttlMinutes()
                + " minutes. Do not share it with anyone.";

        http.post()
                .uri(cfg.apiUrl())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + (cfg.apiKey() == null ? "" : cfg.apiKey()))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "to", destination,
                        "from", cfg.senderId() == null ? "" : cfg.senderId(),
                        "message", text))
                .retrieve()
                .toBodilessEntity();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String trimTrailingSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
