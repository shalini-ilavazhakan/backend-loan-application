package com.loanecommerce.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.loanecommerce.testsupport.TestProps;

class JwtServiceTest {

    private final JwtService jwt = new JwtService(TestProps.defaults(), Clock.systemUTC());

    @Test
    void roundTrip_carriesUserIdAndPermissions() {
        String token = jwt.createAccessToken("user-1", List.of("PRODUCT_VIEW", "ORDER_CREATE"));

        Optional<JwtService.ParsedToken> parsed = jwt.parseAccessToken(token);

        assertTrue(parsed.isPresent());
        assertEquals("user-1", parsed.get().userId());
        assertEquals(List.of("PRODUCT_VIEW", "ORDER_CREATE"), parsed.get().permissions());
    }

    @Test
    void accessTokenLifetime_isThirtyMinutes() {
        assertEquals(1800, jwt.accessTokenSeconds());
    }

    @Test
    void tamperedToken_isRejected() {
        String token = jwt.createAccessToken("user-1", List.of("PRODUCT_VIEW"));
        String tampered = token.substring(0, token.length() - 3) + (token.endsWith("AAA") ? "BBB" : "AAA");

        assertTrue(jwt.parseAccessToken(tampered).isEmpty());
    }

    @Test
    void expiredToken_isRejected() {
        Clock past = Clock.fixed(Instant.parse("2020-01-01T00:00:00Z"), ZoneOffset.UTC);
        String token = new JwtService(TestProps.defaults(), past).createAccessToken("user-1", List.of());

        assertTrue(jwt.parseAccessToken(token).isEmpty());
    }

    @Test
    void tokenSignedWithAnotherSecret_isRejected() {
        JwtService other = new JwtService(
                TestProps.withJwtSecret("another-secret-another-secret-123456789"), Clock.systemUTC());

        assertTrue(jwt.parseAccessToken(other.createAccessToken("user-1", List.of("USER_MANAGE"))).isEmpty());
    }

    @Test
    void garbageToken_isRejected() {
        assertTrue(jwt.parseAccessToken("not-a-jwt").isEmpty());
        assertTrue(jwt.parseAccessToken("").isEmpty());
    }

    @Test
    void shortSecret_failsFast() {
        assertThrows(IllegalStateException.class,
                () -> new JwtService(TestProps.withJwtSecret("too-short"), Clock.systemUTC()));
    }
}
