package com.loanecommerce.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.loanecommerce.common.config.AppProperties;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.TooManyRequestsException;
import com.loanecommerce.common.ratelimit.RateLimitService;
import com.loanecommerce.testsupport.TestProps;
import com.loanecommerce.user.User;
import com.loanecommerce.user.UserService;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {

    private static final String MOBILE = "+919876543210";
    private static final String EMAIL = "agent@example.com";

    @Mock OtpStore store;
    @Mock RateLimitService rateLimiter;
    @Mock UserService users;
    @Mock OtpDelivery delivery;

    private final AppProperties props = TestProps.defaults();
    private final OtpGenerator generator = new OtpGenerator(props);
    private final OtpHasher hasher = new OtpHasher(props);
    private final Instant now = Instant.parse("2026-11-28T06:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);

    private OtpService service;

    @BeforeEach
    void setUp() {
        service = new OtpService(props, store, generator, hasher, rateLimiter, users, delivery, clock);
    }

    // ---------- request ----------

    @Test
    void activeUser_getsHashedOtpStoredAndSentBySms() {
        when(store.find(MOBILE)).thenReturn(Optional.empty());
        when(users.findActiveByMobile(MOBILE)).thenReturn(Optional.of(new User()));

        service.requestOtp("9876543210", OtpChannel.SMS, "1.2.3.4");

        ArgumentCaptor<String> sent = ArgumentCaptor.forClass(String.class);
        verify(delivery).dispatch(eq(OtpChannel.SMS), eq(MOBILE), sent.capture());
        assertTrue(sent.getValue().matches("\\d{6}"));

        ArgumentCaptor<String> stored = ArgumentCaptor.forClass(String.class);
        verify(store).replace(eq(MOBILE), eq(OtpChannel.SMS), stored.capture(), eq(now),
                eq(now.plus(Duration.ofMinutes(5))));
        assertNotEquals(sent.getValue(), stored.getValue(), "OTP must never be stored in plain text");
        assertTrue(hasher.matches(stored.getValue(), MOBILE, sent.getValue()));
    }

    @Test
    void activeUser_getsOtpByEmail_withNormalizedAddress() {
        when(store.find(EMAIL)).thenReturn(Optional.empty());
        when(users.findActiveByEmail(EMAIL)).thenReturn(Optional.of(new User()));

        service.requestOtp("  Agent@Example.COM ", OtpChannel.EMAIL, "1.2.3.4");

        verify(delivery).dispatch(eq(OtpChannel.EMAIL), eq(EMAIL), any());
    }

    @Test
    void unknownOrBlockedUser_looksIdenticalButNothingIsSent() {
        when(store.find(MOBILE)).thenReturn(Optional.empty());
        when(users.findActiveByMobile(MOBILE)).thenReturn(Optional.empty());

        service.requestOtp("9876543210", OtpChannel.SMS, "1.2.3.4");

        verify(store).replace(eq(MOBILE), eq(OtpChannel.SMS), any(), eq(now), any());
        verify(delivery, never()).dispatch(any(), any(), any());
    }

    @Test
    void resendWithinCooldown_isRejectedWith429() {
        when(store.find(MOBILE)).thenReturn(Optional.of(
                new OtpRequest("1", MOBILE, OtpChannel.SMS, "h", 0, now.plusSeconds(290), now.minusSeconds(10))));

        TooManyRequestsException ex = assertThrows(TooManyRequestsException.class,
                () -> service.requestOtp("9876543210", OtpChannel.SMS, "1.2.3.4"));

        assertEquals(20, ex.getRetryAfterSeconds());
        verify(store, never()).replace(any(), any(), any(), any(), any());
        verify(delivery, never()).dispatch(any(), any(), any());
    }

    @Test
    void resendAfterCooldown_isAllowed() {
        when(store.find(MOBILE)).thenReturn(Optional.of(
                new OtpRequest("1", MOBILE, OtpChannel.SMS, "h", 0, now.plusSeconds(260), now.minusSeconds(40))));
        when(users.findActiveByMobile(MOBILE)).thenReturn(Optional.of(new User()));

        service.requestOtp("9876543210", OtpChannel.SMS, "1.2.3.4");

        verify(delivery).dispatch(eq(OtpChannel.SMS), eq(MOBILE), any());
    }

    @Test
    void ipRateLimit_blocksRequest() {
        doThrow(new TooManyRequestsException("slow down", 60))
                .when(rateLimiter).hit(startsWith("otp-req-ip:"), anyInt(), anyLong());

        assertThrows(TooManyRequestsException.class,
                () -> service.requestOtp("9876543210", OtpChannel.SMS, "1.2.3.4"));
        verify(store, never()).replace(any(), any(), any(), any(), any());
    }

    @Test
    void dailyCapPerIdentifier_blocksRequest() {
        doNothing().when(rateLimiter).hit(anyString(), anyInt(), anyLong());
        doThrow(new TooManyRequestsException("daily cap", 600))
                .when(rateLimiter).hit(startsWith("otp-req-id-d:"), anyInt(), anyLong());

        assertThrows(TooManyRequestsException.class,
                () -> service.requestOtp("9876543210", OtpChannel.SMS, "1.2.3.4"));
        verify(delivery, never()).dispatch(any(), any(), any());
    }

    @Test
    void malformedIdentifiers_areRejectedWith400() {
        assertThrows(BadRequestException.class, () -> service.requestOtp("12345", OtpChannel.SMS, "1.2.3.4"));
        assertThrows(BadRequestException.class, () -> service.requestOtp("a@b.com", OtpChannel.SMS, "1.2.3.4"));
        assertThrows(BadRequestException.class, () -> service.requestOtp("not-an-email", OtpChannel.EMAIL, "1.2.3.4"));
    }

    // ---------- verify ----------

    private OtpRequest record(String otp, int attempts) {
        return new OtpRequest("1", MOBILE, OtpChannel.SMS, hasher.hash(MOBILE, otp), attempts,
                now.plusSeconds(200), now.minusSeconds(100));
    }

    @Test
    void correctOtp_isConsumedOnce() {
        OtpRequest r = record("123456", 1);
        when(store.incrementAttempts(MOBILE, now)).thenReturn(Optional.of(r));
        when(store.consume(MOBILE, r.otpHash())).thenReturn(true);

        assertEquals(MOBILE, service.verifyOtp("9876543210", "123456", "1.2.3.4"));
    }

    @Test
    void correctOtp_lostRace_isRejected() {
        OtpRequest r = record("123456", 1);
        when(store.incrementAttempts(MOBILE, now)).thenReturn(Optional.of(r));
        when(store.consume(MOBILE, r.otpHash())).thenReturn(false);

        assertThrows(BadRequestException.class, () -> service.verifyOtp("9876543210", "123456", "1.2.3.4"));
    }

    @Test
    void wrongOtp_isRejected_andNotConsumed() {
        when(store.incrementAttempts(MOBILE, now)).thenReturn(Optional.of(record("123456", 1)));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.verifyOtp("9876543210", "000000", "1.2.3.4"));

        assertEquals("INVALID_OTP", ex.getCode());
        verify(store, never()).consume(any(), any());
        verify(store, never()).delete(any());
    }

    @Test
    void fifthWrongAttempt_invalidatesTheOtp() {
        when(store.incrementAttempts(MOBILE, now)).thenReturn(Optional.of(record("123456", 5)));

        assertThrows(BadRequestException.class, () -> service.verifyOtp("9876543210", "000000", "1.2.3.4"));

        verify(store).delete(MOBILE);
    }

    @Test
    void sixthAttempt_isRejectedEvenWithCorrectOtp() {
        when(store.incrementAttempts(MOBILE, now)).thenReturn(Optional.of(record("123456", 6)));

        assertThrows(BadRequestException.class, () -> service.verifyOtp("9876543210", "123456", "1.2.3.4"));

        verify(store).delete(MOBILE);
        verify(store, never()).consume(any(), any());
    }

    @Test
    void missingOrExpiredOtp_isRejectedWithSameError() {
        when(store.incrementAttempts(MOBILE, now)).thenReturn(Optional.empty());

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.verifyOtp("9876543210", "123456", "1.2.3.4"));

        assertEquals("INVALID_OTP", ex.getCode());
    }

    @Test
    void verifyIpRateLimit_blocksBeforeTouchingTheStore() {
        doThrow(new TooManyRequestsException("slow down", 60))
                .when(rateLimiter).hit(startsWith("otp-verify-ip:"), anyInt(), anyLong());

        assertThrows(TooManyRequestsException.class, () -> service.verifyOtp("9876543210", "123456", "1.2.3.4"));
        verify(store, never()).incrementAttempts(any(), any());
    }

    @Test
    void emailIdentifier_isDetectedOnVerify() {
        String hash = hasher.hash(EMAIL, "654321");
        OtpRequest r = new OtpRequest("2", EMAIL, OtpChannel.EMAIL, hash, 1, now.plusSeconds(100), now.minusSeconds(50));
        when(store.incrementAttempts(EMAIL, now)).thenReturn(Optional.of(r));
        when(store.consume(EMAIL, hash)).thenReturn(true);

        assertEquals(EMAIL, service.verifyOtp("Agent@Example.com", "654321", "1.2.3.4"));
    }
}
