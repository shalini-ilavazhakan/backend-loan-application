package com.loanecommerce.auth.sender;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.loanecommerce.auth.OtpChannel;
import com.loanecommerce.common.config.AppProperties;

/**
 * Provider-agnostic SMS sender (prod profile). It POSTs JSON {to, from, message} to SMS_API_URL with
 * "Authorization: Bearer SMS_API_KEY". If your SMS provider expects a different payload or auth header,
 * adapt the single {@code send} method below. Indian providers usually also require DLT-registered templates.
 */
@Component
@Profile("prod")
public class SmsOtpSender implements OtpSender {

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
        if (cfg.apiUrl() == null || cfg.apiUrl().isBlank()) {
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
}
