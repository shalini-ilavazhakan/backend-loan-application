package com.loanecommerce.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.loanecommerce.auth.dto.TokenResponse;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.UnauthorizedException;
import com.loanecommerce.testsupport.TestProps;
import com.loanecommerce.user.Permission;
import com.loanecommerce.user.User;
import com.loanecommerce.user.UserService;
import com.loanecommerce.user.UserStatus;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock OtpService otpService;
    @Mock UserService users;
    @Mock RefreshTokenStore refreshTokens;

    private final JwtService jwt = new JwtService(TestProps.defaults(), Clock.systemUTC());
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(otpService, users, refreshTokens, jwt);
    }

    private static User user(String id, UserStatus status, Permission... perms) {
        User u = new User();
        u.setId(id);
        u.setName("Test");
        u.setMobile("+919876543210");
        u.setStatus(status);
        u.setPermissions(new LinkedHashSet<>(List.of(perms)));
        return u;
    }

    @Test
    void verifyOtp_returnsTokensCarryingThePermissions() {
        User u = user("u1", UserStatus.ACTIVE, Permission.ORDER_CREATE, Permission.PRODUCT_VIEW);
        when(otpService.verifyOtp("9876543210", "123456", "1.1.1.1")).thenReturn("+919876543210");
        when(users.findActiveByMobile("+919876543210")).thenReturn(Optional.of(u));
        when(refreshTokens.issue("u1")).thenReturn("refresh-1");

        TokenResponse res = service.verifyOtp("9876543210", "123456", "1.1.1.1");

        assertEquals("Bearer", res.tokenType());
        assertEquals("refresh-1", res.refreshToken());
        var parsed = jwt.parseAccessToken(res.accessToken()).orElseThrow();
        assertEquals("u1", parsed.userId());
        assertTrue(parsed.permissions().containsAll(List.of("ORDER_CREATE", "PRODUCT_VIEW")));
        verify(users).touchLastLogin("u1");
    }

    @Test
    void verifyOtp_forEmailIdentifier_looksUpByEmail() {
        User u = user("u2", UserStatus.ACTIVE, Permission.DASHBOARD_VIEW);
        when(otpService.verifyOtp("a@b.com", "123456", "1.1.1.1")).thenReturn("a@b.com");
        when(users.findActiveByEmail("a@b.com")).thenReturn(Optional.of(u));
        when(refreshTokens.issue("u2")).thenReturn("refresh-2");

        assertEquals("refresh-2", service.verifyOtp("a@b.com", "123456", "1.1.1.1").refreshToken());
    }

    @Test
    void verifyOtp_userBlockedAfterOtpIssued_getsTheSameInvalidOtpError() {
        when(otpService.verifyOtp("9876543210", "123456", "1.1.1.1")).thenReturn("+919876543210");
        when(users.findActiveByMobile("+919876543210")).thenReturn(Optional.empty());

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.verifyOtp("9876543210", "123456", "1.1.1.1"));

        assertEquals("INVALID_OTP", ex.getCode());
        verify(refreshTokens, never()).issue("u1");
    }

    @Test
    void refresh_picksUpPermissionChangesFromTheDatabase() {
        RefreshToken stored = new RefreshToken("t1", "u1", "hash", Instant.now().plusSeconds(100), Instant.now());
        when(refreshTokens.consume("old-refresh")).thenReturn(Optional.of(stored));
        // The admin has since replaced this user's permissions.
        when(users.findById("u1")).thenReturn(Optional.of(user("u1", UserStatus.ACTIVE, Permission.ORDER_VIEW_ALL)));
        when(refreshTokens.issue("u1")).thenReturn("new-refresh");

        TokenResponse res = service.refresh("old-refresh");

        assertEquals("new-refresh", res.refreshToken());
        assertEquals(List.of("ORDER_VIEW_ALL"), jwt.parseAccessToken(res.accessToken()).orElseThrow().permissions());
    }

    @Test
    void refresh_withUnknownOrUsedToken_is401() {
        when(refreshTokens.consume("bad")).thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () -> service.refresh("bad"));
    }

    @Test
    void refresh_forBlockedUser_is401_andRevokesAllTheirTokens() {
        RefreshToken stored = new RefreshToken("t1", "u1", "hash", Instant.now().plusSeconds(100), Instant.now());
        when(refreshTokens.consume("tok")).thenReturn(Optional.of(stored));
        when(users.findById("u1")).thenReturn(Optional.of(user("u1", UserStatus.BLOCKED, Permission.PRODUCT_VIEW)));

        assertThrows(UnauthorizedException.class, () -> service.refresh("tok"));

        verify(refreshTokens).revokeAllForUser("u1");
        verify(refreshTokens, never()).issue("u1");
    }

    @Test
    void logout_revokesTheRefreshToken() {
        service.logout("tok");

        verify(refreshTokens).revoke("tok");
    }

}
