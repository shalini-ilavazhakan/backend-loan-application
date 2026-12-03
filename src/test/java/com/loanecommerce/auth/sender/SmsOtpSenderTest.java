package com.loanecommerce.auth.sender;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.loanecommerce.auth.OtpChannel;
import com.loanecommerce.common.config.AppProperties;
import com.loanecommerce.testsupport.TestProps;
import com.sun.net.httpserver.HttpServer;

/** Exercises the 2Factor path against a local fake of the 2Factor API. */
class SmsOtpSenderTest {

    private HttpServer server;
    private final AtomicReference<String> lastMethod = new AtomicReference<>();
    private final AtomicReference<String> lastPath = new AtomicReference<>();
    private volatile int status = 200;
    private volatile String contentType = "application/json";
    private volatile String reply = "{\"Status\":\"Success\",\"Details\":\"session-123\"}";

    @BeforeEach
    void startFakeTwoFactor() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/API/V1", exchange -> {
            lastMethod.set(exchange.getRequestMethod());
            lastPath.set(exchange.getRequestURI().getRawPath());
            byte[] bytes = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", contentType);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private SmsOtpSender sender(String apiKey, String template) {
        AppProperties d = TestProps.defaults();
        String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/API/V1/";
        AppProperties props = new AppProperties(d.cors(), d.jwt(), d.otp(),
                new AppProperties.Sms("2factor", base, apiKey, "", template),
                d.email(), d.storage(), d.superAdmin());
        return new SmsOtpSender(props);
    }

    @Test
    void postsOtpAndTemplateToTwoFactor_withTenDigitMobile() {
        sender("key-abc", "SuryaUdhayamLogin").send(OtpChannel.SMS, "+919876543210", "482913");

        assertEquals("POST", lastMethod.get());
        assertEquals("/API/V1/key-abc/SMS/9876543210/482913/SuryaUdhayamLogin", lastPath.get());
    }

    @Test
    void acceptsJsonReplyLabelledAsHtml() {
        contentType = "text/html; charset=UTF-8";
        sender("key-abc", "SuryaUdhayamLogin").send(OtpChannel.SMS, "+919876543210", "000123");
        assertEquals("/API/V1/key-abc/SMS/9876543210/000123/SuryaUdhayamLogin", lastPath.get());
    }

    @Test
    void errorStatusInBody_isReportedWithoutSecrets() {
        reply = "{\"Status\":\"Error\",\"Details\":\"Invalid Template Name\"}";
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> sender("secret-key", "Wrong").send(OtpChannel.SMS, "+919876543210", "482913"));

        assertTrue(e.getMessage().contains("Invalid Template Name"));
        assertFalse(e.getMessage().contains("secret-key"));
        assertFalse(e.getMessage().contains("482913"));
        assertFalse(e.getMessage().contains("9876543210"));
    }

    @Test
    void httpErrorWithBody_isReportedWithoutSecrets() {
        status = 400;
        reply = "{\"Status\":\"Error\",\"Details\":\"Invalid API Key\"}";
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> sender("secret-key", "SuryaUdhayamLogin").send(OtpChannel.SMS, "+919876543210", "482913"));

        assertTrue(e.getMessage().contains("HTTP 400"));
        assertTrue(e.getMessage().contains("Invalid API Key"));
        assertFalse(e.getMessage().contains("secret-key"));
        assertFalse(e.getMessage().contains("482913"));
    }

    @Test
    void missingKeyOrTemplate_failsFast() {
        assertThrows(IllegalStateException.class,
                () -> sender("", "SuryaUdhayamLogin").send(OtpChannel.SMS, "+919876543210", "482913"));
        assertThrows(IllegalStateException.class,
                () -> sender("key", " ").send(OtpChannel.SMS, "+919876543210", "482913"));
        assertNull(lastPath.get(), "no request should be made");
    }

    @Test
    void tenDigitMobile_stripsCountryCode() {
        assertEquals("9876543210", SmsOtpSender.tenDigitMobile("+919876543210"));
        assertEquals("9876543210", SmsOtpSender.tenDigitMobile("9876543210"));
        assertThrows(IllegalArgumentException.class, () -> SmsOtpSender.tenDigitMobile("+1 555 0100"));
    }

    @Test
    void parse_handlesGarbage() {
        assertNull(SmsOtpSender.parse("<html>oops</html>"));
        assertNull(SmsOtpSender.parse(""));
        assertEquals("Success", SmsOtpSender.parse("{\"Status\":\"Success\",\"Details\":\"x\",\"Extra\":1}").status());
    }
}
